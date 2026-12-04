package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.QvaApp
import com.example.data.AppSettings
import com.example.data.BonosParsed
import com.example.data.DatosTarifaParsed
import com.example.data.LimiteRecargaParsed
import com.example.data.SaldoParsed
import com.example.data.SimManager
import com.example.data.UssdParser
import com.example.data.UssdQuery
import com.example.data.UssdRepository
import com.example.data.UssdResult
import com.example.widget.QvaUtilsWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Resultado de una consulta: datos, si está cargando, último error y cuándo se obtuvo. */
@Immutable
data class QueryState<T>(
    val data: T,
    val isLoading: Boolean = false,
    val error: String? = null,
    val updatedAt: Long = 0L
)

@Immutable
data class SimSlotData(
    val saldo: QueryState<SaldoParsed> = QueryState(SaldoParsed()),
    val datosTarifa: QueryState<DatosTarifaParsed> = QueryState(DatosTarifaParsed()),
    val bonos: QueryState<BonosParsed> = QueryState(BonosParsed()),
    val limite: QueryState<LimiteRecargaParsed> = QueryState(LimiteRecargaParsed()),
    val isRefreshingAll: Boolean = false
) {
    val isBusy: Boolean
        get() = isRefreshingAll || saldo.isLoading || datosTarifa.isLoading || bonos.isLoading || limite.isLoading
}

