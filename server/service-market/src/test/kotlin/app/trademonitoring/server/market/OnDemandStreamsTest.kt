package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.StreamStatusRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private class FakeAdapter(
    override val onDemand: Boolean = true,
    private val history: (Timeframe) -> List<Candle> = { emptyList() },
) : ExchangeAdapter {
    override val exchange = "FAKE"
    override val status = StreamStatusRegistry()
    val running = mutableListOf<String>()

    override fun trades(tickers: Collection<String>): Flow<Tick> = flow {
        running += tickers
        try {
            awaitCancellation()
        } finally {
            running -= tickers.toSet()
        }
    }

    override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int) = history(timeframe)
}

private val BTC = Symbol("FAKE:BTC")
private val ATOM = Symbol("FAKE:ATOM")
private val DOT = Symbol("FAKE:DOT")

@OptIn(ExperimentalCoroutinesApi::class)
class OnDemandStreamsTest {
    @Test
    fun `a watched ticker streams once, lingers and then stops`() = runTest {
        val adapter = FakeAdapter()
        val stopped = mutableListOf<Symbol>()
        val streams = OnDemandStreams(backgroundScope, listOf(ExchangeFeed(adapter, listOf("BTC"))), {}, onStop = { stopped += it }, linger = 10.minutes, startInterval = Duration.ZERO)

        streams.acquire(listOf(BTC, ATOM))
        streams.acquire(listOf(ATOM))
        runCurrent()
        assertEquals(listOf("ATOM"), adapter.running) // BTC is in the configured feed already

        streams.release(listOf(ATOM))
        streams.release(listOf(ATOM))
        advanceTimeBy(5.minutes)
        streams.acquire(listOf(ATOM)) // back in time: the same stream goes on
        advanceTimeBy(20.minutes)
        assertEquals(listOf("ATOM"), adapter.running)

        streams.release(listOf(ATOM))
        advanceTimeBy(11.minutes)
        assertEquals(emptyList(), adapter.running)
        assertEquals(ATOM, stopped.last())
    }

    @Test
    fun `the cap drops an unwatched stream first and a venue with one connection gets none`() = runTest {
        val adapter = FakeAdapter()
        val streams = OnDemandStreams(backgroundScope, listOf(ExchangeFeed(adapter, emptyList())), {}, maxPerExchange = 1, startInterval = Duration.ZERO)

        streams.acquire(listOf(ATOM))
        streams.acquire(listOf(DOT))
        runCurrent()
        assertEquals(listOf("ATOM"), adapter.running)
        // DOT waits for a place and gets it once ATOM's stream is dropped.
        streams.release(listOf(ATOM, DOT))
        streams.acquire(listOf(DOT))
        runCurrent()
        assertEquals(listOf("DOT"), adapter.running)

        val single = FakeAdapter(onDemand = false)
        OnDemandStreams(backgroundScope, listOf(ExchangeFeed(single, emptyList())), {}).acquire(listOf(ATOM))
        runCurrent()
        assertEquals(emptyList(), single.running)
    }

    private val minute = 60_000L
    private fun candle(tf: Timeframe, openTimeMs: Long, open: Double, high: Double, low: Double, close: Double) =
        Candle(ATOM, tf, openTimeMs, open, high, low, close, 1.0, closed = true)

    @Test
    fun `seeded candles continue with live trades and close as partial`() {
        val aggregator = CandleAggregator(listOf(Timeframe.M5, Timeframe.H1))
        aggregator.seed(
            ATOM,
            listOf(candle(Timeframe.M15, 0, 10.0, 12.0, 9.0, 11.0), candle(Timeframe.M1, 15 * minute, 11.0, 15.0, 11.0, 14.0)),
            nowMs = 16 * minute,
        )
        aggregator.onTick(Tick(ATOM, 8.0, 2.0, 16 * minute))

        val byTimeframe = aggregator.drainUpdated().associateBy { it.timeframe }
        assertEquals(candle(Timeframe.H1, 0, 10.0, 15.0, 8.0, 8.0).copy(volume = 4.0, closed = false), byTimeframe[Timeframe.H1])
        assertEquals(11.0, byTimeframe.getValue(Timeframe.M5).open)

        val closed = aggregator.closeExpired(60 * minute)
        assertEquals(listOf(true, true), closed.map { aggregator.consumePartial(it) })
        // The next candle of a series is complete.
        aggregator.onTick(Tick(ATOM, 8.0, 1.0, 61 * minute))
        assertEquals(listOf(false, false), aggregator.closeExpired(120 * minute).map { aggregator.consumePartial(it) })
    }

    @Test
    fun `a stream that connects after the seeded candle closed leaves the next one partial`() {
        val aggregator = CandleAggregator(listOf(Timeframe.M5))
        aggregator.seed(ATOM, listOf(candle(Timeframe.M1, 0, 1.0, 2.0, 1.0, 2.0)), nowMs = 2 * minute)
        assertEquals(listOf(true), aggregator.closeExpired(5 * minute).map { aggregator.consumePartial(it) })

        aggregator.onTick(Tick(ATOM, 3.0, 1.0, 7 * minute))
        assertEquals(listOf(true), aggregator.closeExpired(10 * minute).map { aggregator.consumePartial(it) })
    }

    @Test
    fun `another spelling of a ticker starts no second stream`() = runTest {
        val adapter = FakeAdapter()
        OnDemandStreams(backgroundScope, listOf(ExchangeFeed(adapter, listOf("BTC"))), {}).acquire(listOf(Symbol("FAKE:btc")))
        runCurrent()
        assertEquals(emptyList(), adapter.running)
    }

    @Test
    fun `a partial candle is replaced by the venue's or dropped`() = runTest {
        val partial = candle(Timeframe.M1, minute, 2.0, 2.0, 2.0, 2.0)
        val full = partial.copy(high = 5.0)

        assertEquals(full, venueCandle(FakeAdapter(history = { listOf(full) }), partial))
        assertEquals(partial, venueCandle(null, partial))
        assertNull(venueCandle(FakeAdapter(history = { error("down") }), partial))
        assertNull(venueCandle(FakeAdapter(), partial))
    }

    @Test
    fun `a forgotten symbol publishes no cut off candle`() {
        val aggregator = CandleAggregator(listOf(Timeframe.M1))
        aggregator.onTick(Tick(ATOM, 8.0, 1.0, 0))
        aggregator.forget(ATOM)
        assertEquals(emptyList(), aggregator.closeExpired(10 * minute))
    }
}
