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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.ChartColors
import app.trademonitoring.core.charts.ChartFormatters
import app.trademonitoring.core.charts.R
import app.trademonitoring.core.charts.TradeChart
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.NewsMarker
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val CHART_COUNT = 9
private const val CANDLE_COUNT = 500
private const val TICK_PERIOD_MS = 250L
private const val TICKS_PER_CANDLE = 12 // a new candle every 3 seconds, so the demo shows appends as well as ticks
private val SYMBOLS = listOf("BTC", "ETH", "SOL", "BNB", "XRP", "DOGE", "ADA", "AAPLx", "TSLAx")

/**
 * Nine live charts of 500 candles each, with a frame-time meter: the 1.1 spike measures the renderer on the tablet
 * with it. The crosshair is shared between the charts (hold a finger on one of them).
 */
@Composable
fun ChartsDemoScreen() {
    val series = remember {
        val random = Random(42)
        val end = System.currentTimeMillis() / DEMO_INTERVAL_MS * DEMO_INTERVAL_MS
        List(CHART_COUNT) { i ->
            mutableStateOf(randomCandles(random, CANDLE_COUNT, end, startPrice = 50.0 * (i + 1)))
        }
    }
    val markers = remember { series.mapIndexed { i, s -> listOf(NewsMarker("news-$i", s.value[CANDLE_COUNT - 40].timeMs)) } }
    var type by remember { mutableStateOf(ChartType.Candles) }
    var showVolume by remember { mutableStateOf(true) }
    var crosshair by remember { mutableStateOf<ChartCrosshair?>(null) }

    LaunchedEffect(Unit) {
        val random = Random(7)
        var n = 0
        while (true) {
            delay(TICK_PERIOD_MS)
            n++
            val append = n % TICKS_PER_CANDLE == 0
            for (s in series) {
                val list = s.value
                s.value = if (append) {
                    list.drop(1) + nextCandle(random, list.last().timeMs + DEMO_INTERVAL_MS, list.last().close)
                } else {
                    list.dropLast(1) + tick(random, list.last())
                }
            }
        }
    }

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
        }
        FrameStats(Modifier.padding(vertical = 4.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until 3) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            TradeChart(
                                candles = series[i].value,
                                intervalMs = DEMO_INTERVAL_MS,
                                colors = colors,
                                formatters = ChartFormatters.Default,
                                type = type,
                                markers = markers[i],
                                showVolume = showVolume,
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
