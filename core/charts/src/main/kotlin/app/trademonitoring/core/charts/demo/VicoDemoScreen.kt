package app.trademonitoring.core.charts.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.scale.ChartCandle
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberCandlestickCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.candlestickModel

/**
 * The same nine live charts as [ChartsDemoScreen], drawn by Vico's candlestick layer with its default styling.
 * It exists for the 1.1 spike only: compare the frame meter of both demos on the tablet. Vico has no hooks for an
 * external crosshair or visible range, so this demo has neither.
 */
@Composable
fun VicoDemoScreen() {
    val series = rememberLiveSeries()
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        FrameStats(Modifier.padding(vertical = 4.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until 3) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            VicoCandles(series[i].value)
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
private fun VicoCandles(candles: List<ChartCandle>) {
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(candles) {
        producer.runTransaction {
            candlestickModel(
                x = List(candles.size) { it },
                opening = candles.map { it.open },
                closing = candles.map { it.close },
                low = candles.map { it.low },
                high = candles.map { it.high },
            )
        }
    }
    CartesianChartHost(
        chart = rememberCartesianChart(rememberCandlestickCartesianLayer()),
        modelProducer = producer,
        modifier = Modifier.fillMaxSize(),
    )
}
