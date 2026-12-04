package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SimCardInfo(
    val slotIndex: Int,        // 0 = SIM 1, 1 = SIM 2
    val subscriptionId: Int,   // -1 si no se pudo detectar
    val carrierName: String,
    val phoneNumber: String    // el que escribió el usuario, o el detectado; "" si no hay
) {
    val label: String get() = "SIM ${slotIndex + 1}"
}

class SimManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("qvautils_sim_prefs", Context.MODE_PRIVATE)

    private val _availableSims = MutableStateFlow(listOf(placeholderSim()))
    val availableSims: StateFlow<List<SimCardInfo>> = _availableSims.asStateFlow()

    private val _activeSim = MutableStateFlow(_availableSims.value.first())
    val activeSim: StateFlow<SimCardInfo> = _activeSim.asStateFlow()

    init {
        refresh()
    }

    private fun placeholderSim() = SimCardInfo(
        slotIndex = 0,
        subscriptionId = -1,
        carrierName = "Cubacel",
        phoneNumber = manualNumber(0).ifBlank { prefs.getString(detectedKey(0), "").orEmpty() }
    )

    // El número escrito a mano por el usuario manda sobre el detectado.
    // "sim_custom_num_" es la clave de versiones anteriores y se conserva para no perder datos.
    private fun manualNumber(slot: Int): String =
        prefs.getString(manualKey(slot), null)
            ?: prefs.getString("sim_custom_num_$slot", "").orEmpty()

    private fun manualKey(slot: Int) = "manual_num_$slot"
    private fun detectedKey(slot: Int) = "detected_num_$slot"

    /** Vuelve a leer las SIM activas. Es barato; se llama al volver a la app. */
    @SuppressLint("MissingPermission")
    fun refresh() {
        val sims = readActiveSims().ifEmpty { listOf(placeholderSim()) }.sortedBy { it.slotIndex }
        _availableSims.value = sims

        val wantedSlot = prefs.getInt(KEY_ACTIVE_SLOT, 0)
        _activeSim.value = sims.firstOrNull { it.slotIndex == wantedSlot } ?: sims.first()
    }

    @SuppressLint("MissingPermission")
    private fun readActiveSims(): List<SimCardInfo> {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            appContext, android.Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return emptyList()

        return try {
            val subscriptionManager = appContext.getSystemService(SubscriptionManager::class.java)
                ?: return emptyList()
            // Ordena por ranura física (las eSIM/ranuras raras con índice negativo van al final) y
            // reasigna 0 y 1 si el sistema devuelve índices fuera de rango o repetidos; así el
            // selector, la caché y las consultas siempre usan la misma ranura 0 o 1.
            val subs = subscriptionManager.activeSubscriptionInfoList.orEmpty()
                .sortedBy { if (it.simSlotIndex < 0) Int.MAX_VALUE else it.simSlotIndex }
                .take(MAX_SIMS)
            val slotsAreValid = subs.map { it.simSlotIndex }.let { slots ->
                slots.all { it in 0 until MAX_SIMS } && slots.distinct().size == slots.size
            }
            subs.mapIndexed { index, sub ->
                val slot = if (slotsAreValid) sub.simSlotIndex else index
                val detected = detectNumber(subscriptionManager, sub)
                if (detected.isNotBlank()) {
                    prefs.edit().putString(detectedKey(slot), detected).apply()
                }
                val number = manualNumber(slot).ifBlank {
                    detected.ifBlank { prefs.getString(detectedKey(slot), "").orEmpty() }
                }
                SimCardInfo(
                    slotIndex = slot,
                    subscriptionId = sub.subscriptionId,
                    carrierName = sub.carrierName?.toString()?.ifBlank { null } ?: "Cubacel",
                    phoneNumber = number
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission", "HardwareIds")
    @Suppress("DEPRECATION")
    private fun detectNumber(manager: SubscriptionManager, sub: SubscriptionInfo): String {
        val candidates = sequence {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                yield(runCatching { manager.getPhoneNumber(sub.subscriptionId) }.getOrNull())
            }
            yield(runCatching { sub.number }.getOrNull())
            yield(runCatching {
                (appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)
                    ?.createForSubscriptionId(sub.subscriptionId)?.line1Number
            }.getOrNull())
        }
        return candidates.map { cleanCubanNumber(it.orEmpty()) }.firstOrNull { it.isNotBlank() }.orEmpty()
    }

    fun selectSimSlot(slotIndex: Int) {
        prefs.edit().putInt(KEY_ACTIVE_SLOT, slotIndex).apply()
        _availableSims.value.firstOrNull { it.slotIndex == slotIndex }?.let { _activeSim.value = it }
    }

    /** Guarda el número escrito por el usuario. Vacío = volver a usar el detectado. */
    fun setCustomPhoneNumber(slotIndex: Int, newNumber: String) {
        val clean = cleanCubanNumber(newNumber)
        prefs.edit().apply {
            if (clean.isBlank()) remove(manualKey(slotIndex)) else putString(manualKey(slotIndex), clean)
        }.apply()
        refresh()
    }

    private companion object {
        const val KEY_ACTIVE_SLOT = "active_sim_slot"
        const val MAX_SIMS = 2
    }
}
