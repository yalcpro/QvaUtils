package com.example.nauta

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Servicio en primer plano que:
 *  - inicia/cierra la sesión en el portal (así el proceso sigue vivo durante la petición),
 *  - muestra la notificación con cronómetro,
 *  - dibuja el botón flotante (tiempo transcurrido y restante, velocidad, botón de salir),
 *  - detiene la sesión si el Wi-Fi se pierde durante 15 segundos.
 */
class NautaService : Service() {

    companion object {
        const val ACTION_LOGIN = "com.example.nauta.action.LOGIN"
        const val ACTION_LOGOUT = "com.example.nauta.action.LOGOUT"
        const val ACTION_RESUME = "com.example.nauta.action.RESUME"
        const val ACTION_REFRESH = "com.example.nauta.action.REFRESH"
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val ACTION_STATE_CHANGED = "com.example.nauta.action.STATE_CHANGED"

        private const val CHANNEL = "nauta_session"
        private const val NOTIF_ID = 4102

        /** Espera tras un error de cierre de sesión antes de detener el contador. */
        private const val LOGOUT_ERROR_DELAY_MS = 3_000L

        /** Tiempo sin Wi-Fi tras el cual se detiene la sesión. */
        private const val WIFI_LOSS_TIMEOUT_MS = 15_000L

        @Volatile
        var running = false
            private set

        fun start(ctx: Context, action: String, accountId: String? = null) {
            val i = Intent(ctx, NautaService::class.java).setAction(action)
            if (accountId != null) i.putExtra(EXTRA_ACCOUNT_ID, accountId)
            ContextCompat.startForegroundService(ctx, i)
        }
    }

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    // Botón flotante
    private var wm: WindowManager? = null
    private var overlay: View? = null
    private var timerView: TextView? = null
    private var remainingView: TextView? = null
    private var speedView: TextView? = null
    private var logoutView: View? = null
    private var trashView: View? = null
    private var overlayDismissed = false

    // Medidor de velocidad
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastSpeedAt = 0L

    // Estado
    @Volatile
    private var closing = false
    private var tickCount = 0
    private var netCallback: ConnectivityManager.NetworkCallback? = null

