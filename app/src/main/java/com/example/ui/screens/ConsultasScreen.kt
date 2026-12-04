package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BonosParsed
import com.example.data.DatosTarifaParsed
import com.example.data.LimiteRecargaParsed
import com.example.data.SimCardInfo
import com.example.data.UssdQuery
import com.example.qvaApp
import com.example.ui.components.AppCard
import com.example.ui.components.ErrorBox
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.IconBadge
import com.example.ui.components.InfoRow
import com.example.ui.components.PermissionWarningCard
import com.example.ui.components.QueryCard
import com.example.ui.components.StatEntry
import com.example.ui.components.StatsSection
import com.example.ui.components.orDash
import com.example.ui.components.rememberUpdatedText
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.LocalAccents
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.ConsultasViewModel
import com.example.ui.viewmodel.SimSlotData

/** Conecta el ViewModel y los ajustes con la pantalla (que no sabe nada de ellos). */
@Composable
fun ConsultasRoute(
    viewModel: ConsultasViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.qvaApp
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val sims by app.simManager.availableSims.collectAsStateWithLifecycle()
    val activeSim by app.simManager.activeSim.collectAsStateWithLifecycle()
    val dualCompact by app.settings.dualSimCompactView.flow.collectAsStateWithLifecycle()

    ConsultasScreen(
        slots = slots,
        sims = sims,
        activeSlot = activeSim.slotIndex.coerceIn(0, ConsultasViewModel.SLOT_COUNT - 1),
        dualCompact = dualCompact,
        hasPermission = hasPermission,
        onRequestPermission = onRequestPermission,
        onFetch = { query, slot -> viewModel.fetch(query, slot) },
        onFetchAll = { slot -> viewModel.fetchAll(slot) },
        onFetchAllSims = { viewModel.fetchAllSims() },
        onDial = { code, slot ->
            app.ussdRepository.openDialerFallback(
                code,
                slotIndex = slot,
                subscriptionId = sims.firstOrNull { it.slotIndex == slot }?.subscriptionId ?: -1
            )
        },
        listState = listState,
        modifier = modifier
    )
}

