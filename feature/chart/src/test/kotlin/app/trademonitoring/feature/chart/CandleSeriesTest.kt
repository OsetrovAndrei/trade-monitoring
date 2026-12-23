package app.trademonitoring.feature.chart

import app.trademonitoring.contract.Tick
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CandleSeriesTest {
    private fun CandleSeries.times() = snapshot().map { it.timeMs / MINUTE }

    @Test
    fun `history and pages merge by open time, in order`() {
        val series = CandleSeries(MINUTE)
        series.addAll(candles(5L..9L))
        series.addAll(candles(1L..6L)) // an older page overlapping the history
        assertEquals((1L..9L).toList(), series.times())
        assertEquals(MINUTE, series.oldestTimeMs)
    }

    @Test
    fun `a candle seen once stays when the history window moves on`() {
        val series = CandleSeries(MINUTE)
        series.addAll(candles(1L..5L))
        series.addAll(candles(3L..7L)) // the cache dropped 1 and 2
        assertEquals((1L..7L).toList(), series.times())
    }

    @Test
    fun `the forming candle replaces its cached version and moves on with the next one`() {
        val series = CandleSeries(MINUTE)
        series.addAll(candles(1L..3L) + candle(4, close = 1.0, closed = false))
        series.addLive(candle(4, close = 2.0, closed = false))
        assertEquals(2.0, series.snapshot().last().close)

        series.addLive(candle(5, close = 3.0, closed = false)) // the close of 4 never came
        assertEquals((1L..5L).toList(), series.times())
        assertEquals(2.0, series.snapshot()[3].close) // its last forming version is kept
    }

    @Test
    fun `a closed live candle joins the history`() {
        val series = CandleSeries(MINUTE)
        series.addLive(candle(1, close = 1.0, closed = false))
        series.addLive(candle(1, close = 1.5, closed = true))
        series.addLive(candle(2, close = 2.0, closed = false))
        assertEquals(listOf(1.5, 2.0), series.snapshot().map { it.close })
    }

    @Test
    fun `a late open update of an older candle is ignored`() {
        val series = CandleSeries(MINUTE)
        series.addLive(candle(5, close = 5.0, closed = false))
        series.addLive(candle(4, close = 9.0, closed = false))
        assertEquals(listOf(5L), series.times())
    }

    @Test
    fun `history newer than the forming candle drops it`() {
        val series = CandleSeries(MINUTE)
        series.addLive(candle(3, close = 1.0, closed = false))
        series.addAll(candles(3L..4L))
        assertEquals(listOf(3L, 4L), series.times())
        assertEquals(103.0, series.snapshot().first().close)
    }

    @Test
    fun `empty series`() {
        val series = CandleSeries(MINUTE)
        assertTrue(series.isEmpty)
        assertNull(series.oldestTimeMs)
        assertTrue(series.snapshot().isEmpty())
    }

    @Test
    fun `revision grows only when something before the newest candle changes`() {
        val series = CandleSeries(MINUTE)
        series.addAll(candles(5L..9L))
        val start = series.revision
        series.addAll(candles(8L..10L)) // the same candles again, and one appended
        series.addLive(candle(11, closed = false))
        assertEquals(start, series.revision)

        series.addAll(listOf(candle(6, close = 500.0))) // a corrected earlier candle
        assertEquals(start + 1, series.revision)
        series.addAll(candles(1L..4L)) // a prepended page
        assertTrue(series.revision > start + 1)
    }

    @Test
    fun `the newest time includes the forming candle`() {
        val series = CandleSeries(MINUTE)
        assertNull(series.newestTimeMs)
        series.addAll(candles(2L..4L))
        series.addLive(candle(5, closed = false))
        assertEquals(5 * MINUTE, series.newestTimeMs)
    }

    @Test
    fun `asks for older candles until one is 24 h back`() {
        val series = CandleSeries(MINUTE)
        assertNull(series.missingDayReferenceBeforeMs(MINUTE))
        series.addAll(candles(1_000L..1_499L))
        assertEquals(1_000 * MINUTE, series.missingDayReferenceBeforeMs(MINUTE))
        series.addAll(candles(0L..39L)) // reaches back far enough, but with a hole at the reference
        assertEquals(1_000 * MINUTE, series.missingDayReferenceBeforeMs(MINUTE))
        series.addAll(candles(40L..999L))
        assertNull(series.missingDayReferenceBeforeMs(MINUTE))
    }

    private fun trade(timeMs: Long, price: Double) = Tick(BTC, price, 1.0, timeMs)

    /** Trades move the price between the server's candles; the volume stays the server's. */
    @Test
    fun `a trade moves the forming candle`() {
        val series = CandleSeries(MINUTE)
        series.addLive(candle(5, close = 100.0, closed = false))
        series.addTrade(trade(5 * MINUTE + 10_000, 120.0))
        series.addTrade(trade(5 * MINUTE + 9_000, 90.0)) // late: widens the range only
        val last = series.snapshot().last()
        assertEquals(listOf(120.0, 120.0, 90.0, 10.0), listOf(last.close, last.high, last.low, last.volume))

        series.addLive(candle(5, close = 110.0, closed = false)) // the server's candle wins
        assertEquals(110.0, series.snapshot().last().close)
    }

    /** The first trade of a new minute must show at once, and the late closed version of the previous one must fit in. */
    @Test
    fun `a trade starts the candle after the live one`() {
        val series = CandleSeries(MINUTE)
        series.addLive(candle(5, close = 100.0, closed = false))
        series.addTrade(trade(6 * MINUTE + 50, 101.0))
        assertEquals(listOf(5L, 6L), series.times())
        assertEquals(101.0, series.snapshot().last().open)

        series.addLive(candle(5, close = 100.5, closed = true))
        assertEquals(listOf(100.5, 101.0), series.snapshot().map { it.close })
    }

    /** From history alone the open of the current candle is unknown, and a jump would hide the missing candles. */
    @Test
    fun `a trade without a live candle or after a gap waits for the server`() {
        val series = CandleSeries(MINUTE)
        series.addAll(candles(1L..4L))
        series.addTrade(trade(5 * MINUTE, 1.0))
        assertEquals((1L..4L).toList(), series.times())

        series.addLive(candle(5, closed = true))
        series.addTrade(trade(5 * MINUTE + 1, 1.0)) // its candle is closed
        series.addTrade(trade(7 * MINUTE, 1.0))
        assertEquals((1L..5L).toList(), series.times())
        assertEquals(105.0, series.snapshot().last().close)
    }
}
