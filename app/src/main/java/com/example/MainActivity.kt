package com.example

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppSettings
import com.example.ui.components.EditSimNumberDialog
import com.example.ui.components.SimSelectorTopBarButton
import com.example.ui.components.SimSwitcherDialog
import com.example.ui.screens.ConsultasRoute
import com.example.ui.screens.HerramientasScreen
import com.example.ui.screens.SECTION_CALLS
import com.example.ui.screens.SECTION_NAUTA
import com.example.ui.screens.OperacionesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.QvaUtilsTheme
import com.example.util.findFragmentActivity
import com.example.ui.viewmodel.ConsultasViewModel
import com.example.widget.WidgetRefresher

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Orientación antes de dibujar, para que no haya un giro visible al abrir.
        requestedOrientation = orientationFor(qvaApp.settings.lockPortrait.value)
        WidgetRefresher.refreshAll(this)
        com.example.service.SpeedMeterService.sync(this)
        setContent {
            QvaUtilsTheme {
                AppScale { QvaUtilsApp() }
            }
        }
    }
}

private fun orientationFor(lockPortrait: Boolean) =
    if (lockPortrait) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

/**
 * Escala de la app: tamaño de letra y de elementos elegidos en Ajustes → Accesibilidad.
 * Por defecto ignora el tamaño de letra del sistema; si se desactiva esa opción se respeta hasta 1.4x,
 * porque por encima los diseños dejan de caber.
 */
