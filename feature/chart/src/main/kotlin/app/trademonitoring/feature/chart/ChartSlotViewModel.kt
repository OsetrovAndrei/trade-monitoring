package app.trademonitoring.feature.chart

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.data.CandleRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.ui.ChartOverlay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * One chart slot. The slot's series comes from outside ([show]: the grid owns symbol and timeframe); the chart type and
 * the indicators are the slot's own and survive configuration changes and process death in [SavedStateHandle].
 * The data flows only while the UI collects [state] (plus 5 s for a configuration change), so a hidden slot holds no
 * WebSocket subscription.
 */
@HiltViewModel
class ChartSlotViewModel @Inject constructor(
    candles: CandleRepository,
    overlays: Set<@JvmSuppressWildcards ChartOverlay>,
    dispatchers: AppDispatchers,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val key = MutableStateFlow<SlotKey?>(null)
    private val olderRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val chartType = savedState.getStateFlow(KEY_TYPE, ChartType.Candles.name)
        .map { name -> ChartType.entries.firstOrNull { it.name == name } ?: ChartType.Candles }
    private val indicators = savedState.getStateFlow(KEY_INDICATORS, ArrayList<String>())
        .map { names -> ChartIndicator.entries.filterTo(LinkedHashSet()) { it.name in names } }

    val state: StateFlow<ChartSlotUiState> = ChartSlotEngine(candles, overlays, dispatchers)
        .state(key, chartType, indicators, olderRequests, retries)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartSlotUiState())

    /** Shows [symbol] at [timeframe]; null empties the slot. Calling it again with the same values changes nothing. */
    fun show(symbol: Symbol?, timeframe: Timeframe) {
        key.value = symbol?.let { SlotKey(it, timeframe) }
    }

    fun onEvent(event: ChartSlotEvent) {
        when (event) {
            is ChartSlotEvent.SetChartType -> savedState[KEY_TYPE] = event.type.name
            is ChartSlotEvent.ToggleIndicator -> {
                val current = savedState.get<ArrayList<String>>(KEY_INDICATORS) ?: ArrayList()
                val name = event.indicator.name
                savedState[KEY_INDICATORS] = ArrayList(if (name in current) current - name else current + name)
            }
            ChartSlotEvent.LoadOlder -> olderRequests.tryEmit(Unit)
            ChartSlotEvent.Retry -> retries.tryEmit(Unit)
        }
    }

    private companion object {
        const val KEY_TYPE = "chartType"
        const val KEY_INDICATORS = "indicators"
    }
}
