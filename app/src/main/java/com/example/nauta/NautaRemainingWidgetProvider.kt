package com.example.nauta

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Widget de pantalla de inicio con el tiempo restante y un botón para actualizarlo,
 * para quien no quiere el botón flotante. La cuenta atrás la dibuja un Chronometer,
 * así avanza sola sin gastar batería en actualizaciones.
 */
class NautaRemainingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, NautaRemainingWidgetProvider::class.java))
            ids.forEach { update(context, mgr, it) }
        }

        fun update(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val rv = RemoteViews(context.packageName, R.layout.nauta_widget_remaining)
            com.example.widget.WidgetTheme.nautaRemaining(context, rv)
            val session = NautaPrefs.loadSession(context)

            val openApp = PendingIntent.getActivity(
                context, widgetId, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.nauta_widget_root, openApp)

            val refresh = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, NautaActionReceiver::class.java).setAction(NautaService.ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.rem_refresh, refresh)

            if (session == null) {
                rv.setTextViewText(R.id.rem_subtitle, context.getString(R.string.nauta_widget_no_session))
                showText(rv, context)
                rv.setViewVisibility(R.id.rem_refresh, View.GONE)
            } else {
                rv.setTextViewText(R.id.rem_subtitle, session.username)
                rv.setViewVisibility(R.id.rem_refresh, View.VISIBLE)
                val remaining = session.remainingNow()
                if (remaining != null && remaining > 0) {
                    // Cuenta atrás: el Chronometer llega a cero en "base".
                    val base = SystemClock.elapsedRealtime() + remaining * 1000
                    rv.setChronometerCountDown(R.id.rem_chrono, true)
                    rv.setChronometer(R.id.rem_chrono, base, null, true)
                    rv.setViewVisibility(R.id.rem_chrono, View.VISIBLE)
                    rv.setViewVisibility(R.id.rem_text, View.GONE)
                } else {
                    showText(rv, context, if (remaining == 0L) "00:00:00" else null)
                }
            }

            mgr.updateAppWidget(widgetId, rv)
        }

        /** Muestra texto fijo (guiones si el portal no informó el tiempo) en lugar del cronómetro. */
        private fun showText(rv: RemoteViews, context: Context, text: String? = null) {
            rv.setChronometer(R.id.rem_chrono, SystemClock.elapsedRealtime(), null, false)
            rv.setViewVisibility(R.id.rem_chrono, View.GONE)
            rv.setViewVisibility(R.id.rem_text, View.VISIBLE)
            rv.setTextViewText(R.id.rem_text, text ?: context.getString(R.string.nauta_remaining_unknown))
        }
    }
}
