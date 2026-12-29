package app.trademonitoring.core.charts.scale

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SteadyScaleTest {
    private fun fit(low: Double, high: Double) = PriceRange.around(low, high)

    /** The chart must not twitch: a new high or low that still fits the drawn range leaves the scale alone. */
    @Test
    fun `a value inside the free room keeps the scale`() {
        val steady = SteadyRange()
        val first = steady.next("view", fit(100.0, 200.0))
        assertEquals(first, steady.next("view", fit(100.0, 203.0)))
        assertEquals(first, steady.next("view", fit(98.0, 203.0)))
    }

    /** A price that runs on must stay on screen, yet move the other candles in a few steps and not on every trade. */
    @Test
    fun `a running price refits the scale only a few times and never leaves it`() {
        val steady = SteadyRange()
        val seen = mutableSetOf(steady.next("view", fit(100.0, 200.0))!!)
        for (high in 201..300) {
            val range = steady.next("view", fit(100.0, high.toDouble()))!!
            assertTrue(high.toDouble() in range.min..range.max, "$high is outside $range")
            seen += range
        }
        assertTrue(seen.size <= 5, "${seen.size} scales")
    }

    /** Pans, zooms and new candles show another window, which is fitted exactly, without the room left over from before. */
    @Test
    fun `a new view is fitted exactly`() {
        val steady = SteadyRange()
        steady.next("view", fit(100.0, 200.0))
        steady.next("view", fit(100.0, 250.0))
        assertEquals(fit(120.0, 220.0), steady.next("next view", fit(120.0, 220.0)))
    }

    /** History loads in parts: only a tick of the newest candle may count as the same view, or the chart keeps empty margins. */
    @Test
    fun `only the newest candle may change within a view`() {
        fun candle(time: Long, close: Double) = ChartCandle(time, close, close, close, close)
        val candles = listOf(candle(1, 5.0), candle(2, 6.0), candle(3, 7.0))
        val range = TimeRange(0, 4)
        val view = scaleView(candles, range)
        assertEquals(view, scaleView(candles.dropLast(1) + candle(3, 9.0), range))
        assertNotEquals(view, scaleView(listOf(candle(0, 1.0)) + candles, range))
        assertNotEquals(view, scaleView(candles + candle(4, 7.0), range))
        assertNotEquals(view, scaleView(candles, TimeRange(1, 5)))
    }

    /** A corrected candle can take an extreme away; the rest must not stay squeezed into a part of the chart. */
    @Test
    fun `values that shrink a lot are fitted again`() {
        val steady = SteadyRange()
        steady.next("view", fit(100.0, 200.0))
        assertEquals(fit(100.0, 120.0), steady.next("view", fit(100.0, 120.0)))
        assertNull(steady.next("view", null))
    }

    /** The volume of the live candle grows all the time: its bar must never pass the top, nor shrink the others each time. */
    @Test
    fun `volume bars get room when the live one is the highest`() {
        val steady = SteadyScales()
        assertEquals(10.0, steady.volumeMax("view", 10.0))
        val raised = steady.volumeMax("view", 10.1)
        assertTrue(raised > 11.0)
        assertEquals(raised, steady.volumeMax("view", 11.0))
        assertEquals(0.0, steady.volumeMax("view", 0.0))
    }
}
