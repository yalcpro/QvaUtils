package com.example.util

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast

enum class ShortcutKind { DATA, AIRPLANE }

/**
 * Android no deja que una app normal encienda o apague los datos móviles ni el modo avión
 * (solo root, Shizuku o apps del sistema). Lo más cercano es abrir el panel del sistema, que
 * tiene el interruptor a un toque.
 */
object SystemShortcuts {

    fun open(context: Context, kind: ShortcutKind): Boolean {
        val candidates = when (kind) {
            ShortcutKind.DATA -> buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                add(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
                add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            }
            ShortcutKind.AIRPLANE -> listOf(
                Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
                Intent(Settings.ACTION_WIRELESS_SETTINGS)
            )
        }
        for (intent in candidates) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
                // prueba el siguiente
            }
        }
        Toast.makeText(context, "No se pudo abrir el ajuste del sistema.", Toast.LENGTH_SHORT).show()
        return false
    }
}

object WidgetPinner {
    /** Pide al launcher fijar un widget. false = el launcher no lo permite (hay que añadirlo a mano). */
    fun pin(context: Context, provider: Class<*>, successCallback: PendingIntent? = null): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(ComponentName(context, provider), null, successCallback)
        } catch (_: Exception) {
            false
        }
    }
}
