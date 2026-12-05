package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CODE_TARIFA_ACTIVAR
import com.example.data.CODE_TARIFA_DESACTIVAR
import com.example.data.DATA_PLANS
import com.example.data.PinVault
import com.example.data.cleanCubanNumber
import com.example.data.isValidCubanMobile
import com.example.data.PlanItem
import com.example.data.SMS_PLANS
import com.example.data.UssdResult
import com.example.data.VOICE_PLANS
import com.example.data.maskedTransferCode
import com.example.data.transferCode
import com.example.qvaApp
import com.example.ui.components.AppCard
import com.example.ui.components.BigInputField
import com.example.ui.components.ConfirmationActionDialog
import com.example.ui.components.IconBadge
import com.example.ui.components.PermissionWarningCard
import com.example.ui.components.PlanCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.UssdResultDialog
import com.example.ui.theme.SuccessGreen
import com.example.util.Authenticator
import com.example.util.findFragmentActivity
import kotlinx.coroutines.launch

/** Una operación lista para ejecutar. [displayCode] es lo único que se muestra al usuario. */
private data class Operation(
    val title: String,
    val description: String,
    val code: String,
    val displayCode: String = code,
    val needsConfirm: Boolean = true,
    val clearPinOnSuccess: Boolean = false,
    /** Se marca con el marcador del sistema: el mensaje del operador lo muestra el teléfono, no la app. */
    val viaDialer: Boolean = false
)

private data class ResultInfo(val title: String, val message: String, val displayCode: String, val code: String)

