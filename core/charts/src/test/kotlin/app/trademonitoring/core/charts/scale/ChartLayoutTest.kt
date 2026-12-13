package app.trademonitoring.core.charts.scale

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val MIN = 60_000L

class ChartLayoutTest {
    @Test
    fun `without panes the main plot takes the whole height`() {
        val layout = ChartLayout(plotHeight = 500f, showVolume = false, paneCount = 0)
        assertEquals(500f, layout.mainHeight)
        assertEquals(500f, layout.priceHeight)
        assertNull(layout.paneAt(250f))
    }

    @Test
    fun `volume takes its share of the main plot, not of the panes`() {
        val layout = ChartLayout(plotHeight = 1_000f, showVolume = true, paneCount = 1)
        assertEquals(820f, layout.mainHeight, 0.01f)
        assertEquals(820f * (1 - VOLUME_SHARE), layout.priceHeight, 0.01f)
    }

    @Test
    fun `panes are stacked below the main plot and the gap is left at their top`() {
        val layout = ChartLayout(plotHeight = 1_000f, showVolume = false, paneCount = 2, paneGap = 10f)
        assertEquals(180f, layout.paneSlot, 0.01f)
        assertEquals(640f, layout.mainHeight, 0.01f)
        assertEquals(650f, layout.paneTop(0), 0.01f)
        assertEquals(830f, layout.paneTop(1), 0.01f)
        assertEquals(170f, layout.paneHeight, 0.01f)
        assertNull(layout.paneAt(600f))
        assertEquals(0, layout.paneAt(700f))
        assertEquals(1, layout.paneAt(1_000f))
    }

    @Test
    fun `many panes share at most half of the plot`() {
        val layout = ChartLayout(plotHeight = 1_000f, showVolume = false, paneCount = 4)
        assertEquals(125f, layout.paneSlot, 0.01f)
        assertEquals(500f, layout.mainHeight, 0.01f)
    }
}

class FitValuesTest {
    private val nan = Double.NaN

    @Test
    fun `fits only the finite values inside the indices`() {
        val values = doubleArrayOf(nan, 1.0, 5.0, 3.0, 100.0)
        val range = assertNotNull(fitValues(listOf(values), 0..3, padding = 0.0))
        assertEquals(PriceRange(1.0, 5.0), range)
    }

    @Test
    fun `combines series and keeps the included levels in view`() {
        val macd = doubleArrayOf(1.0, 2.0)
        val histogram = doubleArrayOf(0.5, 3.0)
        val range = assertNotNull(fitValues(listOf(macd, histogram), 0..1, padding = 0.0, include = listOf(-1.0)))
        assertEquals(PriceRange(-1.0, 3.0), range)
    }

    @Test
    fun `no finite value gives no range`() {
        assertNull(fitValues(listOf(doubleArrayOf(nan, nan)), 0..1))
        assertNull(fitValues(emptyList(), 0..1))
        assertNull(fitValues(listOf(doubleArrayOf(1.0)), IntRange.EMPTY))
    }

    @Test
    fun `indices past the end of a short series are ignored`() {
        val range = assertNotNull(fitValues(listOf(doubleArrayOf(2.0, 4.0)), 0..10, padding = 0.0))
        assertEquals(PriceRange(2.0, 4.0), range)
    }

    @Test
    fun `price fit includes the visible values of the overlay lines`() {
        val candles = (0 until 3).map { ChartCandle(it * MIN, 10.0, 12.0, 9.0, 11.0) }
        val ma = doubleArrayOf(nan, 15.0, 8.0)
        val range = assertNotNull(PriceRange.fit(candles, ChartType.Candles, padding = 0.0, lines = listOf(ma)))
        assertEquals(PriceRange(8.0, 15.0), range)
        val withoutLast = assertNotNull(PriceRange.fit(candles, ChartType.Candles, padding = 0.0, indices = 0..1, lines = listOf(ma)))
        assertEquals(PriceRange(9.0, 15.0), withoutLast)
    }
}