    private val wifiLostCheck = Runnable {
        if (NautaPrefs.loadSession(this) != null && NautaClient.wifiNetwork(this) == null) {
            NautaPrefs.clearSession(this)
            Toast.makeText(this, R.string.nauta_msg_wifi_lost, Toast.LENGTH_LONG).show()
            finishSession()
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val s = NautaPrefs.loadSession(this@NautaService)
            if (s == null) {
                removeOverlay()
                return
            }
            applyOverlay(s)
            tickCount++
            if (tickCount % 30 == 0) updateNotification()
            if (tickCount % 60 == 0 && !closing) io.execute { syncRemaining() }
            main.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        createChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Obligatorio llamar a startForeground enseguida tras startForegroundService.
        val existing = NautaPrefs.loadSession(this)
        startForegroundCompat(buildNotification(getString(R.string.nauta_notif_working), existing))

        when (intent?.action) {
            ACTION_LOGIN -> {
                overlayDismissed = false
                val id = intent.getStringExtra(EXTRA_ACCOUNT_ID)
                io.execute { doLogin(id) }
            }
            ACTION_LOGOUT -> io.execute { doLogout() }
            ACTION_REFRESH -> {
                if (existing != null) {
                    main.post { showSession(existing) }
                    io.execute { refreshRemaining() }
                } else {
                    finishSession()
                }
            }
            ACTION_RESUME -> {
                if (existing != null) {
                    main.post { showSession(existing) }
                    io.execute { syncRemaining() }
                } else {
                    finishSession()
                }
            }
            else -> finishSession()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        main.removeCallbacksAndMessages(null)
        stopWifiWatch()
        removeOverlay()
        io.shutdown()
        super.onDestroy()
    }

    // ------------------------------------------------------------ login / logout

    private fun doLogin(accountId: String?) {
        try {
            if (NautaPrefs.loadSession(this) != null) {
                fail(getString(R.string.nauta_err_already_active), keepSession = true)
                return
            }
            val account = accountId?.let { NautaAccountStore(this).get(it) }
            if (account == null) {
                fail(getString(R.string.nauta_err_account_missing))
                return
            }
            val session = NautaClient.login(this, account)
            NautaPrefs.saveSession(this, session)
            main.post { showSession(session) }
            syncRemaining()
        } catch (e: Exception) {
            fail(e.message ?: getString(R.string.nauta_err_generic))
        }
    }

    private fun doLogout() {
        if (closing) return
        val s = NautaPrefs.loadSession(this)
        if (s == null) {
            main.post { finishSession() }
            return
        }
        try {
            NautaClient.logout(this, s)
            NautaPrefs.clearSession(this)
            main.post {
                Toast.makeText(this, R.string.nauta_msg_logged_out, Toast.LENGTH_SHORT).show()
                finishSession()
            }
        } catch (e: Exception) {
            // Error al cerrar: esperar 3 s, detener el contador y permitir iniciar de nuevo.
            closing = true
            main.post {
                Toast.makeText(
                    this,
                    getString(R.string.nauta_err_logout_stopping, e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
                main.postDelayed({
                    NautaPrefs.clearSession(this)
                    closing = false
                    finishSession()
                }, LOGOUT_ERROR_DELAY_MS)
            }
        }
    }

    private fun fail(message: String, keepSession: Boolean = false) {
        main.post {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            val s = if (keepSession) NautaPrefs.loadSession(this) else null
            if (s != null) showSession(s) else finishSession()
        }
    }

    /** Consulta el tiempo restante al portal y lo guarda. Se ejecuta en el hilo de red. */
    private fun syncRemaining() {
        val s = NautaPrefs.loadSession(this) ?: return
        try {
            val secs = NautaClient.remainingSeconds(this, s) ?: return
            NautaPrefs.saveRemaining(this, secs, System.currentTimeMillis())
            main.post {
                updateNotification()
                refreshWidgets()
            }
        } catch (_: Exception) {
            // Sin dato nuevo: se sigue contando con el último conocido.
        }
    }

    /**
     * Actualización pedida por el usuario: consulta el tiempo restante real al portal
     * (mientras se navega el portal lo recarga) y avisa del resultado.
     */
    private fun refreshRemaining() {
        val s = NautaPrefs.loadSession(this)
        if (s == null) {
            main.post { finishSession() }
            return
        }
        val message = try {
            val secs = NautaClient.remainingSeconds(this, s)
            if (secs == null) {
                getString(R.string.nauta_err_remaining_format)
            } else {
                NautaPrefs.saveRemaining(this, secs, System.currentTimeMillis())
                getString(R.string.nauta_msg_remaining_updated, formatSeconds(secs))
            }
        } catch (e: Exception) {
            getString(R.string.nauta_err_remaining, e.message ?: "")
        }
        main.post {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            updateNotification()
            notifyStateChanged()
        }
    }

    // ------------------------------------------------------------ estado en pantalla

    private fun showSession(s: Session) {
        updateNotification()
        main.removeCallbacks(tick)
        main.post(tick)
        startWifiWatch()
        notifyStateChanged()
    }

    private fun finishSession() {
        main.removeCallbacks(tick)
        main.removeCallbacks(wifiLostCheck)
        stopWifiWatch()
        removeOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        notifyStateChanged()
        stopSelf()
    }

    private fun notifyStateChanged() {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName))
        refreshWidgets()
    }

    private fun refreshWidgets() {
        NautaAccountWidgetProvider.refresh(this)
        NautaRemainingWidgetProvider.refresh(this)
    }

    // ------------------------------------------------------------ vigilancia del Wi-Fi

    private fun startWifiWatch() {
        if (netCallback == null) {
            val cm = getSystemService(ConnectivityManager::class.java)
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    main.post { main.removeCallbacks(wifiLostCheck) }
                }

                override fun onLost(network: Network) {
                    main.post { scheduleWifiLossCheck() }
                }
            }
            try {
                cm?.registerNetworkCallback(request, cb)
                netCallback = cb
            } catch (_: Exception) {
            }
        }
        // Si ya no hay Wi-Fi al empezar, el plazo de 15 s corre desde ahora.
        if (NautaClient.wifiNetwork(this) == null) scheduleWifiLossCheck()
    }