class ConsultasViewModel(
    application: Application,
    private val repository: UssdRepository,
    private val simManager: SimManager,
    private val settings: AppSettings
) : AndroidViewModel(application) {

    private val cache = application.getSharedPreferences("qvautils_ussd_cache", Context.MODE_PRIVATE)

    // Un elemento por ranura de SIM (índice 0 = SIM 1, índice 1 = SIM 2).
    private val _slots = MutableStateFlow(List(SLOT_COUNT) { SimSlotData() })
    val slots: StateFlow<List<SimSlotData>> = _slots.asStateFlow()

    init {
        // Muestra de inmediato lo último que se consultó, sin bloquear el arranque.
        viewModelScope.launch(Dispatchers.Default) {
            for (slot in 0 until SLOT_COUNT) {
                for (query in UssdQuery.entries) {
                    val raw = cache.getString(cacheKey(query, slot), null) ?: continue
                    val time = cache.getLong(cacheKey(query, slot) + "_t", 0L)
                    applyResponse(slot, query, raw, time, onlyIfEmpty = true)
                }
            }
        }
    }

    private fun cacheKey(query: UssdQuery, slot: Int) = "${query.name}_$slot"

    private fun update(slot: Int, transform: (SimSlotData) -> SimSlotData) {
        _slots.update { list -> list.mapIndexed { i, data -> if (i == slot) transform(data) else data } }
    }

    private fun activeSlot() = simManager.activeSim.value.slotIndex.coerceIn(0, SLOT_COUNT - 1)

    private fun subscriptionFor(slot: Int): Int? {
        val sims = simManager.availableSims.value
        val sim = sims.firstOrNull { it.slotIndex == slot }
        // Si hay SIM detectadas y esta ranura no tiene ninguna, no se debe consultar por otra línea.
        if (sim == null && sims.any { it.subscriptionId != -1 }) return null
        return sim?.subscriptionId ?: -1
    }

    // ---- API pública -------------------------------------------------------------------------

    /** Consulta una sola operación. slot = null usa la SIM activa. */
    fun fetch(query: UssdQuery, slot: Int? = null) {
        viewModelScope.launch { run(query, slot ?: activeSlot()) }
    }

    /** Todas las consultas de una SIM, una tras otra. */
    fun fetchAll(slot: Int? = null) {
        viewModelScope.launch { runAll(listOf(slot ?: activeSlot()), UssdQuery.entries) }
    }

    /** Actualización rápida (saldo + datos/tarifa) de todas las SIM detectadas. */
    fun fetchAllSims() {
        val slotList = simManager.availableSims.value.map { it.slotIndex.coerceIn(0, SLOT_COUNT - 1) }.distinct()
        viewModelScope.launch {
            runAll(slotList, listOf(UssdQuery.SALDO, UssdQuery.DATOS_TARIFA))
        }
    }

    // ---- Implementación ----------------------------------------------------------------------

    private suspend fun runAll(slotList: List<Int>, queries: List<UssdQuery>) {
        for (slot in slotList) {
            if (_slots.value[slot].isRefreshingAll) continue
            update(slot) { it.copy(isRefreshingAll = true) }
            try {
                queries.forEachIndexed { index, query ->
                    if (index > 0) delay(INTER_QUERY_DELAY_MS)
                    run(query, slot)
                }
            } finally {
                update(slot) { it.copy(isRefreshingAll = false) }
            }
        }
    }

    private suspend fun run(query: UssdQuery, slot: Int) {
        val subscriptionId = subscriptionFor(slot)
        if (subscriptionId == null) {
            setError(slot, query, "La SIM ${slot + 1} no está disponible.")
            return
        }

        setLoading(slot, query)
        when (val result = repository.executeUssd(query.code, subscriptionId)) {
            is UssdResult.Success -> {
                val time = System.currentTimeMillis()
                withContext(Dispatchers.Default) {
                    applyResponse(slot, query, result.rawResponse, time, onlyIfEmpty = false)
                    cache.edit()
                        .putString(cacheKey(query, slot), result.rawResponse)
                        .putLong(cacheKey(query, slot) + "_t", time)
                        .apply()
                }
                if (query == UssdQuery.SALDO && settings.autoWidgetSync.value) pushToWidget(slot)
            }
            is UssdResult.Error -> setError(slot, query, result.message)
        }
    }

    private fun pushToWidget(slot: Int) {
        // El widget muestra la SIM activa; no lo pisamos con datos de la otra.
        if (slot != activeSlot()) return
        val saldo = _slots.value[slot].saldo.data
        val sims = simManager.availableSims.value
        QvaUtilsWidgetProvider.pushData(
            getApplication(), saldo.saldo, saldo.datos, saldo.voz,
            QvaUtilsWidgetProvider.simLabel(simManager.activeSim.value, sims.size)
        )
    }

    private fun setLoading(slot: Int, query: UssdQuery) = update(slot) { d ->
        when (query) {
            UssdQuery.SALDO -> d.copy(saldo = d.saldo.copy(isLoading = true, error = null))
            UssdQuery.DATOS_TARIFA -> d.copy(datosTarifa = d.datosTarifa.copy(isLoading = true, error = null))
            UssdQuery.BONOS -> d.copy(bonos = d.bonos.copy(isLoading = true, error = null))
            UssdQuery.LIMITE_RECARGA -> d.copy(limite = d.limite.copy(isLoading = true, error = null))
        }
    }

    private fun setError(slot: Int, query: UssdQuery, message: String) = update(slot) { d ->
        when (query) {
            UssdQuery.SALDO -> d.copy(saldo = d.saldo.copy(isLoading = false, error = message))
            UssdQuery.DATOS_TARIFA -> d.copy(datosTarifa = d.datosTarifa.copy(isLoading = false, error = message))
            UssdQuery.BONOS -> d.copy(bonos = d.bonos.copy(isLoading = false, error = message))
            UssdQuery.LIMITE_RECARGA -> d.copy(limite = d.limite.copy(isLoading = false, error = message))
        }
    }

    /** Interpreta la respuesta y la publica. Se llama fuera del hilo principal. */
    private fun applyResponse(slot: Int, query: UssdQuery, raw: String, time: Long, onlyIfEmpty: Boolean) {
        when (query) {
            UssdQuery.SALDO -> {
                val parsed = UssdParser.parseSaldo(raw)
                update(slot) { d ->
                    if (onlyIfEmpty && d.saldo.updatedAt != 0L) d
                    else d.copy(saldo = QueryState(parsed, updatedAt = time))
                }
            }
            UssdQuery.DATOS_TARIFA -> {
                val parsed = UssdParser.parseDatosTarifa(raw)
                update(slot) { d ->
                    if (onlyIfEmpty && d.datosTarifa.updatedAt != 0L) d
                    else d.copy(datosTarifa = QueryState(parsed, updatedAt = time))
                }
            }
            UssdQuery.BONOS -> {
                val parsed = UssdParser.parseBonos(raw)
                update(slot) { d ->
                    if (onlyIfEmpty && d.bonos.updatedAt != 0L) d
                    else d.copy(bonos = QueryState(parsed, updatedAt = time))
                }
            }
            UssdQuery.LIMITE_RECARGA -> {
                val parsed = UssdParser.parseLimiteRecarga(raw)
                update(slot) { d ->
                    if (onlyIfEmpty && d.limite.updatedAt != 0L) d
                    else d.copy(limite = QueryState(parsed, updatedAt = time))
                }
            }
        }
    }

    companion object {
        const val SLOT_COUNT = 2
        private const val INTER_QUERY_DELAY_MS = 800L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as QvaApp
                ConsultasViewModel(app, app.ussdRepository, app.simManager, app.settings)
            }
        }
    }
}
