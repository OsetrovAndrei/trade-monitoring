package app.trademonitoring.core.charts.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.ChartColors
import app.trademonitoring.core.charts.ChartFormatters
import app.trademonitoring.core.charts.R
import app.trademonitoring.core.charts.TradeChart
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.NewsMarker


/**
 * Nine live charts of 500 candles each, with a frame-time meter: the 1.1 spike measures the renderer on the tablet
 * with it. The crosshair is shared between the charts (hold a finger on one of them).
 */
@Composable
fun ChartsDemoScreen() {
    var ticking by remember { mutableStateOf(true) }
    var cache by remember { mutableStateOf(false) } // on crashed with a StackOverflowError on the tablet
    val series = rememberLiveSeries(ticking)
    val markers = remember { series.mapIndexed { i, s -> listOf(NewsMarker("news-$i", s.value[CANDLE_COUNT - 40].timeMs)) } }
    var type by remember { mutableStateOf(ChartType.Candles) }
    var showVolume by remember { mutableStateOf(true) }
    var showAxes by remember { mutableStateOf(true) }
    var crosshair by remember { mutableStateOf<ChartCrosshair?>(null) }

    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) {
        ChartColors(
            up = scheme.tertiary,
            down = scheme.error,
            line = scheme.primary,
            grid = scheme.outlineVariant.copy(alpha = 0.4f),
            axisText = scheme.onSurfaceVariant,
            crosshair = scheme.onSurface.copy(alpha = 0.7f),
            crosshairLabelBackground = scheme.surfaceVariant,
            crosshairLabelText = scheme.onSurfaceVariant,
            marker = scheme.secondary,
        )
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeChip(ChartType.Candles, R.string.charts_demo_type_candles, type) { type = it }
            TypeChip(ChartType.Bars, R.string.charts_demo_type_bars, type) { type = it }
            TypeChip(ChartType.Line, R.string.charts_demo_type_line, type) { type = it }
            TypeChip(ChartType.Area, R.string.charts_demo_type_area, type) { type = it }
            FilterChip(
                selected = showVolume,
                onClick = { showVolume = !showVolume },
                label = { Text(stringResource(R.string.charts_demo_volume)) },
            )
            FilterChip(
                selected = showAxes,
                onClick = { showAxes = !showAxes },
                label = { Text(stringResource(R.string.charts_demo_axes)) },
            )
            FilterChip(
                selected = ticking,
                onClick = { ticking = !ticking },
                label = { Text(stringResource(R.string.charts_demo_ticks)) },
            )
            FilterChip(
                selected = cache,
                onClick = { cache = !cache },
                label = { Text(stringResource(R.string.charts_demo_cache)) },
            )
        }
        // Every switch restarts the meter, so a reading belongs to one setting.
        FrameStats(resetKey = listOf(type, showVolume, showAxes, ticking, cache), modifier = Modifier.padding(vertical = 4.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until 3) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            DemoChart(
                                series = series[i],
                                colors = colors,
                                type = type,
                                markers = markers[i],
                                showVolume = showVolume,
                                showAxes = showAxes,
                                cache = cache,
                                crosshair = crosshair,
                                onCrosshairChange = { crosshair = it },
                            )
                            Text(
                                SYMBOLS[i],
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeChip(chart: ChartType, label: Int, selected: ChartType, onSelect: (ChartType) -> Unit) {
    FilterChip(selected = chart == selected, onClick = { onSelect(chart) }, label = { Text(stringResource(label)) })
}

/** Reads the live series here, so a tick recomposes this chart only and not the whole screen. */
@Composable
private fun DemoChart(
    series: State<List<ChartCandle>>,
    colors: ChartColors,
    type: ChartType,
    markers: List<NewsMarker>,
    showVolume: Boolean,
    showAxes: Boolean,
    cache: Boolean,
    crosshair: ChartCrosshair?,
    onCrosshairChange: (ChartCrosshair?) -> Unit,
) {
    TradeChart(
        candles = series.value,
        intervalMs = DEMO_INTERVAL_MS,
        colors = colors,
        formatters = ChartFormatters.Default,
        type = type,
        markers = markers,
        showVolume = showVolume,
        showAxes = showAxes,
        cacheHistory = cache,
        modifier = Modifier.drawWithContent {
            val start = System.nanoTime()
            drawContent()
            DemoTimers.drawNanos += System.nanoTime() - start
            DemoTimers.draws++
        },
        crosshair = crosshair,
        onCrosshairChange = onCrosshairChange,
    )
}
