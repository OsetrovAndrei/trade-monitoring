package app.trademonitoring.feature.chart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.data.CandleRepository
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.ui.ChartOverlay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One chart slot. The slot's series comes from outside ([show]: the grid owns symbol and timeframe); the chart type and
 * the indicators are the slot's own and live in [ChartSlotSettingsStore] under the slot id, so they survive the
 * ViewModel (another tab clears it) and app restarts.
 * The data flows only while the UI collects [state] (plus 5 s for a configuration change), so a hidden slot holds no
 * WebSocket subscription.
 */
@HiltViewModel
class ChartSlotViewModel @Inject constructor(
    candles: CandleRepository,
    overlays: Set<@JvmSuppressWildcards ChartOverlay>,
    dispatchers: AppDispatchers,
    private val settingsStore: ChartSlotSettingsStore,
    appSettings: SettingsRepository,
) : ViewModel() {
    private val key = MutableStateFlow<SlotKey?>(null)
    private val settingsKey = MutableStateFlow<String?>(null)
    private val olderRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val settings = settingsKey.flatMapLatest { id -> id?.let(settingsStore::settings) ?: flowOf(ChartSlotSettings()) }
    private val chartType = settings.map { it.chartType }
    private val indicators = settings.map { it.indicators }

    val state: StateFlow<ChartSlotUiState> = combine(
        ChartSlotEngine(candles, overlays, dispatchers).state(key, chartType, indicators, olderRequests, retries),
        appSettings.settings.map { it.hidePanesInLowSlots }.distinctUntilChanged(),
    ) { slot, hide -> slot.copy(hidePanesInLowSlots = hide) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartSlotUiState())

    /**
     * Shows [symbol] at [timeframe] with the chart type and indicators stored for [slotId]; null empties the slot.
     * Calling it again with the same values changes nothing.
     */
    fun show(symbol: Symbol?, timeframe: Timeframe, slotId: String) {
        settingsKey.value = slotId
        key.value = symbol?.let { SlotKey(it, timeframe) }
    }

    fun onEvent(event: ChartSlotEvent) {
        when (event) {
            is ChartSlotEvent.SetChartType -> settingsKey.value?.let { id ->
                viewModelScope.launch { settingsStore.setChartType(id, event.type) }
            }
            is ChartSlotEvent.ToggleIndicator -> settingsKey.value?.let { id ->
                viewModelScope.launch { settingsStore.toggleIndicator(id, event.indicator) }
            }
            ChartSlotEvent.LoadOlder -> olderRequests.tryEmit(Unit)
            ChartSlotEvent.Retry -> retries.tryEmit(Unit)
        }
    }
}
