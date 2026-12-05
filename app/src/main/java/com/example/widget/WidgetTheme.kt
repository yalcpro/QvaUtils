package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.widget.RemoteViews
import com.example.R
import com.example.data.AppSettings
import com.example.qvaApp

/**
 * Colores de los widgets según el tema elegido en Ajustes.
 * - Predeterminado: no se toca nada; los recursos (values-night / drawable-night) siguen al sistema.
 * - Claro u Oscuro: se fuerzan fondo y colores al dibujar el widget.
 */
object WidgetTheme {
    private const val DARK_PRIMARY = 0xFFFFFFFF.toInt()
    private const val DARK_SECONDARY = 0xFF94A3B8.toInt()
    private const val DARK_ACCENT = 0xFF93C5FD.toInt()
    private const val LIGHT_PRIMARY = 0xFF0F172A.toInt()
    private const val LIGHT_SECONDARY = 0xFF475569.toInt()
    private const val LIGHT_ACCENT = 0xFF1A5FB4.toInt()

    private class Palette(val dark: Boolean) {
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY
        val accent = if (dark) DARK_ACCENT else LIGHT_ACCENT
        val bg = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
        val card = if (dark) R.drawable.widget_card_dark else R.drawable.widget_card_light
    }

    /** null = seguir al sistema. */
    private fun forced(context: Context): Palette? = when (context.qvaApp.settings.themeMode.value) {
        AppSettings.THEME_LIGHT -> Palette(false)
        AppSettings.THEME_DARK -> Palette(true)
        else -> null
    }

    private fun RemoteViews.bg(id: Int, res: Int) = setInt(id, "setBackgroundResource", res)
    private fun RemoteViews.text(ids: IntArray, color: Int) = ids.forEach { setTextColor(it, color) }

    /** ¿El tema efectivo es oscuro? (para quien necesite saberlo). */
    fun isDark(context: Context): Boolean = forced(context)?.dark
        ?: ((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)

    fun tile(context: Context, rv: RemoteViews) {
        val p = forced(context) ?: return
        rv.bg(R.id.widget_root, p.bg)
        rv.text(intArrayOf(R.id.tile_label), p.primary)
    }

    fun balance(context: Context, rv: RemoteViews) {
        val p = forced(context) ?: return
        rv.bg(R.id.widget_root, p.bg)
        intArrayOf(R.id.wcard_1, R.id.wcard_2, R.id.wcard_3).forEach { rv.bg(it, p.card) }
        rv.text(intArrayOf(R.id.wlbl_1, R.id.wlbl_2, R.id.wlbl_3, R.id.tv_widget_updated), p.secondary)
        rv.text(intArrayOf(R.id.tv_widget_sim_info), p.accent)
    }

    fun nautaAccount(context: Context, rv: RemoteViews) {
        val p = forced(context) ?: return
        rv.bg(R.id.nauta_widget_root, p.bg)
        rv.text(intArrayOf(R.id.widget_alias), p.primary)
        rv.text(intArrayOf(R.id.widget_status), p.secondary)
        rv.setInt(R.id.nw_icon, "setColorFilter", p.primary)
    }

    fun nautaRemaining(context: Context, rv: RemoteViews) {
        val p = forced(context) ?: return
        rv.bg(R.id.nauta_widget_root, p.bg)
        rv.text(intArrayOf(R.id.rem_chrono, R.id.rem_text), p.primary)
        rv.text(intArrayOf(R.id.rem_subtitle), p.secondary)
        rv.bg(R.id.rem_refresh, p.card)
        rv.setInt(R.id.rem_refresh, "setColorFilter", p.primary)
    }

    fun emergency(context: Context, rv: RemoteViews) {
        val p = forced(context) ?: return
        rv.bg(R.id.widget_root, p.bg)
        intArrayOf(R.id.em_1, R.id.em_2, R.id.em_3).forEach { rv.bg(it, p.card) }
        rv.text(intArrayOf(R.id.em_num_1, R.id.em_num_2, R.id.em_num_3), p.primary)
        rv.text(intArrayOf(R.id.em_name_1, R.id.em_name_2, R.id.em_name_3), p.secondary)
    }
}
