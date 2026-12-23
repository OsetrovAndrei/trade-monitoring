package app.trademonitoring.core.charts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.PriceRange
import app.trademonitoring.core.charts.scale.TimeRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The cached layer must be redrawn exactly when something it draws changes: everything but the last values. */
class StaticKeyTest {
    private val interval = 60_000L
    private val candles = (0 until 10).map { ChartCandle(it * interval, 10.0, 12.0, 9.0, 11.0) }
    private val colors = ChartColors(
        up = Color.Green, down = Color.Red, line = Color.Blue, grid = Color.Gray, axisText = Color.White,
        crosshair = Color.White, crosshairLabelBackground = Color.Black, crosshairLabelText = Color.White, marker = Color.Yellow,
    )
    private val rsiRange = PriceRange(0.0, 100.0)

    private fun values(last: Double = 5.0, previous: Double = 4.0) =
        DoubleArray(10) { if (it == 9) last else if (it == 8) previous else it.toDouble() }

    private fun key(
        lineValues: DoubleArray = values(),
        lineColor: Color = Color.Cyan,
        lineWidth: Float = 1.3f,
        paneValues: DoubleArray = values(),
        levels: List<Double> = listOf(30.0, 70.0),
        range: PriceRange? = rsiRange,
        data: List<ChartCandle> = candles,
    ) = ChartFrame(
        candles = data,
        intervalMs = interval,
        type = ChartType.Candles,
        range = TimeRange(0, 10 * interval),
        priceRange = PriceRange(0.0, 20.0),
        plotWidth = 300f,
        plotHeight = 200f,
        showVolume = false,
        showAxes = true,
        markers = emptyList(),
        crosshair = null,
        colors = colors,
        formatters = ChartFormatters.Default,
        lines = listOf(ChartLine("ma", lineValues, lineColor, lineWidth.dp)),
        panes = listOf(ChartPane("rsi", lines = listOf(ChartLine("rsi", paneValues, Color.Magenta)), range = range, levels = levels)),
    ).staticKey()

    @Test
    fun `a new last value of a line or a pane keeps the cached layer`() {
        assertEquals(key(), key(lineValues = values(last = 99.0), paneValues = values(last = 1.0)))
    }

    @Test
    fun `a changed earlier value redraws it`() {
        assertNotEquals(key(), key(lineValues = values(previous = 7.0)))
        assertNotEquals(key(), key(paneValues = values(previous = 7.0)))
    }

    @Test
    fun `a changed look redraws it`() {
        assertNotEquals(key(), key(lineColor = Color.Red))
        assertNotEquals(key(), key(lineWidth = 2f))
        assertNotEquals(key(), key(levels = listOf(20.0, 80.0)))
        assertNotEquals(key(), key(range = PriceRange(-10.0, 110.0)))
    }

    @Test
    fun `a new visible high moves the max label, so it redraws the labels`() {
        val spike = candles.dropLast(1) + candles.last().copy(high = 15.0)
        assertNotEquals(key(), key(data = spike))
    }

    @Test
    fun `NaN values before the warm-up keep the key stable`() {
        val warmingUp = DoubleArray(10) { Double.NaN }
        assertEquals(key(lineValues = warmingUp), key(lineValues = warmingUp.copyOf()))
    }
}
