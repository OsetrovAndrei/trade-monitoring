package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CandleAggregatorTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private val minute = 60_000L
    private fun tick(price: Double, size: Double, timeMs: Long) = Tick(btc, price, size, timeMs)

    @Test
    fun `builds OHLCV within one bucket and closes it on the next bucket`() {
        val agg = CandleAggregator(listOf(Timeframe.M1))
        assertTrue(agg.onTick(tick(100.0, 1.0, 10 * minute + 1_000)).isEmpty())
        agg.onTick(tick(105.0, 2.0, 10 * minute + 2_000))
        agg.onTick(tick(95.0, 1.0, 10 * minute + 3_000))
        agg.onTick(tick(101.0, 0.5, 10 * minute + 59_000))

        val closed = agg.onTick(tick(102.0, 1.0, 11 * minute + 5))

        assertEquals(
            listOf(Candle(btc, Timeframe.M1, 10 * minute, 100.0, 105.0, 95.0, 101.0, 4.5, closed = true)),
            closed,
        )
        assertEquals(listOf(Candle(btc, Timeframe.M1, 11 * minute, 102.0, 102.0, 102.0, 102.0, 1.0, closed = false)), agg.drainUpdated())
    }

    @Test
    fun `out of order tick in the same bucket updates range but not close`() {
        val agg = CandleAggregator(listOf(Timeframe.M1))
        agg.onTick(tick(100.0, 1.0, 30_000))
        agg.onTick(tick(90.0, 1.0, 10_000))
        val c = agg.drainUpdated().single()
        assertEquals(90.0, c.low)
        assertEquals(100.0, c.close)
        assertEquals(2.0, c.volume)
    }

    @Test
    fun `drain returns each changed candle once`() {
        val agg = CandleAggregator(listOf(Timeframe.M1, Timeframe.H1))
        repeat(5) { agg.onTick(tick(100.0 + it, 1.0, 1_000L + it)) }
        assertEquals(2, agg.drainUpdated().size)
        assertTrue(agg.drainUpdated().isEmpty())
    }

    @Test
    fun `closeExpired closes quiet candles and later ticks for them are ignored`() {
        val agg = CandleAggregator(listOf(Timeframe.M1))
        agg.onTick(tick(100.0, 1.0, 5_000))
        assertTrue(agg.closeExpired(59_999).isEmpty())

        val closed = agg.closeExpired(60_000).single()
        assertEquals(true, closed.closed)
        assertEquals(0L, closed.openTimeMs)

        agg.onTick(tick(50.0, 1.0, 30_000)) // late tick for the closed minute
        assertTrue(agg.drainUpdated().isEmpty())
        assertTrue(agg.closeExpired(10 * minute).isEmpty())
    }

    @Test
    fun `daily bucket is aligned to UTC midnight`() {
        val day = 86_400_000L
        assertEquals(20_000 * day, Timeframe.D1.bucketStart(20_000 * day + 12_345_678))
        assertEquals(Timeframe.H4, Timeframe.fromCode("4h"))
    }

    /** The gateway sends this candle to a new subscriber: it must be the live one, and none once it has closed. */
    @Test
    fun `forming returns the open candle until it closes`() {
        val agg = CandleAggregator(listOf(Timeframe.M1))
        assertEquals(null, agg.forming(btc, Timeframe.M1))
        agg.onTick(tick(100.0, 1.0, 5_000))
        agg.onTick(tick(101.0, 1.0, 6_000))
        agg.drainUpdated()
        assertEquals(101.0, agg.forming(btc, Timeframe.M1)?.close)
        agg.closeExpired(60_000)
        assertEquals(null, agg.forming(btc, Timeframe.M1))
    }
}
