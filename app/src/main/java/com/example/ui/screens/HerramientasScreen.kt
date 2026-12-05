package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.cleanCubanNumber
import com.example.data.isValidCubanMobile
import com.example.qvaApp
import com.example.ui.components.AppCard
import com.example.ui.components.BigInputField
import com.example.ui.components.IconBadge
import com.example.ui.components.PermissionWarningCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.rememberContactPicker
import com.example.ui.theme.LocalAccents

/** Identificadores de subsección (se guardan al girar la pantalla). */
const val SECTION_CALLS = "llamadas"

private data class ToolSection(val id: String, val title: String, val description: String, val icon: ImageVector)

/** Para añadir otra herramienta (QvaNauta, cortafuegos, tasas...): una entrada aquí y su pantalla en el `when`. */
private val TOOL_SECTIONS = listOf(
    ToolSection(
        SECTION_CALLS, "Llamadas",
        "Llamar, llamadas con *99, privadas y de emergencia",
        Icons.Default.Call
    ),
    ToolSection(
        SECTION_NAUTA, "Nauta",
        "Conectarte a Wi-Fi NAUTA con tus cuentas, con tiempo y botón flotante",
        Icons.Default.Wifi
    )
)

/** Menú de Herramientas: lista de subsecciones. `section` = null muestra el menú. */
@Composable
fun HerramientasScreen(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    section: String?,
    onSectionChange: (String?) -> Unit,
    menuListState: LazyListState,
    callsListState: LazyListState,
    modifier: Modifier = Modifier
) {
    when (section) {
        SECTION_CALLS -> LlamadasScreen(
            hasPermission = hasPermission,
            onRequestPermission = onRequestPermission,
            listState = callsListState,
            onBack = { onSectionChange(null) },
            modifier = modifier
        )
        SECTION_NAUTA -> NautaScreen(onBack = { onSectionChange(null) }, modifier = modifier)
        else -> LazyColumn(
            modifier = modifier,
            state = menuListState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(TOOL_SECTIONS, key = { it.id }, contentType = { "section" }) { tool ->
                AppCard(modifier = Modifier.clickable { onSectionChange(tool.id) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(tool.icon, LocalAccents.current.blueBg, LocalAccents.current.blueFg)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tool.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                tool.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private const val PREFIX_COLLECT = "*99"
private const val PREFIX_PRIVATE = "#31#"

private data class Emergency(val number: String, val name: String, val icon: ImageVector)

private val EMERGENCIES = listOf(
    Emergency("104", "Ambulancia", Icons.Default.LocalHospital),
    Emergency("105", "Bomberos", Icons.Default.LocalFireDepartment),
    Emergency("106", "Policía (PNR)", Icons.Default.Shield)
)

/** Subsección Llamadas: normales, con *99, privadas y de emergencia. */
@Composable
private fun LlamadasScreen(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    listState: LazyListState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val app = context.qvaApp
    val accents = LocalAccents.current
    val focusManager = LocalFocusManager.current
    val activeSim by app.simManager.activeSim.collectAsStateWithLifecycle()
    val sims by app.simManager.availableSims.collectAsStateWithLifecycle()
    val simText = if (sims.size > 1) "Se llamará con ${activeSim.label}" else ""

    var callNumber by rememberSaveable { mutableStateOf("") }
    var collectNumber by rememberSaveable { mutableStateOf("") }
    var privateNumber by rememberSaveable { mutableStateOf("") }

    /** Llama con la SIM activa; sin permiso de llamadas lo pide. */
    fun call(number: String) {
        if (!hasPermission) {
            onRequestPermission()
            return
        }
        app.ussdRepository.openDialerFallback(
            number,
            slotIndex = activeSim.slotIndex,
            subscriptionId = activeSim.subscriptionId,
            directCall = true
        )
    }

    /** Abre el marcador con el número escrito, sin llamar (no necesita permisos). */
    fun openInDialer(number: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo abrir el marcador.", Toast.LENGTH_SHORT).show()
        }
    }

    val pickForCall = rememberContactPicker { raw ->
        // Conserva el + inicial de números internacionales; quita espacios, guiones y paréntesis.
        val cleaned = raw.filter { it.isDigit() || it == '+' }
        val national = cleanCubanNumber(raw)
        callNumber = if (national.length == 8) national else cleaned.take(20)
    }
    val pickForCollect = rememberContactPicker { raw ->
        val number = cleanCubanNumber(raw)
        if (number.length == 8) collectNumber = number
        else Toast.makeText(context, "El número del contacto no tiene 8 dígitos sin el prefijo +53.", Toast.LENGTH_LONG).show()
    }
    val pickForPrivate = rememberContactPicker { raw ->
        val national = cleanCubanNumber(raw)
        privateNumber = if (national.length == 8) national else raw.filter { it.isDigit() || it == '+' }.take(20)
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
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

        if (!hasPermission) {
            item(key = "permission", contentType = "permission") { PermissionWarningCard(onRequestPermission) }
        }

        item(key = "header_calls", contentType = "header") {
            SectionHeader("Llamadas", "Llama con la SIM activa de la app", Icons.Default.Call)
        }

        // ---- Llamada normal ----
        item(key = "call", contentType = "tool") {
            ToolCard(
                icon = Icons.Default.PhoneInTalk,
                iconBg = accents.blueBg,
                iconTint = accents.blueFg,
                title = "Llamar",
                description = "Escribe un número o elígelo de tus contactos."
            ) {
                BigInputField(
                    value = callNumber,
                    onValueChange = { input -> callNumber = input.filter { it.isDigit() || it in "+*#" }.take(20) },
                    label = "Número",
                    placeholder = "5XXXXXXX",
                    leadingIcon = Icons.Default.Call,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
                ContactButton(onClick = pickForCall)
                CallButton(
                    text = "Llamar",
                    enabled = callNumber.length >= 3,
                    hint = simText
                ) {
                    focusManager.clearFocus()
                    call(callNumber)
                }
            }
        }

        // ---- Llamada con *99 ----
        item(key = "collect", contentType = "tool") {
            val valid = collectNumber.length == 8 && isValidCubanMobile(collectNumber)
            ToolCard(
                icon = Icons.Default.PhonelinkLock,
                iconBg = accents.purpleBg,
                iconTint = accents.purpleFg,
                title = "Llamada con *99",
                description = "Cobro revertido: llama a otro móvil nacional aunque no tengas minutos. " +
                    "No sirve para fijos ni internacionales."
            ) {
                BigInputField(
                    value = collectNumber,
                    onValueChange = { input -> collectNumber = input.filter { it.isDigit() }.take(8) },
                    label = "Móvil destino (8 dígitos)",
                    placeholder = "5XXXXXXX",
                    helperText = if (collectNumber.isEmpty()) "Se marcará $PREFIX_COLLECT antes del número"
                    else "Se marcará: $PREFIX_COLLECT$collectNumber",
                    isError = collectNumber.isNotEmpty() && !valid && collectNumber.length == 8,
                    errorMessage = "Los móviles de Cubacel empiezan por 5",
                    leadingIcon = Icons.Default.PhoneInTalk,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
                ContactButton(onClick = pickForCollect)
                CallButton(text = "Llamar con *99", enabled = valid, hint = simText) {
                    focusManager.clearFocus()
                    call(PREFIX_COLLECT + collectNumber)
                }
                TextButton(
                    onClick = { openInDialer(PREFIX_COLLECT + collectNumber) },
                    enabled = valid,
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Abrir en el marcador") }
            }
        }

        // ---- Llamada privada ----
        item(key = "private", contentType = "tool") {
            ToolCard(
                icon = Icons.Default.Security,
                iconBg = accents.greenBg,
                iconTint = accents.greenFg,
                title = "Llamada privada",
                description = "Oculta tu número en esta llamada con el código $PREFIX_PRIVATE. " +
                    "Si tu línea no lo admite, usa Ajustes de llamadas del teléfono → Ocultar número."
            ) {
                BigInputField(
                    value = privateNumber,
                    onValueChange = { input -> privateNumber = input.filter { it.isDigit() || it == '+' }.take(20) },
                    label = "Número destino",
                    placeholder = "5XXXXXXX",
                    helperText = if (privateNumber.isEmpty()) "Se marcará $PREFIX_PRIVATE antes del número"
                    else "Se marcará: $PREFIX_PRIVATE$privateNumber",
                    leadingIcon = Icons.Default.Call,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
                ContactButton(onClick = pickForPrivate)
                CallButton(text = "Llamar con número oculto", enabled = privateNumber.length >= 3, hint = simText) {
                    focusManager.clearFocus()
                    call(PREFIX_PRIVATE + privateNumber)
                }
                TextButton(
                    onClick = { openInDialer(PREFIX_PRIVATE + privateNumber) },
                    enabled = privateNumber.length >= 3,
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Abrir en el marcador") }
            }
        }

        // ---- Emergencias ----
        item(key = "header_emergency", contentType = "header") {
            SectionHeader("Emergencias en Cuba", "Abre el marcador con el número listo", Icons.Default.Shield)
        }
        item(key = "emergency", contentType = "tool") {
            ToolCard(
                icon = Icons.Default.Shield,
                iconBg = MaterialTheme.colorScheme.errorContainer,
                iconTint = MaterialTheme.colorScheme.onErrorContainer,
                title = "Llamadas de emergencia",
                description = "Toca el número para abrir el marcador con él listo y pulsa llamar."
            ) {
                EMERGENCIES.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(e.icon, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            e.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { openInDialer(e.number) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) { Text(e.number, fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }

        item(key = "end_spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    iconBg: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    description: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                IconBadge(icon, iconBg, iconTint)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun ContactButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    ) {
        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Elegir de mis contactos", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CallButton(text: String, enabled: Boolean, hint: String, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
        ) {
            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, fontWeight = FontWeight.Bold)
        }
        if (hint.isNotBlank()) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
