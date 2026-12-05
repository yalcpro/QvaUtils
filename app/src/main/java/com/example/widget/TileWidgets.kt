package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.example.R
import com.example.util.ShortcutKind

/**
 * Widget 1x1 que abre el panel del sistema para datos móviles o modo avión.
 * El icono y el texto están fijos en el layout; aquí solo se enlaza el toque.
 */
abstract class ShortcutWidgetProvider(
    private val kind: ShortcutKind,
    @LayoutRes private val layout: Int
) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        try {
            val click = PendingIntent.getActivity(
                context, kind.ordinal + 100,
                SystemShortcutActivity.intent(context, kind),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            appWidgetIds.forEach { id ->
                val views = RemoteViews(context.packageName, layout)
                views.setOnClickPendingIntent(R.id.widget_root, click)
                WidgetTheme.tile(context, views)
                manager.updateAppWidget(id, views)
            }
        } catch (_: Exception) {
            // Si algo falla, el widget conserva su diseño inicial en lugar de mostrar un error.
        }
    }
}

class DataWidgetProvider : ShortcutWidgetProvider(ShortcutKind.DATA, R.layout.widget_tile_data)

class AirplaneWidgetProvider : ShortcutWidgetProvider(ShortcutKind.AIRPLANE, R.layout.widget_tile_airplane)
