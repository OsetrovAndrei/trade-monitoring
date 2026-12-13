package app.trademonitoring.feature.chart

import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.domain.indicators.Ema
import app.trademonitoring.core.domain.indicators.Macd
import app.trademonitoring.core.domain.indicators.Rsi
import app.trademonitoring.core.domain.indicators.Sma
import app.trademonitoring.core.domain.indicators.series
import org.junit.Test
import kotlin.math.sin
import kotlin.test.assertContentEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class IndicatorCalculatorTest {
    private val all = ChartIndicator.entries.toSet()

    private fun series(n: Int, start: Int = 0, lastClose: Double? = null) = (start until start + n).map { i ->
        val close = if (lastClose != null && i == start + n - 1) lastClose else 100 + 10 * sin(i / 5.0)
        ChartCandle(i * MINUTE, close, close + 1, close - 1, close)
    }

    /** The reference: every indicator over all closes from scratch, with the core:domain implementations. */
    private fun reference(candles: List<ChartCandle>): IndicatorValues {
        val closes = DoubleArray(candles.size) { candles[it].close }
        val macd = Macd(12, 26, 9).series(closes)
        return IndicatorValues(
            sma = Sma(10).series(closes).toDoubleArray(),
            ema = Ema(21).series(closes).toDoubleArray(),
            rsi = Rsi(14).series(closes).toDoubleArray(),
            macd = MacdSeries(
                macd.map { it.macd }.toDoubleArray(),
                macd.map { it.signal }.toDoubleArray(),
                macd.map { it.histogram }.toDoubleArray(),
            ),
        )
    }

    private fun assertSameValues(expected: IndicatorValues, actual: IndicatorValues) {
        assertContentEquals(expected.sma, actual.sma)
        assertContentEquals(expected.ema, actual.ema)
        assertContentEquals(expected.rsi, actual.rsi)
        assertContentEquals(expected.macd!!.macd, actual.macd!!.macd)
        assertContentEquals(expected.macd!!.signal, actual.macd!!.signal)
        assertContentEquals(expected.macd!!.histogram, actual.macd!!.histogram)
    }

    @Test
    fun `ticks and new candles give the same values as computing from scratch`() {
        val calc = IndicatorCalculator()
        calc.compute(series(60), all)
        // The forming candle moves twice, then a new candle starts and moves.
        val tick1 = series(60, lastClose = 120.0)
        assertSameValues(reference(tick1), calc.compute(tick1, all))
        val tick2 = series(60, lastClose = 90.0)
        assertSameValues(reference(tick2), calc.compute(tick2, all))
        val next = series(61, lastClose = 95.0)
        assertSameValues(reference(next), calc.compute(next, all))
    }

    @Test
    fun `history prepended by scroll-back starts over`() {
        val calc = IndicatorCalculator()
        calc.compute(series(40, start = 30), all)
        val longer = series(70)
        assertSameValues(reference(longer), calc.compute(longer, all))
    }

    @Test
    fun `a corrected last committed candle starts over`() {
        val calc = IndicatorCalculator()
        calc.compute(series(50), all) // commits 0..48, previews 49
        val corrected = series(51).toMutableList()
        corrected[48] = corrected[48].copy(close = 500.0)
        assertSameValues(reference(corrected), calc.compute(corrected, all))
    }

    @Test
    fun `a new revision starts over after a correction further back`() {
        val calc = IndicatorCalculator()
        calc.compute(series(50), all, revision = 0)
        val corrected = series(51).toMutableList()
        corrected[20] = corrected[20].copy(close = 500.0)
        assertSameValues(reference(corrected), calc.compute(corrected, all, revision = 1))
    }

    @Test
    fun `only enabled indicators are computed`() {
        val values = IndicatorCalculator().compute(series(30), setOf(ChartIndicator.RSI))
        assertNotNull(values.rsi)
        assertNull(values.sma)
        assertNull(values.ema)
        assertNull(values.macd)
    }

    @Test
    fun `nothing enabled or no candles gives no values`() {
        assertSame(IndicatorValues.NONE, IndicatorCalculator().compute(series(30), emptySet()))
        assertSame(IndicatorValues.NONE, IndicatorCalculator().compute(emptyList(), all))
    }
}