@Composable
private fun AppScale(content: @Composable () -> Unit) {
    val settings = LocalContext.current.qvaApp.settings
    val ignoreSystem by settings.ignoreSystemFontScale.flow.collectAsStateWithLifecycle()
    val textScale by settings.textScale.flow.collectAsStateWithLifecycle()
    val uiScale by settings.uiScale.flow.collectAsStateWithLifecycle()
    val base = LocalDensity.current
    val density = remember(base.density, base.fontScale, ignoreSystem, textScale, uiScale) {
        val system = if (ignoreSystem) 1f else base.fontScale.coerceAtMost(MAX_FONT_SCALE)
        Density(
            density = base.density * uiScale.coerceIn(AppSettings.UI_SCALE_MIN, AppSettings.UI_SCALE_MAX),
            fontScale = system * textScale.coerceIn(AppSettings.TEXT_SCALE_MIN, AppSettings.TEXT_SCALE_MAX)
        )
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

private const val MAX_FONT_SCALE = 1.4f
private const val TAB_CONSULTAS = 0
private const val TAB_OPERACIONES = 1
private const val TAB_HERRAMIENTAS = 2

private fun requiredPermissions(): Array<String> = buildList {
    add(Manifest.permission.CALL_PHONE)
    add(Manifest.permission.READ_PHONE_STATE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(Manifest.permission.READ_PHONE_NUMBERS)
}.toTypedArray()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QvaUtilsApp() {
    val context = LocalContext.current
    val app = context.qvaApp
    val simManager = app.simManager
    val consultasViewModel: ConsultasViewModel = viewModel(factory = ConsultasViewModel.Factory)

    val activeSim by simManager.activeSim.collectAsStateWithLifecycle()
    val availableSims by simManager.availableSims.collectAsStateWithLifecycle()

    fun callPermissionGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    var hasCallPermission by remember { mutableStateOf(callPermissionGranted()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasCallPermission = callPermissionGranted()
        simManager.refresh()
    }
    val requestPermissions = { permissionLauncher.launch(requiredPermissions()) }

    // Al volver a la app: re-lee permisos (pudo darlos desde Ajustes del sistema) y las SIM.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCallPermission = callPermissionGranted()
                simManager.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!callPermissionGranted()) requestPermissions()
    }

    val lockPortrait by app.settings.lockPortrait.flow.collectAsStateWithLifecycle()
    LaunchedEffect(lockPortrait) {
        context.findFragmentActivity()?.requestedOrientation = orientationFor(lockPortrait)
    }

    // Si hay una sesión Nauta activa al abrir la app, se abre directamente en Herramientas → Nauta.
    val nautaActive = remember { com.example.nauta.NautaPrefs.loadSession(context) != null }
    var selectedTab by rememberSaveable { mutableIntStateOf(if (nautaActive) TAB_HERRAMIENTAS else TAB_CONSULTAS) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var showSimSwitcher by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<Int?>(null) }

    // Las listas viven aquí para conservar el desplazamiento al cambiar de pestaña.
    val consultasListState = rememberLazyListState()
    val operacionesListState = rememberLazyListState()
    val herramientasMenuState = rememberLazyListState()
    val herramientasCallsState = rememberLazyListState()
    var herramientasSection by rememberSaveable { mutableStateOf<String?>(if (nautaActive) SECTION_NAUTA else null) }

    if (showSimSwitcher && availableSims.size > 1) {
        SimSwitcherDialog(
            availableSims = availableSims,
            activeSim = activeSim,
            onSelectSim = { simManager.selectSimSlot(it) },
            onEditNumber = { slot, _ ->
                showSimSwitcher = false
                editingSlot = slot
            },
            onDismiss = { showSimSwitcher = false }
        )
    }

    editingSlot?.let { slot ->
        EditSimNumberDialog(
            slotIndex = slot,
            initialNumber = availableSims.firstOrNull { it.slotIndex == slot }?.phoneNumber.orEmpty(),
            onSave = { simManager.setCustomPhoneNumber(slot, it) },
            onDismiss = { editingSlot = null }
        )
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            SettingsScreen(onBack = { showSettings = false }, modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH))
        }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Ajustes de la aplicación",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.PhoneInTalk,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    "QvaUtils",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = when (selectedTab) {
                                    TAB_CONSULTAS -> "Consultas"
                                    TAB_OPERACIONES -> "Operaciones"
                                    else -> when (herramientasSection) {
                                        SECTION_CALLS -> "Herramientas · Llamadas"
                                        SECTION_NAUTA -> "Herramientas · Nauta"
                                        else -> "Herramientas"
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (availableSims.size > 1) {
                            SimSelectorTopBarButton(activeSim = activeSim, onClick = { showSimSwitcher = true })
                        } else {
                            Spacer(Modifier.size(48.dp)) // equilibra el icono de ajustes
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = selectedTab == TAB_CONSULTAS,
                        onClick = { selectedTab = TAB_CONSULTAS },
                        icon = {
                            Icon(
                                if (selectedTab == TAB_CONSULTAS) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null
                            )
                        },
                        label = { Text("Consultas", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == TAB_OPERACIONES,
                        onClick = { selectedTab = TAB_OPERACIONES },
                        icon = {
                            Icon(
                                if (selectedTab == TAB_OPERACIONES) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag,
                                contentDescription = null
                            )
                        },
                        label = { Text("Operaciones", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == TAB_HERRAMIENTAS,
                        onClick = { selectedTab = TAB_HERRAMIENTAS },
                        icon = {
                            Icon(
                                if (selectedTab == TAB_HERRAMIENTAS) Icons.Filled.Build else Icons.Outlined.Build,
                                contentDescription = null
                            )
                        },
                        label = { Text("Herramientas", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) }
                    )
                }
            }
        }
    ) { innerPadding ->
        // consumeWindowInsets + imePadding: el teclado empuja el contenido sin duplicar márgenes.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            // En tabletas / horizontal el contenido no se estira a todo el ancho.
            val contentModifier = Modifier
                .widthIn(max = CONTENT_MAX_WIDTH)
                .fillMaxSize()
            when (selectedTab) {
                TAB_CONSULTAS -> ConsultasRoute(
                    viewModel = consultasViewModel,
                    hasPermission = hasCallPermission,
                    onRequestPermission = requestPermissions,
                    listState = consultasListState,
                    modifier = contentModifier
                )
                TAB_OPERACIONES -> OperacionesScreen(
                    hasPermission = hasCallPermission,
                    onRequestPermission = requestPermissions,
                    listState = operacionesListState,
                    modifier = contentModifier
                )
                else -> HerramientasScreen(
                    hasPermission = hasCallPermission,
                    onRequestPermission = requestPermissions,
                    section = herramientasSection,
                    onSectionChange = { herramientasSection = it },
                    menuListState = herramientasMenuState,
                    callsListState = herramientasCallsState,
                    modifier = contentModifier
                )
            }
        }
    }
}

private val CONTENT_MAX_WIDTH = 640.dp