    private fun scheduleWifiLossCheck() {
        main.removeCallbacks(wifiLostCheck)
        main.postDelayed(wifiLostCheck, WIFI_LOSS_TIMEOUT_MS)
    }

    private fun stopWifiWatch() {
        val cb = netCallback ?: return
        try {
            getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        }
        netCallback = null
    }

    // ------------------------------------------------------------ botón flotante

    private fun applyOverlay(s: Session) {
        val showTimer = NautaPrefs.floatingTimer(this)
        val showRemaining = NautaPrefs.floatingRemaining(this)
        val showLogout = NautaPrefs.floatingLogout(this)
        val showSpeed = NautaPrefs.floatingSpeed(this)
        if (overlayDismissed ||
            (!showTimer && !showRemaining && !showLogout && !showSpeed) ||
            !NautaPrefs.canDrawOverlay(this)
        ) {
            removeOverlay()
            return
        }
        if (overlay == null) addOverlay()

        val now = System.currentTimeMillis()
        timerView?.visibility = if (showTimer) View.VISIBLE else View.GONE
        if (showTimer) timerView?.text = formatElapsed(now - s.startMillis)
        remainingView?.visibility = if (showRemaining) View.VISIBLE else View.GONE
        if (showRemaining) {
            // Si el portal aún no informó el tiempo restante se muestra un guion.
            val rem = s.remainingNow(now)?.let { formatSeconds(it) } ?: "--:--:--"
            remainingView?.text = getString(R.string.nauta_overlay_remaining, rem)
        }
        logoutView?.visibility = if (showLogout) View.VISIBLE else View.GONE
        speedView?.visibility = if (showSpeed) View.VISIBLE else View.GONE
        if (showSpeed) updateSpeed() else lastSpeedAt = 0L
    }

    private fun updateSpeed() {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        if (totalRx == TrafficStats.UNSUPPORTED.toLong() || totalTx == TrafficStats.UNSUPPORTED.toLong()) {
            speedView?.text = "—"
            return
        }
        // Tráfico por Wi-Fi = total menos datos móviles.
        val rx = totalRx - TrafficStats.getMobileRxBytes().coerceAtLeast(0)
        val tx = totalTx - TrafficStats.getMobileTxBytes().coerceAtLeast(0)
        val now = SystemClock.elapsedRealtime()
        var down = 0.0
        var up = 0.0
        if (lastSpeedAt != 0L && now > lastSpeedAt) {
            val dt = (now - lastSpeedAt) / 1000.0
            down = (rx - lastRx) / dt
            up = (tx - lastTx) / dt
        }
        lastRx = rx
        lastTx = tx
        lastSpeedAt = now
        speedView?.text = getString(R.string.nauta_overlay_speed, formatSpeed(down), formatSpeed(up))
    }

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun dp(v: Int) = v * resources.displayMetrics.density

