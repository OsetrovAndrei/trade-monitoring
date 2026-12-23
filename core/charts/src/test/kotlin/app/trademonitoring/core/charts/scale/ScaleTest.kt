package app.trademonitoring.core.charts.scale

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MIN = 60_000L

private fun candle(i: Int, low: Double = 10.0, high: Double = 20.0, close: Double = 15.0) =
    ChartCandle(timeMs = i * MIN, open = 12.0, high = high, low = low, close = close)

class TimeRangeTest {
    @Test
    fun `empty range is rejected`() {
        assertFailsWith<IllegalArgumentException> { TimeRange(5, 5) }
    }

    @Test
    fun `pan moves both ends`() {
        assertEquals(TimeRange(150, 250), TimeRange(100, 200).panBy(50))
    }

    @Test
    fun `zoom in keeps the anchor at the same relative position`() {
        val zoomed = TimeRange(0, 1_000).zoomAround(2.0, anchorMs = 250, minWidthMs = 10, maxWidthMs = 10_000)
        assertEquals(500, zoomed.widthMs)
        assertEquals(125, zoomed.fromMs) // the anchor was at 25% and stays there
    }

    @Test
    fun `zoom is limited by the minimum and maximum width`() {
        val range = TimeRange(0, 1_000)
        assertEquals(100, range.zoomAround(1000.0, 500, 100, 5_000).widthMs)
        assertEquals(5_000, range.zoomAround(0.001, 500, 100, 5_000).widthMs)
    }

    @Test
    fun `shiftInto keeps the width and pulls the range back inside the bounds`() {
        assertEquals(TimeRange(900, 1_000), TimeRange(950, 1_050).shiftInto(0, 1_000))
        assertEquals(TimeRange(0, 100), TimeRange(-40, 60).shiftInto(0, 1_000))
        val inside = TimeRange(100, 200)
        assertEquals(inside, inside.shiftInto(0, 1_000))
    }

    @Test
    fun `shiftInto of a range wider than the bounds pins it to the start`() {
        assertEquals(TimeRange(0, 2_000), TimeRange(300, 2_300).shiftInto(0, 1_000))
    }
}

class ClampToDataTest {
    @Test
    fun `a tenth of the screen stays free after the newest candle`() {
        assertEquals(TimeRange(1_100, 2_100), TimeRange(5_000, 6_000).clampToData(0, 2_000))
    }

    @Test
    fun `half of the screen may be empty before the oldest candle`() {
        assertEquals(TimeRange(-500, 500), TimeRange(-4_000, -3_000).clampToData(0, 10_000))
    }

    @Test
    fun `short data stays at the right edge of a wide window`() {
        assertEquals(TimeRange(-890, 110), TimeRange(0, 1_000).clampToData(0, 10))
    }

    @Test
    fun `a range inside the limits is kept`() {
        val range = TimeRange(100, 1_100)
        assertEquals(range, range.clampToData(0, 2_000))
    }
}

class TimeScaleTest {
    @Test
    fun `time and x map both ways`() {
        val scale = TimeScale(TimeRange(1_000, 2_000), widthPx = 500f)
        assertEquals(0f, scale.xOf(1_000))
        assertEquals(250f, scale.xOf(1_500))
        assertEquals(500f, scale.xOf(2_000))
        assertEquals(1_500, scale.timeAt(250f))
        assertEquals(50f, scale.widthOf(100))
    }
}

class PriceScaleTest {
    @Test
    fun `fit pads the wicks of candles`() {
        val range = assertNotNull(PriceRange.fit(listOf(candle(0, low = 10.0, high = 20.0)), ChartType.Candles, 0.1))
        assertEquals(9.0, range.min, 1e-9)
        assertEquals(21.0, range.max, 1e-9)
    }

    @Test
    fun `fit uses closes for a line`() {
        val candles = listOf(candle(0, close = 14.0), candle(1, close = 18.0))
        val range = assertNotNull(PriceRange.fit(candles, ChartType.Line, padding = 0.0))
        assertEquals(14.0, range.min, 1e-9)
        assertEquals(18.0, range.max, 1e-9)
    }

    @Test
    fun `a flat series still gets a window`() {
        val flat = listOf(candle(0, low = 100.0, high = 100.0, close = 100.0))
        val range = assertNotNull(PriceRange.fit(flat, ChartType.Candles))
        assertTrue(range.min < 100.0 && range.max > 100.0)
    }

