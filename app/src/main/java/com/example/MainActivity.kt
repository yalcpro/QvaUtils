package com.example

import android.Manifest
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
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AccountBalanceWallet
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
import com.example.ui.components.EditSimNumberDialog
import com.example.ui.components.SimSelectorTopBarButton
import com.example.ui.components.SimSwitcherDialog
import com.example.ui.screens.ConsultasRoute
import com.example.ui.screens.OperacionesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.QvaUtilsTheme
import com.example.ui.viewmodel.ConsultasViewModel
import com.example.widget.WidgetRefresher

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WidgetRefresher.refreshAll(this)
        setContent {
            QvaUtilsTheme {
                LimitedFontScale { QvaUtilsApp() }
            }
        }
    }
}

/**
 * Respeta el tamaño de letra del sistema hasta 1.4x. Por encima, los diseños dejan de caber
 * y todo se deforma, así que se limita ahí.
 */
@Composable
private fun LimitedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)),
        content = content
    )
}

private const val MAX_FONT_SCALE = 1.4f
private const val TAB_CONSULTAS = 0
private const val TAB_OPERACIONES = 1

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

    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_CONSULTAS) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var showSimSwitcher by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<Int?>(null) }

    // Las listas viven aquí para conservar el desplazamiento al cambiar de pestaña.
    val consultasListState = rememberLazyListState()
    val operacionesListState = rememberLazyListState()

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
                                text = if (selectedTab == TAB_CONSULTAS) "Consultas" else "Operaciones",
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
                        label = { Text("Consultas", maxLines = 1, fontWeight = FontWeight.Medium) }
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
                        label = { Text("Operaciones", maxLines = 1, fontWeight = FontWeight.Medium) }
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
                else -> OperacionesScreen(
                    hasPermission = hasCallPermission,
                    onRequestPermission = requestPermissions,
                    listState = operacionesListState,
                    modifier = contentModifier
                )
            }
        }
    }
}

private val CONTENT_MAX_WIDTH = 640.dp
