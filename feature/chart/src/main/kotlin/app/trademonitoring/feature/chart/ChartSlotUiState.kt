package app.trademonitoring.feature.chart

import androidx.compose.runtime.Immutable
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.ui.ChartMarker

/** Everything a chart slot shows. Immutable: every change is a new value. */
@Immutable
data class ChartSlotUiState(
    /** Null for an empty slot. */
    val symbol: Symbol? = null,
    val timeframe: Timeframe = Timeframe.H1,
    val chartType: ChartType = ChartType.Candles,
    val indicators: Set<ChartIndicator> = emptySet(),
    /** Oldest first, the forming candle last. */
    val candles: List<ChartCandle> = emptyList(),
    val indicatorValues: IndicatorValues = IndicatorValues.NONE,
    /** Markers of every bound `ChartOverlay`, moved to the open time of the candle that contains them. */
    val markers: List<ChartMarker> = emptyList(),
    val lastPrice: Double? = null,
    /** Change over 24 hours in percent (`dayChangePercent`, the same as the watchlist); null without a clean reference. */
    val changePercent: Double? = null,
    /** True while there is nothing to show yet and the first data is on its way. */
    val loading: Boolean = false,
    /** The last refresh from the server failed: what is shown may be old (cached). */
    val offline: Boolean = false,
    val loadingOlder: Boolean = false,
    /** False once scroll-back reached the start of the server's history. */
    val hasMoreHistory: Boolean = true,
    /** The user's setting: a slot too low for the RSI and MACD panes leaves them out. */
    val hidePanesInLowSlots: Boolean = true,
)

/**
 * This state as the slot that asks for [symbol] and [timeframe] shows it. Until the engine has caught up with them, it
 * is a loading state of that series, so the first frame never shows the empty slot or the previous instrument.
 */
internal fun ChartSlotUiState.forSlot(symbol: Symbol?, timeframe: Timeframe): ChartSlotUiState =
    if (this.symbol == symbol && (symbol == null || this.timeframe == timeframe)) {
        this
    } else {
        ChartSlotUiState(
            symbol,
            timeframe,
            chartType = chartType,
            indicators = indicators,
            loading = symbol != null,
            hidePanesInLowSlots = hidePanesInLowSlots,
        )
    }

/** One-way events from the slot UI to [ChartSlotViewModel]. */
sealed interface ChartSlotEvent {
    data class SetChartType(val type: ChartType) : ChartSlotEvent

    data class ToggleIndicator(val indicator: ChartIndicator) : ChartSlotEvent

    /** The visible range reached the oldest candle: fetch the page before it. */
    data object LoadOlder : ChartSlotEvent

    /** Try the server again after a failed refresh. */
    data object Retry : ChartSlotEvent
}
