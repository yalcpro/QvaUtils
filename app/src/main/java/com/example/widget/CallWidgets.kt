package com.example.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.R

/** Tipos de llamada que puede lanzar el widget de acceso directo. */
enum class CallKind(val prefix: String, val title: String, val short: String) {
    NORMAL("", "Llamada normal", "Llamar"),
    COLLECT("*99", "Llamada con *99", "*99"),
    PRIVATE("#31#", "Llamada privada", "Privada");

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

data class CallConfig(val kind: CallKind, val number: String, val label: String) {
    val dial: String get() = kind.prefix + number
    val shownLabel: String get() = label.ifBlank { if (kind == CallKind.NORMAL) number else kind.short }
}

/** Qué número lleva cada widget de llamada colocado. */
object CallWidgetStore {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("qvautils_call_widgets", Context.MODE_PRIVATE)

    fun save(c: Context, widgetId: Int, cfg: CallConfig) {
        sp(c).edit().putString("w$widgetId", listOf(cfg.kind.name, cfg.number, cfg.label).joinToString("\u0001")).apply()
    }

    fun load(c: Context, widgetId: Int): CallConfig? {
        val p = sp(c).getString("w$widgetId", null)?.split("\u0001") ?: return null
        if (p.size < 3) return null
        return CallConfig(CallKind.from(p[0]), p[1], p[2])
    }

    fun remove(c: Context, widgetId: Int) = sp(c).edit().remove("w$widgetId").apply()
}

object CallLauncher {
    /** Llama directo si hay permiso; si no, abre el marcador con el número escrito. */
    fun intent(context: Context, number: String): Intent {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        return Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun pending(context: Context, requestCode: Int, number: String): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode, intent(context, number),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

/** Widget 1x1: llamada directa, con *99 o privada a un número específico. */
class CallWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { update(context, manager, it) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { CallWidgetStore.remove(context, it) }
    }

    companion object {
        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_tile_call)
                val cfg = CallWidgetStore.load(context, id)
                if (cfg != null) {
                    views.setTextViewText(R.id.tile_label, cfg.shownLabel)
                    views.setOnClickPendingIntent(R.id.widget_root, CallLauncher.pending(context, 7000 + id, cfg.dial))
                } else {
                    // Sin configurar: abre el configurador para elegir el número.
                    val open = PendingIntent.getActivity(
                        context, 7000 + id,
                        Intent(context, CallWidgetConfigActivity::class.java)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, open)
                }
                WidgetTheme.tile(context, views)
                manager.updateAppWidget(id, views)
            } catch (_: Exception) {
            }
        }
    }
}

/** Widget 3x1 con las llamadas de emergencia (104, 105 y 106). */
class EmergencyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_emergency)
                views.setOnClickPendingIntent(R.id.em_1, CallLauncher.pending(context, 7101, "104"))
                views.setOnClickPendingIntent(R.id.em_2, CallLauncher.pending(context, 7102, "105"))
                views.setOnClickPendingIntent(R.id.em_3, CallLauncher.pending(context, 7103, "106"))
                WidgetTheme.emergency(context, views)
                manager.updateAppWidget(id, views)
            } catch (_: Exception) {
            }
        }
    }
}
