package app.trademonitoring.feature.chart

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.data.CandlePage
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.ui.ChartMarker
import app.trademonitoring.core.ui.ChartOverlay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChartSlotEngineTest {
    private val repo = FakeCandleRepository()
    private val key = MutableStateFlow<SlotKey?>(SlotKey(BTC, Timeframe.M1))
    private val type = MutableStateFlow(ChartType.Candles)
    private val indicators = MutableStateFlow<Set<ChartIndicator>>(emptySet())
    private val older = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** [dayPages] is 0 by default, so the pages a test queues go to the scroll-back it drives. */
    private fun TestScope.engine(overlays: Set<ChartOverlay> = emptySet(), dayPages: Int = 0) =
        ChartSlotEngine(repo, overlays, SingleAppDispatchers(StandardTestDispatcher(testScheduler)), dayPages)
            .state(key, type, indicators, older, retries)

    /** Skips states until one matches: the engine may emit intermediate states while its sources start. */
    private suspend fun ReceiveTurbine<ChartSlotUiState>.awaitUntil(predicate: (ChartSlotUiState) -> Boolean): ChartSlotUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    @Test
    fun `shows the cache, refreshes from the server and follows the live candle`() = runTest {
        repo.cache.value = candles(1L..3L)
        repo.serverPage = candles(3L..5L)
        engine().test {
            val loaded = awaitUntil { it.candles.size == 5 }
            assertEquals(BTC, loaded.symbol)
            assertEquals(listOf(BTC to Timeframe.M1), repo.refreshCalls)
            assertFalse(loaded.loading)
            assertEquals(105.0, loaded.lastPrice)

            repo.sendLive(candle(6, close = 200.0, closed = false))
            val live = awaitUntil { it.candles.size == 6 }
            assertEquals(200.0, live.lastPrice)

            repo.sendLive(candle(6, close = 210.0, closed = false))
            assertEquals(210.0, awaitUntil { it.lastPrice == 210.0 }.candles.last().close)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `scroll-back asks for the page before the oldest candle and stops at the start of history`() = runTest {
        repo.cache.value = candles(10L..20L)
        repo.olderPages += Result.Success(CandlePage(candles(5L..9L), hasMore = false))
        engine().test {
            awaitUntil { it.candles.size == 11 }
            older.emit(Unit)
            val state = awaitUntil { it.candles.size == 16 }
            assertEquals(listOf<Long?>(10 * MINUTE), repo.olderRequests)
            assertFalse(state.hasMoreHistory)
            assertFalse(state.loadingOlder)

            older.emit(Unit) // nothing more to load
            testScheduler.advanceUntilIdle()
            assertEquals(1, repo.olderRequests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed scroll-back waits before it can be asked again`() = runTest {
        repo.cache.value = candles(10L..20L)
        repo.olderPages += Result.Failure(java.io.IOException("offline"))
        repo.olderPages += Result.Success(CandlePage(candles(8L..9L), hasMore = true))
        engine().test {
            awaitUntil { it.candles.size == 11 }
            older.emit(Unit)
            val failed = awaitUntil { it.offline }
            assertFalse(failed.hasMoreHistory) // the chart must not ask again right away

            older.emit(Unit) // ignored while blocked
            testScheduler.advanceTimeBy(1_000)
            assertEquals(1, repo.olderRequests.size)

            assertTrue(awaitUntil { it.hasMoreHistory }.offline) // the block is lifted, still marked offline
            older.emit(Unit)
            val state = awaitUntil { it.candles.size == 13 }
            assertTrue(state.hasMoreHistory)
            assertFalse(state.offline)
            assertEquals(2, repo.olderRequests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `retry lifts the block of a failed scroll-back`() = runTest {
        repo.cache.value = candles(10L..20L)
        repo.olderPages += Result.Failure(java.io.IOException("offline"))
        engine().test {
            awaitUntil { it.candles.size == 11 }
            older.emit(Unit)
            awaitUntil { it.offline && !it.hasMoreHistory }
            retries.emit(Unit)
            awaitUntil { it.hasMoreHistory }
            older.emit(Unit)
            awaitUntil { !it.hasMoreHistory } // the default empty page ends the history
            assertEquals(2, repo.olderRequests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a live candle after a gap refreshes the newest page`() = runTest {
        repo.cache.value = candles(1L..5L)
        engine().test {
            awaitUntil { it.candles.size == 5 && !it.loading }
            testScheduler.advanceUntilIdle()
            assertEquals(1, repo.refreshCalls.size)

            repo.sendLive(candle(6, closed = false)) // right after the newest: no refresh
            awaitUntil { it.candles.size == 6 }
            testScheduler.advanceUntilIdle()
            assertEquals(1, repo.refreshCalls.size)

            // The socket was down for minutes 7..9; the server has them.
            repo.serverPage = candles(6L..9L)
            repo.sendLive(candle(10, closed = false))
            val filled = awaitUntil { it.candles.size == 10 }
            assertEquals(2, repo.refreshCalls.size)
            assertEquals((1L..10L).map { it * MINUTE }, filled.candles.map { it.timeMs })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The price must follow the trades, not wait for the server's candle; a burst arrives as one update. */
    @Test
    fun `trades move the last price between candle updates`() = runTest {
        repo.cache.value = candles(1L..5L)
        engine().test {
            awaitUntil { it.candles.size == 5 && !it.loading }
            repo.sendLive(candle(6, close = 200.0, closed = false))
            awaitUntil { it.lastPrice == 200.0 }

            repo.sendTrade(Tick(BTC, 201.0, 1.0, 6 * MINUTE + 1_000))
            awaitUntil { it.lastPrice == 201.0 }
            repo.sendTrade(Tick(BTC, 202.0, 1.0, 6 * MINUTE + 1_010))
            repo.sendTrade(Tick(BTC, 203.0, 1.0, 6 * MINUTE + 1_020))
            assertEquals(203.0, awaitItem().lastPrice) // both at once
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A quiet instrument gets no live candle after the reconnect, and must not stay offline until it trades. */
    @Test
    fun `a connection that comes up refreshes a series that failed to load`() = runTest {
        repo.cache.value = candles(1L..3L)
        repo.connected.value = false
        repo.refreshResult = Result.Failure(java.io.IOException("offline"))
        engine().test {
            awaitUntil { it.offline }
            repo.refreshResult = Result.Success(Unit)
            repo.serverPage = candles(4L..6L)
            repo.connected.value = true
            assertEquals(6, awaitUntil { !it.offline && it.candles.size == 6 }.candles.size)
            assertEquals(2, repo.refreshCalls.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The candles closed while the connection was down come only with a refresh; the first connection needs none. */
    @Test
    fun `a connection that comes back refreshes the newest page`() = runTest {
        repo.cache.value = candles(1L..3L)
        engine().test {
            awaitUntil { it.candles.size == 3 && !it.loading }
            testScheduler.advanceUntilIdle()
            assertEquals(1, repo.refreshCalls.size)

            repo.connected.value = false
            testScheduler.advanceUntilIdle()
            repo.serverPage = candles(4L..5L)
            repo.connected.value = true
            awaitUntil { it.candles.size == 5 }
            assertEquals(2, repo.refreshCalls.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failing cache marks the series offline and starts again`() = runTest {
        repo.cache.value = candles(1L..3L)
        repo.observeFailures = 1
        engine().test {
            val state = awaitUntil { it.candles.size == 3 }
            assertFalse(state.offline)
            assertEquals(2, repo.observeCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a series shorter than a day loads older pages on its own`() = runTest {
        repo.cache.value = candles(1_000L..1_499L)
        repo.olderPages += Result.Success(CandlePage(candles(500L..999L), hasMore = true))
        repo.olderPages += Result.Success(CandlePage(candles(0L..499L), hasMore = true))
        engine(dayPages = 3).test {
            val state = awaitUntil { it.candles.size == 1_500 && !it.loadingOlder }
            assertEquals(listOf<Long?>(1_000 * MINUTE, 500 * MINUTE), repo.olderRequests)
            assertNotNull(state.changePercent) // 1500 minutes reach back past 24 h
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a hole 24 h back is filled from the newest run`() = runTest {
        repo.cache.value = candles(0L..99L) + candles(2_000L..2_499L)
        repo.olderPages += Result.Success(CandlePage(candles(1_000L..1_999L), hasMore = true))
        engine(dayPages = 3).test {
            val state = awaitUntil { it.candles.size == 1_600 && !it.loadingOlder }
            assertEquals(listOf<Long?>(2_000 * MINUTE), repo.olderRequests)
            assertNotNull(state.changePercent)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no cache and no server shows the error, and retry asks the server again`() = runTest {
        repo.refreshResult = Result.Failure(java.io.IOException("offline"))
        engine().test {
            val failed = awaitUntil { it.offline }
            assertTrue(failed.candles.isEmpty())
            assertFalse(failed.loading)

            repo.refreshResult = Result.Success(Unit)
            repo.serverPage = candles(1L..3L)
            retries.emit(Unit)
            val recovered = awaitUntil { it.candles.size == 3 && !it.offline }
            assertEquals(2, repo.refreshCalls.size)
            assertNotNull(recovered.lastPrice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cached candles stay on screen when the server fails`() = runTest {
        repo.cache.value = candles(1L..3L)
        repo.refreshResult = Result.Failure(java.io.IOException("offline"))
        engine().test {
            val state = awaitUntil { it.offline }
            assertEquals(3, state.candles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `indicators and chart type follow the settings`() = runTest {
        repo.cache.value = candles(1L..40L)
        engine().test {
            assertNull(awaitUntil { it.candles.size == 40 }.indicatorValues.sma)
            indicators.value = setOf(ChartIndicator.SMA, ChartIndicator.MACD)
            val on = awaitUntil { it.indicatorValues.sma != null }
            assertEquals(40, on.indicatorValues.sma!!.size)
            assertNotNull(on.indicatorValues.macd)
            assertNull(on.indicatorValues.rsi)
            type.value = ChartType.Line
            assertEquals(ChartType.Line, awaitUntil { it.chartType == ChartType.Line }.chartType)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `markers of the overlays sit on the open time of their candle`() = runTest {
        val news = object : ChartOverlay {
            override val id = "news"
            override fun markers(symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>> =
                flowOf(listOf(ChartMarker("a", 3 * MINUTE + 25_000, label = "Fed")))
        }
        repo.cache.value = candles(1L..5L)
        engine(setOf(news)).test {
            val state = awaitUntil { it.markers.isNotEmpty() }
            assertEquals(listOf(ChartMarker("news:a", 3 * MINUTE, label = "Fed")), state.markers)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty slot loads nothing, and a new symbol drops the old series`() = runTest {
        key.value = null
        repo.cache.value = candles(1L..3L) + candles(1L..2L, symbol = ETH)
        engine().test {
            val empty = awaitItem()
            assertNull(empty.symbol)
            assertTrue(empty.candles.isEmpty())
            assertTrue(repo.refreshCalls.isEmpty())
            assertEquals(0, repo.liveCollectors)

            key.value = SlotKey(BTC, Timeframe.M1)
            awaitUntil { it.candles.size == 3 }
            key.value = SlotKey(ETH, Timeframe.M1)
            val eth = awaitUntil { it.symbol == ETH && it.candles.isNotEmpty() }
            assertEquals(2, eth.candles.size)
            assertEquals(1, repo.liveCollectors) // only the ETH series listens now
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repo.liveCollectors)
    }

    @Test
    fun `change is against the close 24 hours before the last candle`() {
        val hourly = (0L..30L).map { candle(it, close = if (it == 6L) 100.0 else 110.0, timeframe = Timeframe.H1) }
            .map { it.toChart() }
        assertEquals(10.0, changePercent(hourly, Timeframe.H1.millis)!!, 1e-9) // 30 h - 24 h = the candle at hour 6
        assertNull(changePercent(hourly.takeLast(10), Timeframe.H1.millis))
        // A 9-day hole before the last hours: no change against the price from before it.
        val holed = hourly.take(3) + hourly.takeLast(3).map { it.copy(timeMs = it.timeMs + 9 * 24 * Timeframe.H1.millis) }
        assertNull(changePercent(holed, Timeframe.H1.millis))
    }

    /** Without the mark a price that stands still looks live; a short break must not flash it. */
    @Test
    fun `a connection that stays down marks the series offline until it is back`() = runTest {
        repo.cache.value = candles(1L..3L)
        engine().test {
            awaitUntil { it.candles.size == 3 && !it.loading }

            repo.connected.value = false
            testScheduler.advanceTimeBy(2_000)
            repo.connected.value = true // a short break
            testScheduler.advanceUntilIdle()
            assertFalse(expectMostRecentItem().offline)

            repo.connected.value = false
            testScheduler.advanceTimeBy(3_100)
            assertTrue(awaitUntil { it.offline }.candles.isNotEmpty())
            repo.connected.value = true
            awaitUntil { !it.offline }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