@Composable
fun ConsultasScreen(
    slots: List<SimSlotData>,
    sims: List<SimCardInfo>,
    activeSlot: Int,
    dualCompact: Boolean,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onFetch: (UssdQuery, Int) -> Unit,
    onFetchAll: (Int) -> Unit,
    onFetchAllSims: () -> Unit,
    onDial: (String, Int) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    // Cada acción pide el permiso si todavía no se tiene.
    val fetch: (UssdQuery, Int) -> Unit = { query, slot ->
        if (hasPermission) onFetch(query, slot) else onRequestPermission()
    }
    val fetchAll: (Int) -> Unit = { slot -> if (hasPermission) onFetchAll(slot) else onRequestPermission() }
    val fetchAllSims: () -> Unit = { if (hasPermission) onFetchAllSims() else onRequestPermission() }

    val showDual = dualCompact && sims.size > 1
    // En vista dual, la SIM cuyo detalle se muestra abajo.
    var detailSlot by rememberSaveable { mutableIntStateOf(sims.firstOrNull()?.slotIndex ?: 0) }
    val effectiveDetailSlot = sims.firstOrNull { it.slotIndex == detailSlot }?.slotIndex
        ?: sims.firstOrNull()?.slotIndex ?: 0

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasPermission) {
            item(key = "permission", contentType = "permission") {
                PermissionWarningCard(onRequestPermission)
            }
        }

        if (showDual) {
            dualHeader(slots, fetchAllSims)

            sims.take(ConsultasViewModel.SLOT_COUNT).forEach { sim ->
                item(key = "sim_card_${sim.slotIndex}", contentType = "sim_card") {
                    CompactSimCard(
                        sim = sim,
                        data = slots[sim.slotIndex.coerceIn(0, ConsultasViewModel.SLOT_COUNT - 1)],
                        onRefresh = { fetchAll(sim.slotIndex) }
                    )
                }
            }

            item(key = "detail_tabs", contentType = "tabs") {
                val selectedIndex = sims.indexOfFirst { it.slotIndex == effectiveDetailSlot }.coerceAtLeast(0)
                TabRow(
                    selectedTabIndex = selectedIndex,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    sims.forEach { sim ->
                        Tab(
                            selected = sim.slotIndex == effectiveDetailSlot,
                            onClick = { detailSlot = sim.slotIndex },
                            text = {
                                Text(
                                    text = if (sim.phoneNumber.isNotBlank()) "${sim.label} • ${sim.phoneNumber}" else sim.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
            detailItems(
                slot = effectiveDetailSlot,
                data = slots[effectiveDetailSlot.coerceIn(0, ConsultasViewModel.SLOT_COUNT - 1)],
                onFetch = fetch,
                onDial = onDial
            )
        } else {
            val slot = activeSlot
            val data = slots[slot]
            val phone = sims.firstOrNull { it.slotIndex == slot }?.phoneNumber.orEmpty()

            item(key = "hero", contentType = "hero") {
                HeroBalanceCard(
                    phone = phone,
                    saldo = data.saldo.data.saldo,
                    lineaActiva = data.saldo.data.lineaActivaHasta,
                    vence = data.saldo.data.vence,
                    isLoading = data.saldo.isLoading,
                    updatedAt = data.saldo.updatedAt,
                    error = data.saldo.error,
                    raw = data.saldo.data.rawResponse,
                    onRefresh = { fetch(UssdQuery.SALDO, slot) },
                    onDial = { onDial(UssdQuery.SALDO.code, slot) }
                )
            }

            item(key = "refresh_all", contentType = "button") {
                RefreshAllButton(isRefreshing = data.isRefreshingAll, onClick = { fetchAll(slot) })
            }

            item(key = "stats", contentType = "stats") {
                val accents = LocalAccents.current
                val saldo = data.saldo.data
                StatsSection(
                    listOf(
                        StatEntry(
                            "Datos", saldo.datos,
                            if (saldo.vence.isNotBlank()) "Vence ${saldo.vence}" else "Internet",
                            Icons.Default.DataUsage, accents.blueBg, accents.blueFg
                        ),
                        StatEntry("Voz", saldo.voz, "Minutos", Icons.Default.PhoneInTalk, accents.greenBg, accents.greenFg),
                        StatEntry("SMS", saldo.sms, "Mensajes", Icons.Default.Sms, accents.purpleBg, accents.purpleFg)
                    )
                )
            }

            detailItems(
                slot = slot,
                data = data,
                onFetch = fetch,
                onDial = onDial
            )
        }

        item(key = "end_spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

/** Las tres tarjetas de detalle (datos/tarifa, bonos, límite) de una SIM. */
private fun LazyListScope.detailItems(
    slot: Int,
    data: SimSlotData,
    onFetch: (UssdQuery, Int) -> Unit,
    onDial: (String, Int) -> Unit
) {
    item(key = "datos_$slot", contentType = "query") {
        val accents = LocalAccents.current
        val q = data.datosTarifa
        QueryCard(
            title = "Paquete de datos y tarifa",
            ussdCode = UssdQuery.DATOS_TARIFA.code,
            icon = Icons.Default.DataUsage,
            isLoading = q.isLoading,
            error = q.error,
            raw = q.data.rawResponse,
            updatedAt = q.updatedAt,
            onRefresh = { onFetch(UssdQuery.DATOS_TARIFA, slot) },
            onDial = { onDial(UssdQuery.DATOS_TARIFA.code, slot) },
            iconBackground = accents.blueBg,
            iconTint = accents.blueFg
        ) { DatosTarifaContent(q.data) }
    }

    item(key = "bonos_$slot", contentType = "query") {
        val accents = LocalAccents.current
        val q = data.bonos
        QueryCard(
            title = "Bonos y promociones",
            ussdCode = UssdQuery.BONOS.code,
            icon = Icons.Default.AccountBalanceWallet,
            isLoading = q.isLoading,
            error = q.error,
            raw = q.data.rawResponse,
            updatedAt = q.updatedAt,
            onRefresh = { onFetch(UssdQuery.BONOS, slot) },
            onDial = { onDial(UssdQuery.BONOS.code, slot) },
            iconBackground = accents.amberBg,
            iconTint = accents.amberFg
        ) { BonosContent(q.data, queried = q.updatedAt > 0L) }
    }

    item(key = "limite_$slot", contentType = "query") {
        val accents = LocalAccents.current
        val q = data.limite
        QueryCard(
            title = "Límite de recarga",
            ussdCode = UssdQuery.LIMITE_RECARGA.code,
            icon = Icons.Default.Payments,
            isLoading = q.isLoading,
            error = q.error,
            raw = q.data.rawResponse,
            updatedAt = q.updatedAt,
            onRefresh = { onFetch(UssdQuery.LIMITE_RECARGA, slot) },
            onDial = { onDial(UssdQuery.LIMITE_RECARGA.code, slot) },
            iconBackground = accents.greenBg,
            iconTint = accents.greenFg
        ) { LimiteContent(q.data) }
    }
}

@Composable
private fun DatosTarifaContent(d: DatosTarifaParsed) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow(
            "Datos", d.datosInternacionales, Icons.Default.Language,
            highlighted = d.datosInternacionales.isNotBlank(), badgeColor = MaterialTheme.colorScheme.primary.takeIf { d.datosInternacionales.isNotBlank() }
        )
        InfoRow(
            "Mensajería toDus", d.mbTodus, Icons.Default.NetworkCheck,
            highlighted = d.mbTodus.isNotBlank(), badgeColor = AccentCyan.takeIf { d.mbTodus.isNotBlank() }
        )
        InfoRow(
            "Tarifa por consumo", d.estadoTarifa, Icons.Default.CheckCircle,
            highlighted = d.estadoTarifa.isNotBlank(),
            badgeColor = when {
                d.estadoTarifa.isBlank() -> null
                d.estadoTarifa.equals("Activa", ignoreCase = true) -> SuccessGreen
                else -> AccentAmber
            }
        )
        if (d.diasValidez.isNotBlank()) {
            InfoRow("Validez del paquete", d.diasValidez, Icons.Default.DateRange)
        }
    }
}

@Composable
private fun BonosContent(b: BonosParsed, queried: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!queried) {
            Text(
                "Pulsa «Consultar» para ver tus bonos activos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (b.listaBonos.isEmpty()) {
            InfoRow("Estado de bonos", b.mensajeEstado, Icons.Default.Payments)
        } else {
            b.listaBonos.forEach { bono ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                bono.titulo,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Vence: ${bono.vigencia}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AccentAmber,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                bono.cantidad,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LimiteContent(l: LimiteRecargaParsed) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow(
            "Monto permitido", l.montoPermitido, Icons.Default.Payments,
            highlighted = l.montoPermitido.isNotBlank(), badgeColor = AccentAmber.takeIf { l.montoPermitido.isNotBlank() }
        )
        InfoRow("Condición / fecha", l.fechaCondicion, Icons.Default.DateRange)
        if (l.isParsedSuccessfully && l.mensajeResumen.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    l.mensajeResumen,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun RefreshAllButton(isRefreshing: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = !isRefreshing,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Consultando todo…")
        } else {
            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Actualizar todo")
        }
    }
}

private fun LazyListScope.dualHeader(slots: List<SimSlotData>, onRefreshBoth: () -> Unit) {
    item(key = "dual_header", contentType = "dual_header") {
        val accents = LocalAccents.current
        val busy = slots.any { it.isBusy }
        AppCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(Icons.Default.Sync, accents.blueBg, accents.blueFg, boxSize = 40)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Panel doble SIM", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "Saldo y datos de ambas líneas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onRefreshBoth, enabled = !busy, shape = RoundedCornerShape(12.dp)) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Actualizar", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSimCard(sim: SimCardInfo, data: SimSlotData, onRefresh: () -> Unit) {
    val accents = LocalAccents.current
    val isFirst = sim.slotIndex == 0
    val bg = if (isFirst) accents.blueBg else accents.greenBg
    val fg = if (isFirst) accents.blueFg else accents.greenFg
    val saldo = data.saldo.data

    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                    Text(
                        sim.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = sim.phoneNumber.ifBlank { sim.carrierName },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onRefresh, enabled = !data.isBusy, shape = RoundedCornerShape(12.dp)) {
                    if (data.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Consultar", maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "Saldo principal",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                saldo.saldo.orDash(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (saldo.lineaActivaHasta.isNotBlank()) {
                Text(
                    "Línea activa hasta ${saldo.lineaActivaHasta}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("Datos", saldo.datos.ifBlank { data.datosTarifa.data.datosInternacionales }, Icons.Default.DataUsage, accents.blueFg, Modifier.weight(1f))
                MetricChip("Voz", saldo.voz, Icons.Default.PhoneInTalk, accents.greenFg, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("SMS", saldo.sms, Icons.Default.Sms, accents.purpleFg, Modifier.weight(1f))
                val tarifa = data.datosTarifa.data.estadoTarifa
                MetricChip(
                    "Tarifa",
                    tarifa.ifBlank { if (data.bonos.data.tieneBonos) "Con bonos" else "" },
                    Icons.Default.Payments,
                    accents.amberFg,
                    Modifier.weight(1f)
                )
            }

            rememberUpdatedText(data.saldo.updatedAt)?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            data.saldo.error?.let {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricChip(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value.orDash(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
