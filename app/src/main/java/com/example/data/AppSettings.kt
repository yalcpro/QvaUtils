package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ajuste booleano observable y persistente. */
class BoolSetting(
    private val prefs: SharedPreferences,
    private val key: String,
    default: Boolean
) {
    private val _flow = MutableStateFlow(prefs.getBoolean(key, default))
    val flow: StateFlow<Boolean> = _flow.asStateFlow()

    var value: Boolean
        get() = _flow.value
        set(newValue) {
            _flow.value = newValue
            prefs.edit().putBoolean(key, newValue).apply()
        }
}

/** Ajuste decimal observable y persistente. */
class FloatSetting(
    private val prefs: SharedPreferences,
    private val key: String,
    default: Float
) {
    private val _flow = MutableStateFlow(prefs.getFloat(key, default))
    val flow: StateFlow<Float> = _flow.asStateFlow()

    var value: Float
        get() = _flow.value
        set(newValue) {
            _flow.value = newValue
            prefs.edit().putFloat(key, newValue).apply()
        }
}

/** Ajuste entero observable y persistente. */
class IntSetting(
    private val prefs: SharedPreferences,
    private val key: String,
    default: Int
) {
    private val _flow = MutableStateFlow(prefs.getInt(key, default))
    val flow: StateFlow<Int> = _flow.asStateFlow()

    var value: Int
        get() = _flow.value
        set(newValue) {
            _flow.value = newValue
            prefs.edit().putInt(key, newValue).apply()
        }
}

/** Ajustes de la app. Las claves se mantienen iguales a las versiones anteriores. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("qvautils_settings_prefs", Context.MODE_PRIVATE)

    val dualSimCompactView = BoolSetting(prefs, "pref_dual_sim_compact_view", false)
    val autoWidgetSync = BoolSetting(prefs, "pref_auto_widget_sync", true)
    val vibrateOnUssd = BoolSetting(prefs, "pref_vibration_ussd", false)
    val confirmTransfers = BoolSetting(prefs, "pref_confirm_transfers", true)
    val showUssdCodes = BoolSetting(prefs, "pref_show_ussd_codes", true)
    // Nauta
    val nautaFloatingTimer = BoolSetting(prefs, "pref_nauta_floating_timer", true)
    val nautaFloatingRemaining = BoolSetting(prefs, "pref_nauta_floating_remaining", true)
    val nautaFloatingLogout = BoolSetting(prefs, "pref_nauta_floating_logout", false)
    val wifiSpeedMeter = BoolSetting(prefs, "pref_wifi_speed_meter", false)
    val speedMeter = BoolSetting(prefs, "pref_speed_meter", false)
    val requireAuthForNautaEdit = BoolSetting(prefs, "pref_require_auth_nauta_edit", false)
    val fontStyle = IntSetting(prefs, "pref_font_style", 0)
    val themeMode = IntSetting(prefs, "pref_theme_mode", THEME_SYSTEM)
    val requireAuthForTransfer = BoolSetting(prefs, "pref_require_auth_transfer", false)

    // Accesibilidad
    val lockPortrait = BoolSetting(prefs, "pref_lock_portrait", false)
    val ignoreSystemFontScale = BoolSetting(prefs, "pref_ignore_system_font_scale", true)
    val textScale = FloatSetting(prefs, "pref_text_scale", 1f)
    val uiScale = FloatSetting(prefs, "pref_ui_scale", 1f)

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        const val TEXT_SCALE_MIN = 0.8f
        const val TEXT_SCALE_MAX = 1.6f
        const val UI_SCALE_MIN = 0.8f
        const val UI_SCALE_MAX = 1.3f
    }
}
