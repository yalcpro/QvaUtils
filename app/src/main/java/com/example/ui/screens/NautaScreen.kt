package com.example.ui.screens

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.nauta.Account
import com.example.qvaApp
import com.example.util.Authenticator
import com.example.util.findFragmentActivity
import com.example.nauta.NautaAccountStore
import com.example.nauta.NautaPrefs
import com.example.nauta.NautaService
import com.example.nauta.Session
import com.example.nauta.formatElapsed
import com.example.nauta.formatSeconds
import com.example.nauta.NautaAccountWidgetProvider
import com.example.ui.components.AppCard
import com.example.ui.components.IconBadge
import com.example.ui.theme.LocalAccents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val SECTION_NAUTA = "nauta"

/** Subsección Nauta: cuentas Wi-Fi, conexión, tiempo transcurrido y restante. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NautaScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val accents = LocalAccents.current
    val store = remember { NautaAccountStore(context) }

    // El Keystore puede tardar en teléfonos lentos: las cuentas se leen fuera del hilo principal.
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var session by remember { mutableStateOf<Session?>(NautaPrefs.loadSession(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var editing by remember { mutableStateOf<Account?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var optionsFor by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    var needsOverlay by remember { mutableStateOf(NautaPrefs.needsOverlayPermission(context)) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun reload() {
        scope.launch {
            accounts = withContext(Dispatchers.IO) { store.all() }
            loaded = true
        }
        session = NautaPrefs.loadSession(context)
        needsOverlay = NautaPrefs.needsOverlayPermission(context)
        NautaAccountWidgetProvider.refresh(context)
    }

    LaunchedEffect(Unit) { reload() }

    // Reanima el servicio si hay sesión guardada pero el proceso murió.
    LaunchedEffect(Unit) {
        if (NautaPrefs.loadSession(context) != null && !NautaService.running) {
            try { NautaService.start(context, NautaService.ACTION_RESUME) } catch (_: Exception) {}
        }
    }

    // Cambios de estado que anuncia el servicio (conectado, cerrado, tiempo actualizado).
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                session = NautaPrefs.loadSession(context)
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(NautaService.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
    }

    // Reloj de la pantalla: solo corre mientras hay sesión.
    LaunchedEffect(session != null) {
        while (session != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    /** Editar una cuenta puede exigir huella, rostro o bloqueo del dispositivo (Ajustes → Seguridad). */
    fun requestEdit(account: Account) {
        val proceed = { editing = account; showForm = true }
        if (!context.qvaApp.settings.requireAuthForNautaEdit.value) {
            proceed()
            return
        }
        val activity = context.findFragmentActivity()
        if (activity == null || !Authenticator.isAvailable(context)) {
            Toast.makeText(
                context,
                "Configura un bloqueo de pantalla o huella en el teléfono, o desactiva la seguridad en Ajustes.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Authenticator.authenticate(
                activity,
                title = "Autoriza la edición",
                subtitle = "Usa tu huella, rostro o el bloqueo del dispositivo",
                onSuccess = proceed,
                onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            )
        }
    }

    fun connect(account: Account) {
        if (NautaPrefs.loadSession(context) != null) {
            Toast.makeText(context, "Ya hay una sesión activa. Ciérrala primero.", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        try {
            NautaService.start(context, NautaService.ACTION_LOGIN, account.id)
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo iniciar la conexión.", Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "back", contentType = "back") {
            TextButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Herramientas")
            }
        }

        item(key = "status", contentType = "status") {
            AppCard(
                modifier = if (session == null) Modifier.combinedClickable(onClick = {
                    // Sin sesión: un toque lleva a los ajustes de Wi-Fi para elegir una red NAUTA.
                    try {
                        context.startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                        Toast.makeText(context, "No se pudo abrir los ajustes de Wi-Fi.", Toast.LENGTH_SHORT).show()
                    }
                }) else Modifier
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Default.Wifi, accents.blueBg, accents.blueFg)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                session?.let { "Conectado: ${it.username}" } ?: "Desconectado",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val s = session
                            if (s != null) {
                                Text(
                                    "Transcurrido: ${formatElapsed(now - s.startMillis)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                s.remainingNow(now)?.let {
                                    Text(
                                        "Restante: ${formatSeconds(it)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    "Toca aquí para abrir los ajustes de Wi-Fi, o una cuenta para conectarte",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (session != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    try { NautaService.start(context, NautaService.ACTION_LOGOUT) } catch (_: Exception) {}
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Cerrar sesión", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    try { NautaService.start(context, NautaService.ACTION_REFRESH) } catch (_: Exception) {}
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Actualizar restante", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (needsOverlay) {
            item(key = "overlay", contentType = "hint") {
                AppCard(modifier = Modifier.combinedClickable(onClick = { NautaPrefs.requestOverlayPermission(context) })) {
                    Text(
                        "Falta el permiso para mostrar el botón flotante. Toca aquí para concederlo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        item(key = "title", contentType = "title") {
            Text(
                "CUENTAS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        if (loaded && accounts.isEmpty()) {
            item(key = "empty", contentType = "hint") {
                Text(
                    "Aún no hay cuentas. Añade una para conectarte a la red Wi-Fi NAUTA.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        items(accounts, key = { it.id }, contentType = { "account" }) { account ->
            AppCard(
                modifier = Modifier.combinedClickable(
                    onClick = { connect(account) },
                    onLongClick = { optionsFor = account }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(Icons.Default.Wifi, accents.greenBg, accents.greenFg, boxSize = 40)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            account.alias,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            account.username,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item(key = "add", contentType = "add") {
            OutlinedButton(
                onClick = { editing = null; showForm = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Añadir cuenta", fontWeight = FontWeight.Bold)
            }
        }

        item(key = "tip", contentType = "hint") {
            Text(
                "Mantén pulsada una cuenta para editarla o eliminarla. Las opciones del botón flotante, el medidor y los widgets están en Ajustes → Nauta.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    optionsFor?.let { account ->
        AlertDialog(
            onDismissRequest = { optionsFor = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(account.alias) },
            text = { Text(account.username) },
            confirmButton = {
                TextButton(onClick = { optionsFor = null; requestEdit(account) }) { Text("Editar") }
            },
            dismissButton = {
                TextButton(onClick = { optionsFor = null; deleting = account }) { Text("Eliminar") }
            }
        )
    }

    deleting?.let { account ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            shape = RoundedCornerShape(24.dp),
            text = { Text("¿Eliminar la cuenta «${account.alias}»?") },
            confirmButton = {
                TextButton(onClick = { store.delete(account.id); deleting = null; reload() }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } }
        )
    }

    if (showForm) {
        AccountFormDialog(
            existing = editing,
            onDismiss = { showForm = false },
            onSave = { alias, user, pass ->
                store.save(Account(editing?.id ?: store.newId(), alias.trim(), user.trim(), pass.trim()))
                showForm = false
                reload()
            }
        )
    }
}

@Composable
private fun AccountFormDialog(
    existing: Account?,
    onDismiss: () -> Unit,
    onSave: (alias: String, user: String, pass: String) -> Unit
) {
    val context = LocalContext.current
    var alias by remember { mutableStateOf(existing?.alias.orEmpty()) }
    var user by remember { mutableStateOf(existing?.username.orEmpty()) }
    var pass by remember { mutableStateOf(existing?.password.orEmpty()) }
    var showPass by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (existing == null) "Añadir cuenta" else "Editar cuenta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    alias, { alias = it }, label = { Text("Nombre (opcional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                // Sin autocorrección ni mayúsculas automáticas; los espacios al inicio no se admiten.
                OutlinedTextField(
                    user, { user = it.trimStart() }, label = { Text("usuario@nauta.com.cu") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    pass, { pass = it.trimStart() }, label = { Text("Contraseña") }, singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPass) "Ocultar contraseña" else "Mostrar contraseña"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val u = user.trim()
                val pw = pass.trim()
                if (u.isEmpty() || pw.isEmpty()) {
                    Toast.makeText(context, "Escribe usuario y contraseña", Toast.LENGTH_SHORT).show()
                } else {
                    onSave(alias.trim().ifEmpty { u.substringBefore('@') }, u, pw)
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
