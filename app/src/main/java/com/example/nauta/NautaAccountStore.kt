package com.example.nauta

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cuentas Nauta guardadas, cifradas con una llave AES del Android Keystore
 * (sin dependencias extra; la llave no sale del dispositivo).
 */
class NautaAccountStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("qvautils_nauta_accounts", Context.MODE_PRIVATE)

    fun all(): List<Account> {
        val packed = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(decrypt(packed))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Account(o.getString("id"), o.getString("alias"), o.getString("username"), o.getString("password"))
            }
        } catch (_: Exception) {
            emptyList() // llave perdida o datos dañados
        }
    }

    fun get(id: String): Account? = all().firstOrNull { it.id == id }

    fun save(account: Account) {
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.id == account.id }
        if (i >= 0) list[i] = account else list.add(account)
        write(list)
    }

    fun delete(id: String) = write(all().filter { it.id != id })

    fun newId(): String = UUID.randomUUID().toString()

    private fun write(list: List<Account>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("alias", it.alias)
                    .put("username", it.username).put("password", it.password)
            )
        }
        prefs.edit().putString(KEY, encrypt(arr.toString())).apply()
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val data = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun decrypt(packed: String): String {
        val parts = packed.split(":")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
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

    private companion object {
        const val KEY = "list"
        const val ALIAS = "qvautils_nauta_accounts_key"
    }
}
