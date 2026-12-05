package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.qvaApp
import kotlin.math.abs

/**
 * Medidor flotante de velocidad de la red: datos móviles y/o cualquier Wi-Fi (ajustes independientes).
 * - Se muestra mientras hay conexión; 5 s después de perderla se quita.
 * - Se quita arrastrándolo hasta la zona inferior central.
 */
class SpeedMeterService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var cm: ConnectivityManager

    private var bubble: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var trash: FrameLayout? = null
    private var trashParams: WindowManager.LayoutParams? = null

    private var mobileNetworks = 0
    private var wifiNetworks = 0
    private var dismissedByUser = false     // quitado arrastrándolo; vuelve con la próxima conexión
    private var visible = false
    private var lastTotal = -1L
    private var lastSource = Source.NONE
    private var inactiveSince = 0L
    private var callbacksRegistered = false

    private enum class Source { NONE, MOBILE, WIFI }

    private val tick = object : Runnable {
        override fun run() {
            sample()
            handler.postDelayed(this, 1000)
        }
    }

    private fun counterCallback(onChange: (Int) -> Unit) = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { handler.post { onChange(+1) } }
        override fun onLost(network: Network) { handler.post { onChange(-1) } }
    }

    private val mobileCallback = counterCallback { mobileNetworks = (mobileNetworks + it).coerceAtLeast(0) }
    private val wifiCallback = counterCallback { wifiNetworks = (wifiNetworks + it).coerceAtLeast(0) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            qvaApp.settings.speedMeter.value = false
            qvaApp.settings.wifiSpeedMeter.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!enabled(this) || !canOverlay(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startAsForeground()
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!callbacksRegistered) {
            try {
                fun request(transport: Int) = NetworkRequest.Builder()
                    .addTransportType(transport)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request(NetworkCapabilities.TRANSPORT_CELLULAR), mobileCallback)
                cm.registerNetworkCallback(request(NetworkCapabilities.TRANSPORT_WIFI), wifiCallback)
                callbacksRegistered = true
            } catch (_: Exception) {
                stopSelf()
                return START_NOT_STICKY
            }
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, 1000)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (callbacksRegistered) {
            try { cm.unregisterNetworkCallback(mobileCallback) } catch (_: Exception) {}
            try { cm.unregisterNetworkCallback(wifiCallback) } catch (_: Exception) {}
            callbacksRegistered = false
        }
        removeBubble()
        super.onDestroy()
    }

    // ---------- muestreo ----------

    private fun sample() {
        val settings = qvaApp.settings
        val mobileOn = settings.speedMeter.value
        val wifiOn = settings.wifiSpeedMeter.value
        if (!mobileOn && !wifiOn) {
            stopSelf()
            return
        }
        // Con Wi-Fi conectado Android usa Wi-Fi; si no, datos móviles.
        val source = when {
            wifiOn && wifiNetworks > 0 -> Source.WIFI
            mobileOn && mobileNetworks > 0 -> Source.MOBILE
            else -> Source.NONE
        }
        val now = System.currentTimeMillis()
        if (source == Source.NONE) {
            // 5 s después de perder la conexión se elimina el botón.
            if (inactiveSince == 0L) inactiveSince = now
            if (now - inactiveSince >= REMOVE_DELAY_MS) {
                removeBubble()
                dismissedByUser = false
                lastTotal = -1L
            }
            return
        }
        inactiveSince = 0L
        if (source != lastSource) {
            lastSource = source
            lastTotal = -1L
        }
        if (dismissedByUser) return

        val unsupported = TrafficStats.UNSUPPORTED.toLong()
        val mobile = TrafficStats.getMobileRxBytes() + TrafficStats.getMobileTxBytes()
        val all = TrafficStats.getTotalRxBytes() + TrafficStats.getTotalTxBytes()
        if (TrafficStats.getMobileRxBytes() == unsupported || TrafficStats.getTotalRxBytes() == unsupported) return
        val total = if (source == Source.MOBILE) mobile else (all - mobile).coerceAtLeast(0)
        if (lastTotal >= 0) {
            // Siempre visible mientras haya conexión: sin rango mínimo de velocidad.
            val delta = (total - lastTotal).coerceAtLeast(0)
            showBubble()
            bubble?.text = SpeedMath.format(delta)
        }
        lastTotal = total
    }

    // ---------- overlay ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showBubble() {
        if (bubble != null) return
        if (!canOverlay(this)) return
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(0xCC1F2937.toInt())
            }
            text = "0 B/s"
        }
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", dp(16))
            y = prefs.getInt("y", dp(120))
        }
        tv.setOnTouchListener(DragListener(params))
        try {
            wm.addView(tv, params)
            bubble = tv
            bubbleParams = params
            visible = true
        } catch (_: Exception) {
        }
    }

    private fun removeBubble() {
        hideTrash()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        bubbleParams = null
        visible = false
    }

    private fun showTrash() {
        if (trash != null) return
        val size = dp(64)
        val box = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCCB91C1C.toInt())
            }
            addView(
                TextView(context).apply {
                    text = "✕"
                    setTextColor(Color.WHITE)
                    textSize = 24f
                    gravity = Gravity.CENTER
                },
                FrameLayout.LayoutParams(size, size)
            )
        }
        val p = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }
        try {
            wm.addView(box, p)
            trash = box
            trashParams = p
        } catch (_: Exception) {
        }
    }

    private fun hideTrash() {
        trash?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        trash = null
        trashParams = null
    }

    /** ¿El centro del botón está sobre la zona inferior central? */
    private fun overTrash(params: WindowManager.LayoutParams, v: View): Boolean {
        val dm = resources.displayMetrics
        val cx = params.x + v.width / 2f
        val cy = params.y + v.height / 2f
        val zoneCx = dm.widthPixels / 2f
        val zoneCy = dm.heightPixels - dp(48) - dp(32).toFloat()
        val radius = dp(56)
        return abs(cx - zoneCx) < radius && abs(cy - zoneCy) < radius * 1.3f
    }

    private inner class DragListener(private val params: WindowManager.LayoutParams) : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y
                    touchX = e.rawX; touchY = e.rawY
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - touchX
                    val dy = e.rawY - touchY
                    if (!dragging && (abs(dx) > dp(6) || abs(dy) > dp(6))) {
                        dragging = true
                        showTrash()
                    }
                    if (dragging) {
                        params.x = (startX + dx).toInt()
                        params.y = (startY + dy).toInt()
                        try { wm.updateViewLayout(v, params) } catch (_: Exception) {}
                        trash?.alpha = if (overTrash(params, v)) 1f else 0.6f
                        trash?.scaleX = if (overTrash(params, v)) 1.25f else 1f
                        trash?.scaleY = trash?.scaleX ?: 1f
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        if (e.action == MotionEvent.ACTION_UP && overTrash(params, v)) {
                            dismissedByUser = true
                            removeBubble()
                        } else {
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                .putInt("x", params.x).putInt("y", params.y).apply()
                            hideTrash()
                        }
                    }
                }
            }
            return true
        }
    }

    // ---------- notificación ----------

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Medidor de velocidad", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("Medidor de velocidad activo")
            .setContentText("Velocidad de tu conexión")
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        private const val CHANNEL = "speed_meter"
        private const val NOTIF_ID = 4101
        private const val PREFS = "qvautils_speed_meter"
        private const val REMOVE_DELAY_MS = 5000L
        const val ACTION_STOP = "com.example.action.STOP_SPEED_METER"

        fun enabled(context: Context): Boolean {
            val s = context.applicationContext.qvaApp.settings
            return s.speedMeter.value || s.wifiSpeedMeter.value
        }

        fun canOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

        /** Arranca o detiene el servicio según el ajuste. Seguro de llamar desde cualquier parte. */
        fun sync(context: Context) {
            val app = context.applicationContext
            try {
                if (enabled(app) && canOverlay(app)) {
                    ContextCompat.startForegroundService(app, Intent(app, SpeedMeterService::class.java))
                } else {
                    app.stopService(Intent(app, SpeedMeterService::class.java))
                }
            } catch (_: Exception) {
                // Android puede negar el inicio en segundo plano; se reintenta al abrir la app.
            }
        }
    }
}
