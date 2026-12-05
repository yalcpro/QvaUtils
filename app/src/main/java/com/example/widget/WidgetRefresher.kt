package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Vuelve a dibujar todos los widgets. Tras actualizar la app, el launcher puede conservar
 * versiones antiguas de los widgets (con valores cruzados o un error); esto las reemplaza.
 */
object WidgetRefresher {
    private val providers = listOf(
        QvaUtilsWidgetProvider::class.java,
        OperationWidgetProvider::class.java,
        DataWidgetProvider::class.java,
        AirplaneWidgetProvider::class.java,
        com.example.nauta.NautaAccountWidgetProvider::class.java,
        com.example.nauta.NautaRemainingWidgetProvider::class.java,
        CallWidgetProvider::class.java,
        EmergencyWidgetProvider::class.java
    )

    fun refreshAll(context: Context) {
        try {
            val manager = AppWidgetManager.getInstance(context)
            for (provider in providers) {
                val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                if (ids.isEmpty()) continue
                context.sendBroadcast(
                    Intent(context, provider)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                )
            }
        } catch (_: Exception) {
        }
    }
}

/** Refresca los widgets cuando la app se actualiza. */
class PackageUpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) WidgetRefresher.refreshAll(context)
    }
}