    @Suppress("DEPRECATION")
    private fun screenSize(manager: WindowManager): Pair<Int, Int> {
        val dm = DisplayMetrics()
        manager.defaultDisplay.getRealMetrics(dm)
        return dm.widthPixels to dm.heightPixels
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun addOverlay() {
        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = LayoutInflater.from(this).inflate(R.layout.nauta_overlay_floating, null)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = NautaPrefs.overlayX(this@NautaService)
            y = NautaPrefs.overlayY(this@NautaService)
        }

        // Arrastrar el botón; al soltarlo sobre la papelera inferior se oculta.
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        view.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y
                    touchX = e.rawX; touchY = e.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (e.rawX - touchX).toInt()
                    lp.y = startY + (e.rawY - touchY).toInt()
                    if (!moved && (abs(e.rawX - touchX) > 10 || abs(e.rawY - touchY) > 10)) {
                        moved = true
                        showTrash(manager)
                    }
                    manager.updateViewLayout(view, lp)
                    if (moved) setTrashActive(isOverTrash(manager, view, lp))
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val drop = e.action == MotionEvent.ACTION_UP && moved && isOverTrash(manager, view, lp)
                    hideTrash(manager)
                    if (drop) dismissOverlay() else NautaPrefs.setOverlayPos(this, lp.x, lp.y)
                    true
                }
                else -> false
            }
        }

        timerView = view.findViewById(R.id.overlay_timer)
        remainingView = view.findViewById(R.id.overlay_remaining)
        speedView = view.findViewById(R.id.overlay_speed)
        logoutView = view.findViewById<View>(R.id.overlay_logout).also {
            it.setOnClickListener { start(this, ACTION_LOGOUT) }
        }

        try {
            manager.addView(view, lp)
            wm = manager
            overlay = view
        } catch (e: Exception) {
            // Sin permiso o ventana no permitida: seguimos sin botón flotante.
            overlay = null
        }
    }

    @SuppressLint("InflateParams")
    private fun showTrash(manager: WindowManager) {
        if (trashView != null) return
        val v = LayoutInflater.from(this).inflate(R.layout.nauta_overlay_trash, null)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(TRASH_MARGIN_DP).toInt()
        }
        try {
            manager.addView(v, lp)
            trashView = v
        } catch (_: Exception) {
        }
    }

    private fun hideTrash(manager: WindowManager?) {
        val v = trashView ?: return
        try {
            manager?.removeView(v)
        } catch (_: Exception) {
        }
        trashView = null
    }

    private fun setTrashActive(active: Boolean) {
        trashView?.apply {
            scaleX = if (active) 1.35f else 1f
            scaleY = if (active) 1.35f else 1f
        }
    }

    private fun isOverTrash(manager: WindowManager, view: View, lp: WindowManager.LayoutParams): Boolean {
        val (sw, sh) = screenSize(manager)
        val bubbleX = lp.x + view.width / 2f
        val bubbleY = lp.y + view.height / 2f
        val trashX = sw / 2f
        val trashY = sh - dp(TRASH_MARGIN_DP) - dp(TRASH_SIZE_DP) / 2f
        val dx = bubbleX - trashX
        val dy = bubbleY - trashY
        val reach = dp(TRASH_REACH_DP)
        return dx * dx + dy * dy < reach * reach
    }

    /** Oculta el botón flotante hasta que se inicie la próxima sesión. */
    private fun dismissOverlay() {
        overlayDismissed = true
        removeOverlay()
        Toast.makeText(this, R.string.nauta_msg_overlay_hidden, Toast.LENGTH_SHORT).show()
    }

    private fun removeOverlay() {
        hideTrash(wm)
        val v = overlay ?: return
        try {
            wm?.removeView(v)
        } catch (_: Exception) {
        }
        overlay = null
        timerView = null
        remainingView = null
        speedView = null
        logoutView = null
        lastSpeedAt = 0L
    }

    // ------------------------------------------------------------ notificación

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL, getString(R.string.nauta_channel_name), NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    /** Refresca la notificación solo si sigue habiendo sesión y el servicio está vivo. */
    private fun updateNotification() {
        if (!running) return
        val s = NautaPrefs.loadSession(this) ?: return
        val rem = s.remainingNow()
        val text = if (rem != null)
            getString(R.string.nauta_notif_connected_remaining, s.username, formatSeconds(rem))
        else
            getString(R.string.nauta_notif_connected, s.username)
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text, s))
    }

    private fun buildNotification(text: String, session: Session?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val logout = PendingIntent.getService(
            this, 1, Intent(this, NautaService::class.java).setAction(ACTION_LOGOUT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val refresh = PendingIntent.getService(
            this, 2, Intent(this, NautaService::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_nauta_wifi)
            .setContentTitle(getString(R.string.nauta_app_name))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (session != null) {
            b.setUsesChronometer(true)
                .setWhen(session.startMillis)
                .addAction(0, getString(R.string.nauta_action_refresh), refresh)
                .addAction(0, getString(R.string.nauta_action_logout), logout)
        }
        return b.build()
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }
}

private const val TRASH_SIZE_DP = 56
private const val TRASH_MARGIN_DP = 56
private const val TRASH_REACH_DP = 80
