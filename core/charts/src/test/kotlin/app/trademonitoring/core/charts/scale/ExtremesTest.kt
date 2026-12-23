package app.trademonitoring.core.charts.scale

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExtremesTest {
    private val candles = listOf(
        ChartCandle(0, 10.0, 15.0, 9.0, 11.0),
        ChartCandle(1, 11.0, 13.0, 7.0, 12.0),
        ChartCandle(2, 12.0, 14.0, 10.0, 13.0),
    )

    @Test
    fun `candles and bars take the wicks`() {
        assertEquals(PriceExtremes(15.0, 7.0), priceExtremes(candles, ChartType.Candles, candles.indices))
        assertEquals(PriceExtremes(15.0, 7.0), priceExtremes(candles, ChartType.Bars, candles.indices))
    }

    @Test
    fun `line and area take the closes`() {
        assertEquals(PriceExtremes(13.0, 11.0), priceExtremes(candles, ChartType.Line, candles.indices))
        assertEquals(PriceExtremes(13.0, 11.0), priceExtremes(candles, ChartType.Area, candles.indices))
    }

    @Test
    fun `only the given candles count`() {
        assertEquals(PriceExtremes(14.0, 7.0), priceExtremes(candles, ChartType.Candles, 1..2))
        assertNull(priceExtremes(candles, ChartType.Candles, IntRange.EMPTY))
    }

    @Test
    fun `labels sit at their levels`() {
        assertEquals(15f to 75f, extremeLabelTops(highY = 20f, lowY = 80f, labelHeight = 10f, height = 100f))
    }

    @Test
    fun `labels stay inside the price plot`() {
        assertEquals(0f to 90f, extremeLabelTops(highY = -30f, lowY = 130f, labelHeight = 10f, height = 100f))
    }

    @Test
    fun `close labels move apart, the max above`() {
        assertEquals(40f to 50f, extremeLabelTops(highY = 50f, lowY = 50f, labelHeight = 10f, height = 100f))
        assertEquals(80f to 90f, extremeLabelTops(highY = 98f, lowY = 99f, labelHeight = 10f, height = 100f))
        assertEquals(0f to 10f, extremeLabelTops(highY = 1f, lowY = 2f, labelHeight = 10f, height = 100f))
    }
}
