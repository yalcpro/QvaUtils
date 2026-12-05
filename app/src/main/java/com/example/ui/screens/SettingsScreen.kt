package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Call
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import com.example.BuildConfig
import com.example.data.AppSettings
import com.example.data.BoolSetting
import com.example.data.PinVault
import com.example.qvaApp
import com.example.ui.components.AppCard
import com.example.ui.components.IconBadge
import com.example.ui.theme.LocalAccents
import com.example.util.Authenticator
import com.example.util.ShortcutKind
import com.example.util.SystemShortcuts
import com.example.util.WidgetPinner
import com.example.nauta.NautaAccountWidgetProvider
import com.example.nauta.NautaRemainingWidgetProvider
import com.example.widget.AirplaneWidgetProvider
import com.example.widget.DataWidgetProvider
import com.example.widget.OperationWidgetProvider
import com.example.widget.OperationWidgetStore
import com.example.widget.OperationPicker
import com.example.widget.QvaUtilsWidgetProvider

private const val UPDATES_URL = "https://qvautils.pages.dev"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.qvaApp
    val settings = app.settings
    val accents = LocalAccents.current

    val isDualSim = app.simManager.availableSims.collectAsStateWithLifecycle().value.size >= 2
    val compactView by settings.dualSimCompactView.flow.collectAsStateWithLifecycle()
    val widgetSync by settings.autoWidgetSync.flow.collectAsStateWithLifecycle()
    val vibrate by settings.vibrateOnUssd.flow.collectAsStateWithLifecycle()
    val confirmTransfers by settings.confirmTransfers.flow.collectAsStateWithLifecycle()
    val showCodes by settings.showUssdCodes.flow.collectAsStateWithLifecycle()
    val lockPortrait by settings.lockPortrait.flow.collectAsStateWithLifecycle()
    val ignoreSystemFont by settings.ignoreSystemFontScale.flow.collectAsStateWithLifecycle()
    val textScale by settings.textScale.flow.collectAsStateWithLifecycle()
    val uiScale by settings.uiScale.flow.collectAsStateWithLifecycle()
    val requireAuth by settings.requireAuthForTransfer.flow.collectAsStateWithLifecycle()
    val speedMeter by settings.speedMeter.flow.collectAsStateWithLifecycle()
    val requireAuthNauta by settings.requireAuthForNautaEdit.flow.collectAsStateWithLifecycle()
    val themeMode by settings.themeMode.flow.collectAsStateWithLifecycle()
    val fontStyle by settings.fontStyle.flow.collectAsStateWithLifecycle()
    var waitingOverlay by remember { mutableStateOf(false) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* la notificación es informativa; el medidor funciona aunque se niegue */ }

    // Al volver de la pantalla de permiso "Mostrar sobre otras apps", se activa si ya se concedió.
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && Settings.canDrawOverlays(context)) {
                com.example.service.SpeedMeterService.sync(context)
            }
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && waitingOverlay) {
                waitingOverlay = false
                if (Settings.canDrawOverlays(context)) {
                    settings.speedMeter.value = true
                    com.example.service.SpeedMeterService.sync(context)
                } else {
                    Toast.makeText(context, "Sin el permiso no se puede mostrar el medidor.", Toast.LENGTH_LONG).show()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showOperationPicker by remember { mutableStateOf(false) }

    fun openSafely(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo abrir.", Toast.LENGTH_SHORT).show()
        }
    }

    if (showOperationPicker) {
        Dialog(onDismissRequest = { showOperationPicker = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
            ) {
                OperationPicker(onPick = { op ->
                    showOperationPicker = false
                    OperationWidgetStore.setPending(context, op.code)
                    val pinned = WidgetPinner.pin(
                        context,
                        OperationWidgetProvider::class.java,
                        OperationWidgetProvider.pinnedCallback(context)
                    )
                    Toast.makeText(
                        context,
                        if (pinned) "Confirma en la pantalla de inicio para colocar «${op.title}»."
                        else "Tu launcher no permite fijarlo desde la app. Mantén pulsada la pantalla de inicio → Widgets → QvaUtils (Operación) y elige «${op.title}» al colocarlo.",
                        Toast.LENGTH_LONG
                    ).show()
                })
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Ajustes", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Preferencias de la aplicación",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Regresar",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isDualSim) {
                GroupTitle("Consultas")
                AppCard {
                    SwitchRow(
                        icon = Icons.Default.DashboardCustomize,
                        iconBg = accents.blueBg,
                        iconTint = accents.blueFg,
                        title = "Vista compacta doble SIM",
                        subtitle = "Muestra las dos líneas a la vez en Consultas",
                        checked = compactView,
                        onCheckedChange = { settings.dualSimCompactView.value = it }
                    )
                }
            }

            GroupTitle("Widget y comportamiento")
            AppCard {
                SwitchRow(
                    icon = Icons.Default.Widgets,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "Sincronizar widget",
                    subtitle = "Actualiza el widget al consultar el saldo en la app",
                    checked = widgetSync,
                    onCheckedChange = { settings.autoWidgetSync.value = it }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.Vibration,
                    iconBg = accents.purpleBg,
                    iconTint = accents.purpleFg,
                    title = "Vibrar al recibir respuesta",
                    subtitle = "Una vibración corta cuando llega la respuesta USSD",
                    checked = vibrate,
                    onCheckedChange = { settings.vibrateOnUssd.value = it }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.Dialpad,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "Mostrar códigos USSD",
                    subtitle = "Muestra el código que se ejecutará en cada operación",
                    checked = showCodes,
                    onCheckedChange = { settings.showUssdCodes.value = it }
                )
            }

        val nautaTimer by settings.nautaFloatingTimer.flow.collectAsStateWithLifecycle()
        val nautaRemaining by settings.nautaFloatingRemaining.flow.collectAsStateWithLifecycle()
        val nautaLogout by settings.nautaFloatingLogout.flow.collectAsStateWithLifecycle()
        val wifiSpeed by settings.wifiSpeedMeter.flow.collectAsStateWithLifecycle()
        // Al activar una opción del botón flotante se pide el permiso de superposición si falta.
        val nautaToggle = { setting: BoolSetting, on: Boolean ->
            setting.value = on
            if (on && !Settings.canDrawOverlays(context)) {
                Toast.makeText(context, "Activa «Mostrar sobre otras apps» para QvaUtils.", Toast.LENGTH_LONG).show()
                openSafely(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                )
            }
        }

            GroupTitle("Medidor de velocidad")
            AppCard {
                SwitchRow(
                    icon = Icons.Default.Speed,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "Medidor flotante de datos móviles",
                    subtitle = "Botón flotante con la velocidad mientras uses datos móviles. Arrástralo abajo al centro para quitarlo",
                    checked = speedMeter,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            settings.speedMeter.value = false
                            com.example.service.SpeedMeterService.sync(context)
                        } else {
                            if (android.os.Build.VERSION.SDK_INT >= 33) {
                                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (Settings.canDrawOverlays(context)) {
                                settings.speedMeter.value = true
                                com.example.service.SpeedMeterService.sync(context)
                            } else {
                                waitingOverlay = true
                                Toast.makeText(
                                    context,
                                    "Activa «Mostrar sobre otras apps» para QvaUtils y vuelve.",
                                    Toast.LENGTH_LONG
                                ).show()
                                openSafely(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                )
                            }
                        }
                    }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.Speed,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "Medidor flotante de Wi-Fi",
                    subtitle = "Velocidad de cualquier red Wi-Fi a la que te conectes, en KB/s o MB/s",
                    checked = wifiSpeed,
                    onCheckedChange = {
                        if (it && android.os.Build.VERSION.SDK_INT >= 33) {
                            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        nautaToggle(settings.wifiSpeedMeter, it)
                        com.example.service.SpeedMeterService.sync(context)
                    }
                )
            }

            GroupTitle("Nauta")
            AppCard {
                SwitchRow(
                    icon = Icons.Default.Timer,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "Tiempo transcurrido",
                    subtitle = "Muestra en el botón flotante cuánto llevas conectado",
                    checked = nautaTimer,
                    onCheckedChange = { nautaToggle(settings.nautaFloatingTimer, it) }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.HourglassBottom,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "Tiempo restante",
                    subtitle = "Muestra el tiempo que te queda según el portal",
                    checked = nautaRemaining,
                    onCheckedChange = { nautaToggle(settings.nautaFloatingRemaining, it) }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "Botón de salir",
                    subtitle = "Añade un botón para cerrar sesión al botón flotante (apagado por defecto)",
                    checked = nautaLogout,
                    onCheckedChange = { nautaToggle(settings.nautaFloatingLogout, it) }
                )
                Text(
                    "Para ocultar el botón flotante arrástralo hasta la parte inferior central; reaparece en la próxima sesión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            GroupTitle("Accesibilidad")
            AppCard {
                SwitchRow(
                    icon = Icons.Default.ScreenLockPortrait,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "Bloquear en vertical",
                    subtitle = "La app no gira aunque el teléfono tenga la rotación activada",
                    checked = lockPortrait,
                    onCheckedChange = { settings.lockPortrait.value = it }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.TextFields,
                    iconBg = accents.purpleBg,
                    iconTint = accents.purpleFg,
                    title = "Ignorar el tamaño de letra del sistema",
                    subtitle = "El texto de la app no cambia con el tamaño de letra del teléfono",
                    checked = ignoreSystemFont,
                    onCheckedChange = { settings.ignoreSystemFontScale.value = it }
                )
                Divider16()
                ScaleSlider(
                    title = "Tamaño de letra",
                    value = textScale,
                    range = AppSettings.TEXT_SCALE_MIN..AppSettings.TEXT_SCALE_MAX,
                    onCommit = { settings.textScale.value = it }
                )
                Divider16()
                ScaleSlider(
                    title = "Tamaño de elementos",
                    value = uiScale,
                    range = AppSettings.UI_SCALE_MIN..AppSettings.UI_SCALE_MAX,
                    onCommit = { settings.uiScale.value = it }
                )
                Divider16()
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Tipo de letra", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    com.example.ui.theme.AppFont.entries.forEach { f ->
                        val selected = fontStyle == f.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { settings.fontStyle.value = f.id }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = { settings.fontStyle.value = f.id })
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Aa  ${f.label}",
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = f.family ?: androidx.compose.ui.text.font.FontFamily.Default),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Divider16()
                TextButton(
                    onClick = {
                        settings.textScale.value = 1f
                        settings.uiScale.value = 1f
                    },
                    enabled = textScale != 1f || uiScale != 1f,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(horizontal = 8.dp)
                ) { Text("Restablecer tamaños") }
            }

            GroupTitle("Seguridad")
            AppCard {
                SwitchRow(
                    icon = Icons.Default.Fingerprint,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "Autenticación para transferir",
                    subtitle = "Pide huella, rostro o contraseña del dispositivo. Permite guardar la clave de transferencia",
                    checked = requireAuth,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (Authenticator.isAvailable(context)) {
                                settings.requireAuthForTransfer.value = true
                            } else {
                                Toast.makeText(
                                    context,
                                    "Primero configura un bloqueo de pantalla o una huella en el teléfono.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            settings.requireAuthForTransfer.value = false
                            // Sin seguridad no se conserva la clave guardada.
                            if (PinVault.hasPin(context)) {
                                PinVault.clear(context)
                                Toast.makeText(context, "Clave de transferencia guardada eliminada.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.Security,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "Confirmar antes de transferir",
                    subtitle = "Pide confirmación antes de enviar saldo",
                    checked = confirmTransfers,
                    onCheckedChange = { settings.confirmTransfers.value = it }
                )
                Divider16()
                SwitchRow(
                    icon = Icons.Default.Security,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "Autenticación para editar cuentas Nauta",
                    subtitle = "Pide huella, rostro o contraseña del dispositivo antes de editar una cuenta",
                    checked = requireAuthNauta,
                    onCheckedChange = { settings.requireAuthForNautaEdit.value = it }
                )
            }

            GroupTitle("Accesos rápidos")
            AppCard {
                NavigationRow(
                    icon = Icons.Default.SwapVert,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "Datos móviles",
                    subtitle = "Abre el panel del sistema para encender o apagar",
                    onClick = { SystemShortcuts.open(context, ShortcutKind.DATA) }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.Flight,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "Modo avión",
                    subtitle = "Abre el ajuste del sistema para activarlo o desactivarlo",
                    onClick = { SystemShortcuts.open(context, ShortcutKind.AIRPLANE) }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.SimCard,
                    iconBg = accents.purpleBg,
                    iconTint = accents.purpleFg,
                    title = "Red móvil y SIM",
                    subtitle = "SIM predeterminada y tipo de red",
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            openSafely(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        }
                    }
                )
            }
            Text(
                "Android no permite que una app encienda o apague los datos ni el modo avión por sí sola; " +
                    "se abre el ajuste del sistema, a un toque del interruptor.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            GroupTitle("Añadir widgets")
            AppCard {
                val pinWidget = { provider: Class<*>, name: String ->
                    if (!WidgetPinner.pin(context, provider)) {
                        Toast.makeText(
                            context,
                            "Tu launcher no lo permite desde la app. Mantén pulsada la pantalla de inicio → Widgets → QvaUtils ($name).",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                NavigationRow(
                    icon = Icons.Default.Widgets,
                    iconBg = accents.purpleBg,
                    iconTint = accents.purpleFg,
                    title = "1 · Consulta rápida",
                    subtitle = "Saldo, datos y voz de tu línea",
                    onClick = { pinWidget(QvaUtilsWidgetProvider::class.java, "1 · Consulta rápida") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.Flight,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "2 · Modo avión",
                    subtitle = "Acceso directo a Modo avión",
                    onClick = { pinWidget(AirplaneWidgetProvider::class.java, "2 · Modo avión") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.SwapVert,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "3 · Datos móviles",
                    subtitle = "Acceso directo a datos móviles",
                    onClick = { pinWidget(DataWidgetProvider::class.java, "3 · Datos móviles") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.Dialpad,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "4 · Operaciones USSD",
                    subtitle = "Elige la operación y añádelo a la pantalla",
                    onClick = { showOperationPicker = true }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.Wifi,
                    iconBg = accents.blueBg,
                    iconTint = accents.blueFg,
                    title = "5 · Cuenta Nauta",
                    subtitle = "Inicia sesión en tu cuenta Nauta",
                    onClick = { pinWidget(NautaAccountWidgetProvider::class.java, "5 · Cuenta Nauta") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.HourglassBottom,
                    iconBg = accents.purpleBg,
                    iconTint = accents.purpleFg,
                    title = "6 · Tiempo restante Nauta",
                    subtitle = "Tiempo restante de tu sesión Nauta",
                    onClick = { pinWidget(NautaRemainingWidgetProvider::class.java, "6 · Tiempo restante Nauta") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.Call,
                    iconBg = accents.greenBg,
                    iconTint = accents.greenFg,
                    title = "7 · Llamadas",
                    subtitle = "Acceso directo a llamada, con *99 o privada a un número",
                    onClick = { pinWidget(com.example.widget.CallWidgetProvider::class.java, "7 · Llamadas") }
                )
                Divider16()
                NavigationRow(
                    icon = Icons.Default.LocalHospital,
                    iconBg = accents.amberBg,
                    iconTint = accents.amberFg,
                    title = "7 · Llamadas de emergencia",
                    subtitle = "Ambulancia 104, Bomberos 105 y Policía 106",
                    onClick = { pinWidget(com.example.widget.EmergencyWidgetProvider::class.java, "7 · Llamadas de emergencia") }
                )
            }

            GroupTitle("Versión")
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "QvaUtils v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = { openSafely(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATES_URL))) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Buscar actualización en la web")
                    }
                }
            }

            GroupTitle("Tema")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeOption(
                    label = "Dispositivo", icon = Icons.Default.PhoneAndroid,
                    selected = themeMode == AppSettings.THEME_SYSTEM, modifier = Modifier.weight(1f)
                ) { settings.themeMode.value = AppSettings.THEME_SYSTEM; com.example.widget.WidgetRefresher.refreshAll(context) }
                ThemeOption(
                    label = "Claro", icon = Icons.Default.LightMode,
                    selected = themeMode == AppSettings.THEME_LIGHT, modifier = Modifier.weight(1f)
                ) { settings.themeMode.value = AppSettings.THEME_LIGHT; com.example.widget.WidgetRefresher.refreshAll(context) }
                ThemeOption(
                    label = "Oscuro", icon = Icons.Default.DarkMode,
                    selected = themeMode == AppSettings.THEME_DARK, modifier = Modifier.weight(1f)
                ) { settings.themeMode.value = AppSettings.THEME_DARK; com.example.widget.WidgetRefresher.refreshAll(context) }
            }
            Text(
                if (themeMode == AppSettings.THEME_SYSTEM) "Sigue el tema del teléfono" else " ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
private fun Divider16() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RowLabel(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, iconBg, iconTint, boxSize = 40)
        Spacer(Modifier.width(12.dp))
        RowLabel(title, subtitle, Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NavigationRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, iconBg, iconTint, boxSize = 40)
        Spacer(Modifier.width(12.dp))
        RowLabel(title, subtitle, Modifier.weight(1f))
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Control de escala: el valor se aplica al soltar, para que la pantalla no cambie bajo el dedo. */
@Composable
private fun ScaleSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onCommit: (Float) -> Unit) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    val step = 0.05f
    val steps = ((range.endInclusive - range.start) / step).roundToInt() - 1
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${(draft * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = draft,
            onValueChange = { draft = it },
            onValueChangeFinished = { onCommit((draft / step).roundToInt() * step) },
            valueRange = range,
            steps = steps
        )
    }
}

/** Tarjeta seleccionable del selector de tema: icono grande, etiqueta y marca de selección animada. */
@Composable
private fun ThemeOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) scheme.primaryContainer else scheme.surface, label = "themeBg")
    val border by animateColorAsState(if (selected) scheme.primary else scheme.outline, label = "themeBorder")
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            if (selected) Icons.Default.CheckCircle else icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(30.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = scheme.onSurface
        )
    }
}
