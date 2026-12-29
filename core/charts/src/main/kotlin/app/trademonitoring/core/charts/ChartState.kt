package app.trademonitoring.core.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.trademonitoring.core.charts.scale.TimeRange

/**
 * The visible time range of a chart, hoisted so that others can read it (observe [visibleRange]) and drive it
 * (assign [range]), e.g. stream 3.1 syncs the slots of a link group this way.
 *
 * The chart follows the latest candles while [range] is null, and also after a gesture that left the newest candle in
 * view ([moveTo]): the range then moves on with every new candle. A range that shows only history stays where it is.
 */
@Stable
class ChartState(initialRange: TimeRange? = null) {
    private class View(val range: TimeRange, val newestMs: Long?)

    private var view: View? by mutableStateOf(initialRange?.let { View(it, null) })

    /** The range as it was last set; [visibleRange] is where it is now. Assigning it pins the chart to that range. */
    var range: TimeRange?
        get() = view?.range
        set(value) {
            view = value?.let { View(it, null) }
        }

    /**
     * Shows [range] over candles [intervalMs] apart whose newest one opens at [newestMs], and follows new candles if any
     * part of that one is in view. A candle is drawn around its open time, so half of it can show past either edge.
     */
    fun moveTo(range: TimeRange, newestMs: Long, intervalMs: Long) {
        val half = intervalMs / 2
        view = View(range, newestMs.takeIf { it in range.fromMs - half..range.toMs + half })
    }

    /** The range to show now that the newest candle opens at [newestMs]; null while the chart shows its default window. */
    fun visibleRange(newestMs: Long): TimeRange? {
        val current = view ?: return null
        val followed = current.newestMs ?: return current.range
        return if (newestMs > followed) current.range.panBy(newestMs - followed) else current.range
    }

    /** Goes back to the default window over the latest candles. */
    fun followLatest() {
        view = null
    }
}

@Composable
fun rememberChartState(): ChartState = remember { ChartState() }
