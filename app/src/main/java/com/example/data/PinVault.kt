package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda la clave de transferencia cifrada con una llave AES del Android Keystore (la llave
 * no sale del dispositivo). Solo se usa si el usuario activa la seguridad de transferencias.
 */
object PinVault {
    private const val ALIAS = "qvautils_transfer_pin_key"
    private const val PREFS = "qvautils_secure_prefs"
    private const val KEY_PIN = "transfer_pin"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Cada línea (SIM) tiene su propia clave. La SIM 1 usa la clave de versiones anteriores. */
    private fun keyFor(slot: Int) = if (slot <= 0) KEY_PIN else "${KEY_PIN}_$slot"

    fun hasPin(context: Context, slot: Int = 0): Boolean = prefs(context).contains(keyFor(slot))

    fun save(context: Context, pin: String, slot: Int = 0): Boolean = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs(context).edit().putString(keyFor(slot), packed).apply()
        true
    } catch (_: Exception) {
        false
    }

    /** null si no hay clave guardada o ya no se puede descifrar (en ese caso se borra). */
    fun load(context: Context, slot: Int = 0): String? {
        val packed = prefs(context).getString(keyFor(slot), null) ?: return null
        return try {
            val (iv, data) = packed.split(":").let {
                Base64.decode(it[0], Base64.NO_WRAP) to Base64.decode(it[1], Base64.NO_WRAP)
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (_: Exception) {
            clear(context, slot)
            null
        }
    }

    /** Borra la clave de una línea; si no queda ninguna, también la llave de cifrado. */
    fun clear(context: Context, slot: Int) {
        prefs(context).edit().remove(keyFor(slot)).apply()
        if (prefs(context).all.keys.none { it.startsWith(KEY_PIN) }) deleteKey()
    }

    /** Borra todas las claves guardadas y la llave de cifrado (al apagar la seguridad). */
    fun clear(context: Context) {
        val e = prefs(context).edit()
        prefs(context).all.keys.filter { it.startsWith(KEY_PIN) }.forEach { e.remove(it) }
        e.apply()
        deleteKey()
    }

    private fun deleteKey() {
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
        } catch (_: Exception) {
        }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
