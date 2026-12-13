package app.trademonitoring.core.domain.indicators

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Golden values come from an independent pandas implementation of the same conventions
 * (SMA-seeded EMA, Wilder RSI, MACD signal seeded with the SMA of the first MACD values).
 */
class IndicatorTest {
    private val closes = doubleArrayOf(
        100.0, 100.45, 100.04, 98.7, 98.02, 96.53, 96.62, 98.63, 97.9, 96.96, 97.7, 98.24, 98.39, 97.0, 96.95,
        98.0, 95.98, 95.29, 92.44, 90.51, 87.75, 87.39, 85.49, 85.9, 86.13, 85.85, 82.08, 81.27, 81.2, 81.37,
        79.07, 78.36, 76.89, 75.67, 77.27, 76.05, 76.01, 77.33, 76.46, 76.29, 76.45, 76.55, 74.71, 74.83, 76.87,
        74.54, 75.83, 76.01, 75.05, 78.05, 79.19, 77.4, 77.51, 78.37, 78.09, 79.11, 79.01, 80.01, 82.17, 81.16,
    )

    private fun check(expected: Map<Int, Double>, actual: List<Double>, tol: Double = 1e-4) {
        for ((i, v) in expected) assertEquals(v, actual[i], tol, "index $i")
    }

    @Test
    fun `sma matches the reference`() {
        val out = Sma(5).series(closes)
        assertTrue(out.take(4).all { it.isNaN() })
        check(mapOf(4 to 99.442, 9 to 97.328, 14 to 97.656, 25 to 86.152, 33 to 78.272, 59 to 80.292), out)
    }

    @Test
    fun `ema matches the reference`() {
        val out = Ema(10).series(closes)
        assertTrue(out.take(9).all { it.isNaN() })
        check(mapOf(9 to 98.385, 14 to 97.848415, 25 to 88.926228, 45 to 76.194062, 59 to 79.420319), out)
    }

    @Test
    fun `rsi matches the reference`() {
        val out = Rsi(14).series(closes)
        assertTrue(out.take(14).all { it.isNaN() })
        check(mapOf(14 to 36.148955, 20 to 19.447554, 34 to 19.408761, 45 to 28.441227, 59 to 56.070746), out)
    }

    @Test
    fun `macd matches the reference`() {
        val out = Macd().series(closes)
        assertTrue(out.take(25).all { it.macd.isNaN() })
        assertTrue(out.take(33).all { it.signal.isNaN() && it.histogram.isNaN() })
        check(mapOf(25 to -5.035756, 26 to -5.269773, 34 to -5.879754, 59 to -0.287408), out.map { it.macd })
        check(mapOf(33 to -5.565685, 34 to -5.628499, 45 to -4.615006, 59 to -1.331705), out.map { it.signal })
        check(mapOf(33 to -0.414234, 34 to -0.251255, 45 to 0.634324, 59 to 1.044298), out.map { it.histogram })
    }

    @Test
    fun `rsi edge cases`() {
        assertEquals(100.0, Rsi(3).series(doubleArrayOf(1.0, 2.0, 3.0, 4.0, 5.0)).last())
        assertEquals(50.0, Rsi(3).series(doubleArrayOf(2.0, 2.0, 2.0, 2.0, 2.0)).last())
        assertEquals(0.0, Rsi(3).series(doubleArrayOf(5.0, 4.0, 3.0, 2.0, 1.0)).last())
    }

    @Test
    fun `preview equals add and changes nothing`() {
        val makers = listOf<() -> Indicator<*>>({ Sma(5) }, { Ema(10) }, { Rsi(14) }, { Macd() })
        for (make in makers) {
            val a = make()
            val b = make()
            for (c in closes) {
                a.preview(c + 7.0) // a speculative tick must not leak into state
                a.preview(c - 3.0)
                assertEquals(b.add(c).toString(), a.preview(c).toString())
                a.add(c)
            }
        }
    }

    @Test
    fun `live indicator replaces the forming bar and matches a batch run`() {
        val live = LiveIndicator(Macd())
        val times = LongArray(closes.size) { it * 60_000L }
        // two intermediate ticks per candle before its final close
        for (i in closes.indices) {
            live.onCandle(times[i], closes[i] + 1.5)
            live.onCandle(times[i], closes[i] - 0.5)
            live.onCandle(times[i], closes[i])
        }
        val batch = Macd().series(closes)
        assertEquals(batch.size, live.values.size)
        assertEquals(batch.last().histogram, live.values.last().histogram, 1e-9)
        assertEquals(batch[40].signal, live.values[40].signal, 1e-9)
    }

    @Test
    fun `live indicator ignores out of order updates and loads history`() {
        val live = LiveIndicator(Sma(2))
        live.load(longArrayOf(10, 20, 30), doubleArrayOf(1.0, 3.0, 5.0))
        assertEquals(null, live.onCandle(20, 99.0))
        assertEquals(listOf(Double.NaN, 2.0, 4.0).map { it.toString() }, live.values.map { it.toString() })
    }
}
