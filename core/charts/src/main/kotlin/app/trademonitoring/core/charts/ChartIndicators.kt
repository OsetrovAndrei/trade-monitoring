package app.trademonitoring.core.charts

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.scale.PriceRange

/**
 * A line drawn along the candles, such as a moving average over the price or an RSI in a pane.
 * [values] has one value per candle, at the candle's index; NaN means no value there (the line has a gap).
 * The chart reads [values] on every frame and never copies them: pass a new array instead of changing one, and,
 * as with the candles, only the last value may change while the rest of the series stays the same.
 */
@Immutable
class ChartLine(
    /** Unique within the chart. */
    val id: String,
    val values: DoubleArray,
    val color: Color,
    val width: Dp = 1.3.dp,
)

/** Bars from zero, one value per candle (NaN for none), colored by sign. Same rules for [values] as [ChartLine]. */
@Immutable
class ChartHistogram(
    val values: DoubleArray,
    val positive: Color,
    val negative: Color,
)

/**
 * An indicator pane below the price, on the same time axis (RSI, MACD).
 *
 * The pane scales to [range] when it is set (RSI: 0..100), otherwise to the visible values of its [lines], its
 * [histogram] and its [levels]. [levels] are dashed horizontal lines (RSI 30 and 70, MACD 0), drawn in
 * [ChartColors.level]; [band] fills the area between two values (RSI 30..70) with [bandColor]. [label] is drawn at the
 * top left, e.g. "RSI 14  55.2". [format] writes the level values on the price axis.
 *
 * The chart caches what a pane draws until its look changes, comparing [format] by identity: keep the pane (or at least
 * [format]) in a `remember`, like [ChartFormatters], or the cached layer is drawn again on every frame.
 */
@Immutable
class ChartPane(
    /** Unique within the chart. */
    val id: String,
    val lines: List<ChartLine> = emptyList(),
    val histogram: ChartHistogram? = null,
    val range: PriceRange? = null,
    val levels: List<Double> = emptyList(),
    val band: ClosedFloatingPointRange<Double>? = null,
    val bandColor: Color = Color.Transparent,
    val label: String? = null,
    val format: ((Double) -> String)? = null,
)
