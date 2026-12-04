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

/** Ajustes de la app. Las claves se mantienen iguales a las versiones anteriores. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("qvautils_settings_prefs", Context.MODE_PRIVATE)

    val dualSimCompactView = BoolSetting(prefs, "pref_dual_sim_compact_view", false)
    val autoWidgetSync = BoolSetting(prefs, "pref_auto_widget_sync", true)
    val vibrateOnUssd = BoolSetting(prefs, "pref_vibration_ussd", false)
    val confirmTransfers = BoolSetting(prefs, "pref_confirm_transfers", true)
    val showUssdCodes = BoolSetting(prefs, "pref_show_ussd_codes", true)
    val requireAuthForTransfer = BoolSetting(prefs, "pref_require_auth_transfer", false)
}