    @Test
    fun `fit looks only at the given indices`() {
        val candles = listOf(candle(0, low = 1.0, high = 100.0), candle(1, low = 10.0, high = 20.0), candle(2, low = 5.0, high = 500.0))
        val range = assertNotNull(PriceRange.fit(candles, ChartType.Candles, padding = 0.0, indices = 1..1))
        assertEquals(10.0, range.min, 1e-9)
        assertEquals(20.0, range.max, 1e-9)
        assertNull(PriceRange.fit(candles, ChartType.Candles, indices = IntRange.EMPTY))
    }

    @Test
    fun `no candles means no range`() {
        assertNull(PriceRange.fit(emptyList(), ChartType.Candles))
    }

    @Test
    fun `price and y map both ways with the high at the top`() {
        val scale = PriceScale(PriceRange(0.0, 100.0), heightPx = 200f)
        assertEquals(0f, scale.yOf(100.0))
        assertEquals(200f, scale.yOf(0.0))
        assertEquals(100f, scale.yOf(50.0))
        assertEquals(25.0, scale.priceAt(150f), 1e-9)
    }
}

class SeriesTest {
    private val series = (0 until 10).map { candle(it) }

    @Test
    fun `visible indices cover the range and the margin`() {
        assertEquals(3..5, series.visibleIndices(TimeRange(3 * MIN, 5 * MIN)))
        assertEquals(2..6, series.visibleIndices(TimeRange(3 * MIN, 5 * MIN), marginMs = MIN))
        assertEquals(0..9, series.visibleIndices(TimeRange(-100 * MIN, 100 * MIN)))
    }

    @Test
    fun `visible indices of a range outside the data are empty`() {
        assertTrue(series.visibleIndices(TimeRange(50 * MIN, 60 * MIN)).isEmpty())
        assertTrue(series.visibleIndices(TimeRange(-60 * MIN, -50 * MIN)).isEmpty())
        assertTrue(emptyList<ChartCandle>().visibleIndices(TimeRange(0, 10)).isEmpty())
    }

    @Test
    fun `nearest index picks the closest candle`() {
        assertEquals(3, series.nearestIndex(3 * MIN + 10_000))
        assertEquals(4, series.nearestIndex(3 * MIN + 40_000))
        assertEquals(0, series.nearestIndex(-5 * MIN))
        assertEquals(9, series.nearestIndex(99 * MIN))
        assertEquals(-1, emptyList<ChartCandle>().nearestIndex(0))
    }

    @Test
    fun `default range shows the last candles and some room on the right`() {
        val range = assertNotNull(series.defaultRange(MIN, visibleCount = 4, rightPaddingBars = 2))
        assertEquals(TimeRange(6 * MIN, 11 * MIN), range)
        assertNull(emptyList<ChartCandle>().defaultRange(MIN))
    }
}

class TicksTest {
    @Test
    fun `price ticks are round and inside the range`() {
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0, 80.0, 100.0), niceTicks(PriceRange(0.0, 100.0), 6))
        assertEquals(listOf(10.0, 12.0, 14.0, 16.0), niceTicks(PriceRange(9.5, 16.5), 5))
    }

    @Test
    fun `price ticks of small prices have no rounding noise`() {
        val ticks = niceTicks(PriceRange(0.0001, 0.0004), 3)
        assertEquals(listOf(0.0001, 0.0002, 0.0003, 0.0004), ticks)
    }

    @Test
    fun `price ticks do not exceed the requested count by much`() {
        val ticks = niceTicks(PriceRange(63_412.0, 64_890.0), 5)
        assertTrue(ticks.size in 1..6, "$ticks")
        assertTrue(ticks.all { it in 63_412.0..64_890.0 })
    }

    @Test
    fun `time ticks are aligned to the step`() {
        val ticks = timeTicks(TimeRange(0, 2 * 3_600_000L), maxCount = 4)
        assertEquals(listOf(0L, 1_800_000L, 3_600_000L, 5_400_000L, 7_200_000L), ticks)
    }

    @Test
    fun `time ticks align to the viewer's midnight, not to UTC`() {
        val day = 86_400_000L
        val kyiv = 2 * 3_600_000L // UTC+2: local midnight is 22:00 UTC the day before
        val ticks = timeTicks(TimeRange(10 * day, 14 * day), maxCount = 4, offsetMs = kyiv)
        assertEquals(listOf(11 * day - kyiv, 12 * day - kyiv, 13 * day - kyiv, 14 * day - kyiv), ticks)
    }

    @Test
    fun `time ticks of a huge range fall back to the largest step`() {
        val ticks = timeTicks(TimeRange(0, 10 * 365 * 86_400_000L), maxCount = 2)
        assertTrue(ticks.size > 2)
        assertTrue(ticks.zipWithNext().all { (a, b) -> b - a == 2_592_000_000L })
    }
}
