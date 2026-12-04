package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.util.Haptics
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed class UssdResult {
    data class Success(val rawResponse: String) : UssdResult()
    data class Error(val message: String, val originalCode: String = "") : UssdResult()
}

class UssdRepository(
    context: Context,
    private val settings: AppSettings
) {
    private val appContext = context.applicationContext
    private val telephonyManager by lazy {
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }

    // Android procesa una sola sesión USSD a la vez: se encolan para que no se pisen
    // (app + widget + varias consultas seguidas).
    private val ussdLock = Mutex()

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    private fun telephonyFor(subscriptionId: Int): TelephonyManager? {
        val base = telephonyManager ?: return null
        if (subscriptionId < 0) return base
        return try {
            base.createForSubscriptionId(subscriptionId)
        } catch (_: Exception) {
            base
        }
    }

    /**
     * Ejecuta un código USSD en segundo plano y devuelve la respuesta.
     * Nunca se queda colgado: si la red no contesta en [timeoutMs] devuelve un error.
     */
    suspend fun executeUssd(
        ussdCode: String,
        subscriptionId: Int = -1,
        timeoutMs: Long = USSD_TIMEOUT_MS
    ): UssdResult {
        if (!hasCallPhonePermission()) {
            return UssdResult.Error("Se requiere el permiso de llamadas para consultar códigos USSD.", ussdCode)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return UssdResult.Error("La consulta en segundo plano requiere Android 8.0 o superior.", ussdCode)
        }
        val tm = telephonyFor(subscriptionId)
            ?: return UssdResult.Error("Servicio de telefonía no disponible en este dispositivo.", ussdCode)

        val result = ussdLock.withLock {
            withTimeoutOrNull(timeoutMs) { sendRequest(tm, ussdCode) }
        } ?: UssdResult.Error("La red no respondió a tiempo. Inténtalo de nuevo.", ussdCode)

        if (result is UssdResult.Success && settings.vibrateOnUssd.value) {
            Haptics.tick(appContext)
        }
        return result
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun sendRequest(tm: TelephonyManager, code: String): UssdResult =
        suspendCancellableCoroutine { cont ->
            try {
                tm.sendUssdRequest(
                    code,
                    object : TelephonyManager.UssdResponseCallback() {
                        override fun onReceiveUssdResponse(
                            telephonyManager: TelephonyManager?,
                            request: String?,
                            response: CharSequence?
                        ) {
                            val text = response?.toString()?.trim().orEmpty()
                            if (cont.isActive) {
                                cont.resume(
                                    UssdResult.Success(
                                        text.ifEmpty { "Operación completada por la red sin mensaje adicional." }
                                    )
                                )
                            }
                        }

                        override fun onReceiveUssdResponseFailed(
                            telephonyManager: TelephonyManager?,
                            request: String?,
                            failureCode: Int
                        ) {
                            val message = when (failureCode) {
                                TelephonyManager.USSD_RETURN_FAILURE ->
                                    "La red no pudo procesar la solicitud USSD."
                                TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL ->
                                    "Servicio USSD no disponible temporalmente."
                                else -> "Error al consultar USSD (código $failureCode)."
                            }
                            if (cont.isActive) cont.resume(UssdResult.Error(message, code))
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (e: SecurityException) {
                if (cont.isActive) {
                    cont.resume(UssdResult.Error("Permiso denegado por el sistema.", code))
                }
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(
                        UssdResult.Error("No se pudo ejecutar: ${e.localizedMessage ?: "error desconocido"}", code)
                    )
                }
            }
        }

    /** Abre el marcador (o llama directamente) con el código USSD codificado. */
    fun openDialerFallback(
        ussdCode: String,
        slotIndex: Int = 0,
        subscriptionId: Int = -1,
        directCall: Boolean = false
    ) {
        val uri = Uri.parse("tel:" + Uri.encode(ussdCode))
        val action = if (directCall && hasCallPhonePermission()) Intent.ACTION_CALL else Intent.ACTION_DIAL

        val intent = Intent(action, uri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra("com.android.phone.extra.slot", slotIndex)
            putExtra("simSlot", slotIndex)
            putExtra("slot", slotIndex)
            phoneAccountFor(slotIndex, subscriptionId)?.let {
                putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it)
            }
            if (subscriptionId >= 0) putExtra(SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX, subscriptionId)
        }

        try {
            appContext.startActivity(intent)
        } catch (_: Exception) {
            try {
                appContext.startActivity(Intent(Intent.ACTION_DIAL, uri).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Cuenta de llamadas de la SIM elegida, para que el marcador use esa línea. Se busca por ICCID
     * y, si el sistema no lo entrega (Android 10+), por el orden de las ranuras.
     */
    @SuppressLint("MissingPermission")
    private fun phoneAccountFor(slotIndex: Int, subscriptionId: Int): PhoneAccountHandle? {
        if (subscriptionId < 0) return null
        return try {
            val telecom = appContext.getSystemService(TelecomManager::class.java) ?: return null
            val accounts = telecom.callCapablePhoneAccounts
            val iccId = appContext.getSystemService(SubscriptionManager::class.java)
                ?.getActiveSubscriptionInfo(subscriptionId)?.iccId.orEmpty()
            val byIcc = if (iccId.isNotBlank()) {
                accounts.firstOrNull { it.id.isNotBlank() && (it.id.startsWith(iccId) || iccId.startsWith(it.id)) }
            } else null
            byIcc ?: if (accounts.size > 1) accounts.getOrNull(slotIndex) else null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val USSD_TIMEOUT_MS = 30_000L
    }
}
