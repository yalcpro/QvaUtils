package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Abre el selector de contactos del sistema y entrega el número elegido tal como está guardado.
 * El selector da acceso solo al contacto elegido, por lo que no se necesita permiso de contactos.
 */
@Composable
fun rememberContactPicker(onPicked: (rawNumber: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        val raw = try {
            context.contentResolver
                .query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) {
            null
        }.orEmpty()
        callback(raw)
    }
    return remember(launcher) {
        {
            try {
                launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "No hay una app de contactos disponible.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
