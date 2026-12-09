package app.trademonitoring.core.data

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeMarketApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

    private fun TestScope.repo(maxCached: Int = 2_000) = RoomCandleRepository(
        InMemoryCandleDao(), api, SingleAppDispatchers(StandardTestDispatcher(testScheduler)), maxCached,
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
        val more = repo.loadOlder(btc, Timeframe.M1)

        assertEquals(1_700_000_000_000, api.candleRequests.last().beforeMs)
        assertEquals(false, more.getOrNull()) // the fixture's last page has no nextBeforeMs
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
