package app.trademonitoring.core.data

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.ConnectionState
import app.trademonitoring.core.testing.FakeLiveMarket
import app.trademonitoring.core.testing.FakeMarketApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RoomCandleRepositoryTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private val api = FakeMarketApi()
    private val live = FakeLiveMarket()

    private fun TestScope.repo(maxCached: Int = 2_000) = RoomCandleRepository(
        InMemoryCandleDao(), api, live, SingleAppDispatchers(StandardTestDispatcher(testScheduler)), maxCached,
    )

    private fun candle(openTimeMs: Long, close: Double = 1.0, closed: Boolean = true) =
        Candle(btc, Timeframe.M1, openTimeMs, 1.0, 2.0, 0.5, close, 3.0, closed)

    @Test
    fun `refresh stores the newest page and observe returns it oldest first`() = runTest {
        val repo = repo()
        assertTrue(repo.refresh(btc, Timeframe.M1) is Result.Success)
        val cached = repo.observe(btc, Timeframe.M1).first()
        assertEquals(listOf(1_700_000_000_000, 1_700_000_060_000), cached.map { it.openTimeMs })
    }

    @Test
    fun `loadOlder asks for the page before the oldest cached candle and reports the end of history`() = runTest {
        val repo = repo()
        repo.refresh(btc, Timeframe.M1)
        val page = repo.loadOlder(btc, Timeframe.M1).getOrNull()

        assertEquals(1_700_000_000_000, api.candleRequests.last().beforeMs)
        assertEquals(false, page?.hasMore) // the fixture's last page has no nextBeforeMs
        assertTrue(page!!.candles.isNotEmpty())
    }

    @Test
    fun `a page covers a day where the server allows it`() = runTest {
        val repo = repo()
        repo.refresh(btc, Timeframe.M1)
        repo.refresh(btc, Timeframe.M5)
        repo.loadOlder(btc, Timeframe.H1, beforeMs = 42_000)
        assertEquals(listOf<Int?>(1_000, 290, 100), api.candleRequests.map { it.limit })
    }

    @Test
    fun `loadOlder before a given time asks for that page, whatever the cache holds`() = runTest {
        val repo = repo()
        repo.refresh(btc, Timeframe.M1)
        repo.loadOlder(btc, Timeframe.M1, beforeMs = 42_000)
        assertEquals(42_000, api.candleRequests.last().beforeMs)
    }

    @Test
    fun `live passes every update on and caches only closed candles`() = runTest {
        val repo = repo()
        val received = mutableListOf<Candle>()
        val job = launch { repo.live(btc, Timeframe.M1).collect { received += it } }
        runCurrent()
        live.send(candle(60_000, close = 1.0, closed = false))
        runCurrent()
        assertTrue(repo.observe(btc, Timeframe.M1).first().isEmpty()) // the forming candle is not written
        live.send(candle(60_000, close = 1.2, closed = true))
        runCurrent()
        assertEquals(listOf(1.0, 1.2), received.map { it.close })
        assertEquals(1.2, repo.observe(btc, Timeframe.M1).first().single().close)
        job.cancel()
    }

    /** The chart moves its price by these trades and reloads by this flag, so both must follow the socket. */
    @Test
    fun `trades and the connection state come from the live market`() = runTest {
        val repo = repo()
        val trades = mutableListOf<Tick>()
        val connected = mutableListOf<Boolean>()
        val jobs = listOf(launch { repo.trades(btc).collect { trades += it } }, launch { repo.connected.collect { connected += it } })
        runCurrent()
        val trade = Tick(btc, 5.0, 1.0, 60_000)
        live.send(trade)
        live.send(trade.copy(symbol = Symbol("BINANCE:ETHUSDT")))
        for (state in listOf(ConnectionState.DISCONNECTED, ConnectionState.CONNECTING, ConnectionState.CONNECTED)) {
            live.state.value = state
            runCurrent()
        }
        assertEquals(listOf(trade), trades)
        assertEquals(listOf(true, false, true), connected)
        jobs.forEach { it.cancel() }
    }

    @Test
    fun `a live update overwrites the open candle`() = runTest {
        val repo = repo()
        repo.applyLive(candle(1_000, close = 1.0, closed = false))
        repo.applyLive(candle(1_000, close = 1.5, closed = true))
        val cached = repo.observe(btc, Timeframe.M1).first()
        assertEquals(1, cached.size)
        assertEquals(1.5, cached.single().close)
        assertTrue(cached.single().closed)
    }

    @Test
    fun `the cache keeps only the newest candles`() = runTest {
        val repo = repo(maxCached = 3)
        (1..6L).forEach { repo.applyLive(candle(it * 60_000)) }
        assertEquals(listOf(4L, 5L, 6L).map { it * 60_000 }, repo.observe(btc, Timeframe.M1).first().map { it.openTimeMs })
    }

    @Test
    fun `a failing server leaves the cache alone and returns the error`() = runTest {
        val repo = repo()
        repo.applyLive(candle(1_000))
        api.failure = java.io.IOException("offline")
        assertIs<Result.Failure>(repo.refresh(btc, Timeframe.M1))
        assertEquals(1, repo.observe(btc, Timeframe.M1).first().size)
    }
}
