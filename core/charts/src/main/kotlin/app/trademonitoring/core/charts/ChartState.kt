package app.trademonitoring.core.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.trademonitoring.core.charts.scale.TimeRange

/**
 * The visible time range of a chart, hoisted so that others can read it (observe [range]) and drive it
 * (assign [range]), e.g. stream 3.1 syncs the slots of a link group this way.
 * While [range] is null the chart follows the latest candles.
 */
@Stable
class ChartState(initialRange: TimeRange? = null) {
    var range: TimeRange? by mutableStateOf(initialRange)

    /** Goes back to following the latest candles. */
    fun followLatest() {
        range = null
    }
}

@Composable
fun rememberChartState(): ChartState = remember { ChartState() }