@Composable
fun OperacionesScreen(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.qvaApp
    val settings = app.settings
    val repository = app.ussdRepository
    val showCodes by settings.showUssdCodes.flow.collectAsStateWithLifecycle()
    val requireAuth by settings.requireAuthForTransfer.flow.collectAsStateWithLifecycle()
    val activeSim by app.simManager.activeSim.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var pending by remember { mutableStateOf<Operation?>(null) }
    var result by remember { mutableStateOf<ResultInfo?>(null) }
    var activeCode by remember { mutableStateOf<String?>(null) }

    var targetPhone by rememberSaveable { mutableStateOf("") }
    var transferPin by remember { mutableStateOf("") } // el PIN no se guarda al rotar la pantalla

    var hasSavedPin by remember(activeSim.slotIndex) { mutableStateOf(PinVault.hasPin(context, activeSim.slotIndex)) }
    var savePin by remember(activeSim.slotIndex) { mutableStateOf(false) }      // guardar una clave nueva (aún no hay ninguna)
    var replacePin by remember(activeSim.slotIndex) { mutableStateOf(false) }   // sustituir la guardada por la que se escribe

    val phoneOk = targetPhone.length == 8
    val pinOk = transferPin.length == 4
    // Con la seguridad activa se puede dejar el campo vacío y usar la clave guardada.
    val usingSavedPin = requireAuth && hasSavedPin && transferPin.isEmpty()

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        // El selector del sistema da acceso solo al contacto elegido: no hace falta permiso de contactos.
        val raw = try {
            context.contentResolver
                .query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) {
            null
        }.orEmpty()
        val number = cleanCubanNumber(raw) // quita +53, 0053, espacios y guiones
        when {
            number.length != 8 -> Toast.makeText(
                context,
                "El número del contacto (${raw.ifBlank { "vacío" }}) no tiene 8 dígitos sin el prefijo +53.",
                Toast.LENGTH_LONG
            ).show()
            else -> {
                targetPhone = number
                if (!isValidCubanMobile(number)) {
                    Toast.makeText(context, "Ojo: los móviles de Cubacel empiezan por 5.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun execute(op: Operation) {
        if (!hasPermission) {
            onRequestPermission()
            return
        }
        if (op.viaDialer) {
            // Transferencias: las marca el sistema y la respuesta del operador se ve tal cual,
            // sin que la app la intercepte (evita el error al interpretarla).
            repository.openDialerFallback(
                op.code,
                slotIndex = activeSim.slotIndex,
                subscriptionId = activeSim.subscriptionId,
                directCall = true
            )
            if (op.clearPinOnSuccess) transferPin = ""
            return
        }
        scope.launch {
            activeCode = op.code
            val shownCode = if (showCodes) op.displayCode else ""
            val response = repository.executeUssd(op.code, activeSim.subscriptionId)
            result = when (response) {
                is UssdResult.Success -> ResultInfo(op.title, response.rawResponse, shownCode, op.code)
                is UssdResult.Error -> ResultInfo("Aviso / error", response.message, shownCode, op.code)
            }
            activeCode = null
        }
    }

    fun request(op: Operation) {
        if (op.needsConfirm) pending = op else execute(op)
    }

    fun startTransfer() {
        val proceed = {
            val pin = if (usingSavedPin) PinVault.load(context, activeSim.slotIndex) else transferPin
            if (pin == null || pin.length != 4) {
                hasSavedPin = false
                Toast.makeText(context, "No se pudo leer la clave guardada. Escríbela de nuevo.", Toast.LENGTH_LONG).show()
            } else {
                // Escribir otra clave NO borra la guardada: se usa una sola vez, salvo que se pida reemplazarla.
                val wantsSave = if (hasSavedPin) replacePin else savePin
                if (requireAuth && !usingSavedPin && wantsSave && PinVault.save(context, pin, activeSim.slotIndex)) {
                    hasSavedPin = true
                    savePin = false
                    replacePin = false
                }
                request(
                    Operation(
                        title = "Confirmar transferencia",
                        description = "¿Deseas transferir saldo al número $targetPhone?",
                        code = transferCode(targetPhone, pin),
                        displayCode = maskedTransferCode(targetPhone),
                        needsConfirm = settings.confirmTransfers.value,
                        clearPinOnSuccess = true,
                        viaDialer = true
                    )
                )
            }
        }
        if (!requireAuth) {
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
                title = "Autoriza la transferencia",
                subtitle = "Usa tu huella, rostro o el bloqueo del dispositivo",
                onSuccess = proceed,
                onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            )
        }
    }

    pending?.let { op ->
        ConfirmationActionDialog(
            title = op.title,
            description = op.description,
            displayCode = if (showCodes) op.displayCode else "",
            onConfirm = {
                pending = null
                execute(op)
            },
            onDismiss = { pending = null }
        )
    }

    result?.let { info ->
        UssdResultDialog(
            title = info.title,
            message = info.message,
            displayCode = info.displayCode,
            onDismiss = { result = null },
            onRetryDialer = {
                result = null
                repository.openDialerFallback(
                    info.code,
                    slotIndex = activeSim.slotIndex,
                    subscriptionId = activeSim.subscriptionId
                )
            }
        )
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasPermission) {
            item(key = "permission", contentType = "permission") { PermissionWarningCard(onRequestPermission) }
        }

        planSection(
            key = "data", title = "Planes de datos y combos", subtitle = "Compra directa de paquetes (*133#)",
            icon = Icons.Default.DataUsage, plans = DATA_PLANS, activeCode = activeCode, showCodes = showCodes
        ) { request(it.toOperation("Comprar plan de datos", "el paquete '${it.title}'")) }

        planSection(
            key = "sms", title = "Planes de SMS", subtitle = "Mensajes nacionales (*133#)",
            icon = Icons.Default.Sms, plans = SMS_PLANS, activeCode = activeCode, showCodes = showCodes
        ) { request(it.toOperation("Comprar plan de SMS", "el paquete de '${it.title}'")) }

        planSection(
            key = "voice", title = "Planes de voz", subtitle = "Minutos nacionales (*133#)",
            icon = Icons.Default.PhoneInTalk, plans = VOICE_PLANS, activeCode = activeCode, showCodes = showCodes
        ) { request(it.toOperation("Comprar plan de voz", "'${it.title}'")) }

        // ---- Transferencia de saldo ----
        item(key = "transfer_header", contentType = "header") {
            SectionHeader("Transferencia de saldo", "Envía saldo a otro número (*234#)", Icons.AutoMirrored.Filled.Send)
        }
        item(key = "transfer_form", contentType = "form") {
            val busy = activeCode != null
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            Icons.Default.SwapHoriz,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Datos de la transferencia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    BigInputField(
                        value = targetPhone,
                        onValueChange = { input -> targetPhone = input.filter { it.isDigit() }.take(8) },
                        label = "Número destino (8 dígitos)",
                        placeholder = "5XXXXXXX",
                        helperText = "${targetPhone.length}/8",
                        isError = targetPhone.isNotEmpty() && !phoneOk,
                        errorMessage = "El número debe tener exactamente 8 dígitos",
                        leadingIcon = Icons.Default.PhoneAndroid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                    )

                    OutlinedButton(
                        onClick = {
                            try {
                                contactPicker.launch(
                                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                )
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No hay una app de contactos disponible.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Elegir de mis contactos", fontWeight = FontWeight.Bold)
                    }

                    BigInputField(
                        value = transferPin,
                        onValueChange = { input -> transferPin = input.filter { it.isDigit() }.take(4) },
                        label = "Clave de transferencia (4 dígitos)",
                        placeholder = if (usingSavedPin) "Clave guardada" else "••••",
                        helperText = if (usingSavedPin) "Se usará la clave guardada" else "${transferPin.length}/4",
                        isError = transferPin.isNotEmpty() && !pinOk,
                        errorMessage = "La clave debe tener exactamente 4 dígitos",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )

                    if (requireAuth) {
                        if (hasSavedPin) {
                            SavePinRow(
                                checked = true,
                                label = (if (app.simManager.availableSims.value.size > 1) "Clave guardada para ${activeSim.label}" else "Clave guardada en este dispositivo") + " (desmarca para olvidarla)"
                            ) {
                                PinVault.clear(context, activeSim.slotIndex)
                                hasSavedPin = false
                                replacePin = false
                            }
                            if (transferPin.isNotEmpty()) {
                                SavePinRow(
                                    checked = replacePin,
                                    label = "Reemplazar la clave guardada por esta"
                                ) { replacePin = it }
                            }
                        } else {
                            SavePinRow(
                                checked = savePin,
                                label = "Guardar la clave en este dispositivo"
                            ) { savePin = it }
                        }
                    }

                    if (showCodes) {
                        Text(
                            "Se ejecutará: ${maskedTransferCode(targetPhone.ifBlank { "5XXXXXXX" })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            startTransfer()
                        },
                        enabled = phoneOk && (pinOk || usingSavedPin) && !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Transferir saldo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ---- Tarifa por consumo ----
        item(key = "tarifa_header", contentType = "header") {
            SectionHeader("Tarifa por consumo", "Cobro por MB cuando no tienes paquete", Icons.Default.NetworkCheck)
        }
        item(key = "tarifa_form", contentType = "form") {
            val busy = activeCode != null
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        "Activa o desactiva el cobro automático de saldo por los megabytes que consumas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (showCodes) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Activar: $CODE_TARIFA_ACTIVAR   •   Desactivar: $CODE_TARIFA_DESACTIVAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                request(
                                    Operation(
                                        "Activar tarifa por consumo",
                                        "¿Deseas activar la tarifa por consumo de datos?",
                                        CODE_TARIFA_ACTIVAR
                                    )
                                )
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = androidx.compose.ui.graphics.Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            if (activeCode == CODE_TARIFA_ACTIVAR) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = androidx.compose.ui.graphics.Color.White)
                            } else {
                                Text("Activar", maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                request(
                                    Operation(
                                        "Desactivar tarifa por consumo",
                                        "¿Deseas desactivar la tarifa por consumo para proteger tu saldo?",
                                        CODE_TARIFA_DESACTIVAR
                                    )
                                )
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            if (activeCode == CODE_TARIFA_DESACTIVAR) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Desactivar", maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item(key = "end_spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

private fun PlanItem.toOperation(title: String, what: String) = Operation(
    title = title,
    description = "¿Deseas comprar $what por $price?",
    code = ussdCode
)

private fun LazyListScope.planSection(
    key: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    plans: List<PlanItem>,
    activeCode: String?,
    showCodes: Boolean,
    onBuy: (PlanItem) -> Unit
) {
    item(key = "header_$key", contentType = "header") { SectionHeader(title, subtitle, icon) }
    items(plans, key = { it.ussdCode }, contentType = { "plan" }) { plan ->
        PlanCard(
            title = plan.title,
            price = plan.price,
            description = plan.description,
            icon = icon,
            isLoading = activeCode == plan.ussdCode,
            enabled = activeCode == null,
            onBuy = { onBuy(plan) },
            code = if (showCodes) plan.ussdCode else ""
        )
    }
}

@Composable
private fun SavePinRow(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
