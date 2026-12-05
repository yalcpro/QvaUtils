package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.R
import com.example.data.QuickOperations

/** Guarda qué operación tiene asignada cada widget 1x1. */
object OperationWidgetStore {
    private const val PENDING_MAX_AGE_MS = 5 * 60 * 1000L

    private fun prefs(context: Context) =
        context.getSharedPreferences("qvautils_operation_widgets", Context.MODE_PRIVATE)

    fun save(context: Context, widgetId: Int, code: String) {
        prefs(context).edit().putString("code_$widgetId", code).apply()
    }

    fun code(context: Context, widgetId: Int): String? = prefs(context).getString("code_$widgetId", null)

    fun remove(context: Context, widgetIds: IntArray) {
        prefs(context).edit().apply { widgetIds.forEach { remove("code_$it") } }.apply()
    }

    /** Operación elegida en la app justo antes de pedir al launcher que fije el widget. */
    fun setPending(context: Context, code: String) {
        prefs(context).edit()
            .putString("pending_code", code)
            .putLong("pending_time", System.currentTimeMillis())
            .apply()
    }

    fun takePending(context: Context): String? {
        val p = prefs(context)
        val code = p.getString("pending_code", null) ?: return null
        val fresh = System.currentTimeMillis() - p.getLong("pending_time", 0L) <= PENDING_MAX_AGE_MS
        p.edit().remove("pending_code").remove("pending_time").apply()
        return code.takeIf { fresh }
    }
}

class OperationWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            try {
                // Widget recién fijado desde la app: hereda la operación que se eligió allí.
                if (OperationWidgetStore.code(context, id) == null) {
                    OperationWidgetStore.takePending(context)?.let { OperationWidgetStore.save(context, id, it) }
                }
                render(context, manager, id)
            } catch (_: Exception) {
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PINNED) {
            // El launcher confirma que fijó el widget y nos dice su id.
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                if (OperationWidgetStore.code(context, id) == null) {
                    OperationWidgetStore.takePending(context)?.let { OperationWidgetStore.save(context, id, it) }
                }
                update(context, id)
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        OperationWidgetStore.remove(context, appWidgetIds)
    }

    companion object {
        const val ACTION_PINNED = "com.example.widget.OPERATION_PINNED"

        /** Aviso que el launcher envía cuando el usuario confirma el widget fijado desde la app. */
        fun pinnedCallback(context: Context): PendingIntent {
            // Debe ser mutable para que el sistema añada el id del widget (Android 12+).
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            return PendingIntent.getBroadcast(
                context, 77,
                Intent(context, OperationWidgetProvider::class.java).setAction(ACTION_PINNED),
                flags
            )
        }

        fun update(context: Context, widgetId: Int) {
            try {
                render(context, AppWidgetManager.getInstance(context), widgetId)
            } catch (_: Exception) {
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val op = OperationWidgetStore.code(context, widgetId)?.let(QuickOperations::find)
            val views = RemoteViews(context.packageName, R.layout.widget_tile_operation)

            val click: PendingIntent = if (op == null) {
                // Sin operación: un toque abre el selector.
                views.setTextViewText(R.id.tile_label, context.getString(R.string.widget_tile_choose))
                PendingIntent.getActivity(
                    context, widgetId,
                    OperationWidgetConfigActivity.intent(context, widgetId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                views.setTextViewText(R.id.tile_label, op.title)
                PendingIntent.getActivity(
                    context, widgetId,
                    UssdRunActivity.intent(context, op.code, op.title, op.needsConfirm),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            views.setOnClickPendingIntent(R.id.widget_root, click)
            WidgetTheme.tile(context, views)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
