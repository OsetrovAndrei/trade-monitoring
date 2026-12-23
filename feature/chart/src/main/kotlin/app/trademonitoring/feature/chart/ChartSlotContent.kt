package app.trademonitoring.feature.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.navigation.FullscreenChartKey
import app.trademonitoring.core.navigation.LocalNavigator
import app.trademonitoring.core.ui.SlotActions
import app.trademonitoring.core.ui.SlotContent
import app.trademonitoring.core.ui.SlotParams
import javax.inject.Inject

/** The chart slot as the grid sees it ([SlotContent]): one [ChartSlotViewModel] per slot id. */
class ChartSlotContent @Inject constructor() : SlotContent {
    @Composable
    override fun Content(slot: SlotParams, actions: SlotActions, modifier: Modifier) {
        val viewModel: ChartSlotViewModel = hiltViewModel(key = "chart-slot-${slot.slotId}")
        LaunchedEffect(slot.symbol, slot.timeframe, slot.slotId) { viewModel.show(slot.symbol, slot.timeframe, slot.slotId) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        ChartSlotScreen(
            state = state.forSlot(slot.symbol, slot.timeframe),
            isFullscreen = slot.isFullscreen,
            onEvent = viewModel::onEvent,
            onTimeframeChanged = actions.onTimeframeChanged,
            onPickInstrument = actions.onPickInstrument,
            onToggleFullscreen = actions.onToggleFullscreen,
            onActivate = actions.onActivate,
            modifier = modifier,
        )
    }
}

/**
 * A chart on its own, with its timeframe kept here (no grid around it): the [FullscreenChartKey] screen and the debug
 * demo. [onClose] leaves full screen; [onPickInstrument] null hides "change instrument".
 */
@Composable
internal fun StandaloneChartRoute(
    symbol: Symbol?,
    initialTimeframe: Timeframe,
    viewModelKey: String,
    isFullscreen: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onPickInstrument: (() -> Unit)? = null,
) {
    val viewModel: ChartSlotViewModel = hiltViewModel(key = viewModelKey)
    var timeframeCode by rememberSaveable(viewModelKey) { mutableStateOf(initialTimeframe.code) }
    val timeframe = Timeframe.fromCode(timeframeCode) ?: initialTimeframe
    LaunchedEffect(symbol, timeframe, viewModelKey) { viewModel.show(symbol, timeframe, viewModelKey) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChartSlotScreen(
        state = state.forSlot(symbol, timeframe),
        isFullscreen = isFullscreen,
        onEvent = viewModel::onEvent,
        onTimeframeChanged = { timeframeCode = it.code },
        onPickInstrument = onPickInstrument,
        onToggleFullscreen = onClose,
        onActivate = {},
        modifier = modifier,
    )
}

/**
 * The [FullscreenChartKey] entry: the chart over the whole screen; "exit full screen" goes back. It has a ViewModel of
 * its own, so it starts with the default chart type and no indicators. The grid shows its own slot full screen through
 * `SlotParams.isFullscreen` instead, which keeps the slot's settings; this key is for screens outside the grid.
 */
@Composable
internal fun FullscreenChartRoute(key: FullscreenChartKey) {
    val navigator = LocalNavigator.current
    StandaloneChartRoute(
        symbol = Symbol.parseOrNull(key.symbol),
        initialTimeframe = key.timeframe?.let(Timeframe::fromCode) ?: Timeframe.H1,
        viewModelKey = "chart-fullscreen-${key.symbol}",
        isFullscreen = true,
        onClose = navigator::back,
    )
}
