package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.SimCardInfo
import com.example.data.UssdParser
import com.example.data.UssdQuery
import com.example.data.UssdResult
import com.example.qvaApp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class QvaUtilsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { render(context, manager, it, status = null) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_REFRESH) return

        val app = context.qvaApp
        renderAll(context, status = context.getString(R.string.widget_loading))

        if (!app.ussdRepository.hasCallPhonePermission()) {
            renderAll(context, status = "Abre la app y da permisos")
            return
        }

        // La consulta sigue en el ámbito de la app aunque el receptor deba terminar; así el
        // widget se actualiza cuando llegue la respuesta. goAsync solo cubre la espera corta.
        val pending = goAsync()
        val job = app.appScope.launch {
            app.simManager.refresh()
            val sim = app.simManager.activeSim.value
            when (val result = app.ussdRepository.executeUssd(UssdQuery.SALDO.code, sim.subscriptionId)) {
                is UssdResult.Success -> {
                    val parsed = UssdParser.parseSaldo(result.rawResponse)
                    pushData(
                        context, parsed.saldo, parsed.datos, parsed.voz,
                        simLabel(sim, app.simManager.availableSims.value.size)
                    )
                }
                is UssdResult.Error -> renderAll(context, status = context.getString(R.string.widget_no_response))
            }
        }
        app.appScope.launch {
            withTimeoutOrNull(RECEIVER_WAIT_MS) { job.join() }
            if (job.isActive) renderAll(context, status = null)
            pending.finish()
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.widget.ACTION_WIDGET_REFRESH"
        private const val PREFS_NAME = "qvautils_widget_prefs"
        private const val RECEIVER_WAIT_MS = 8_000L

        fun simLabel(sim: SimCardInfo, totalSims: Int): String = when {
            totalSims > 1 && sim.phoneNumber.isNotBlank() -> "${sim.label} • ${sim.phoneNumber}"
            totalSims > 1 -> sim.label
            else -> "QvaUtils"
        }

        /** Guarda los últimos datos y redibuja todos los widgets. */
        fun pushData(context: Context, saldo: String, datos: String, voz: String, simLabel: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString("cached_saldo", saldo)
                .putString("cached_datos", datos)
                .putString("cached_voz", voz)
                .putString("cached_sim", simLabel)
                .apply()
            renderAll(context, status = null)
        }

        private fun renderAll(context: Context, status: String?) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QvaUtilsWidgetProvider::class.java))
            ids.forEach { render(context, manager, it, status) }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int, status: String?) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            fun cached(key: String, placeholder: Int): String =
                prefs.getString(key, "").orEmpty().ifBlank { context.getString(placeholder) }

            val views = RemoteViews(context.packageName, R.layout.widget_qvautils_layout)
            views.setTextViewText(
                R.id.tv_widget_sim_info,
                prefs.getString("cached_sim", null) ?: context.getString(R.string.app_name)
            )
            views.setTextViewText(R.id.tv_widget_saldo, cached("cached_saldo", R.string.widget_placeholder_saldo))
            views.setTextViewText(R.id.tv_widget_datos, cached("cached_datos", R.string.widget_placeholder_datos))
            views.setTextViewText(R.id.tv_widget_voz, cached("cached_voz", R.string.widget_placeholder_voz))
            views.setTextViewText(R.id.tv_widget_updated, status ?: UssdQuery.SALDO.code)

            val openApp = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Tocar el widget, y en especial "QvaUtils *222#", abre la aplicación.
            views.setOnClickPendingIntent(R.id.widget_root, openApp)
            views.setOnClickPendingIntent(R.id.widget_brand, openApp)

            val refresh = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, QvaUtilsWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_refresh, refresh)

            WidgetTheme.balance(context, views)
            manager.updateAppWidget(id, views)
        }
    }
}
