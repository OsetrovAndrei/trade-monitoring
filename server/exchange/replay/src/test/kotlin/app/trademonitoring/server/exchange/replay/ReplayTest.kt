package app.trademonitoring.server.exchange.replay

import app.trademonitoring.server.exchange.loadExchangeProviders
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReplayTest {
    @Test
    fun `is discovered through ServiceLoader and is off by default`() {
        val p = loadExchangeProviders().single { it is ReplayProvider }
        assertEquals("replay", p.name)
        assertTrue(!p.enabledByDefault)
    }

    @Test
    fun `generated trades are the same for the same seed and differ for another`() {
        fun prices(seed: Long) = generatedTrades("REPLAY", listOf("BTCUSDT", "ETHUSDT"), seed, 0, 1_000).take(20).map { it.price }.toList()
        assertEquals(prices(1), prices(1))
        assertTrue(prices(1) != prices(2))
    }

    @Test
    fun `generated trades go round robin and advance trade time`() {
        val t = generatedTrades("REPLAY", listOf("BTCUSDT", "ETHUSDT"), 1, 5_000, 1_000).take(4).toList()
        assertEquals(listOf("BTCUSDT", "ETHUSDT", "BTCUSDT", "ETHUSDT"), t.map { it.symbol.ticker })
        assertEquals(listOf(5_000L, 5_000L, 6_000L, 6_000L), t.map { it.timeMs })
        assertTrue(t.all { it.symbol.exchange == "REPLAY" && it.price > 0 && it.size > 0 })
    }

    @Test
    fun `adapter streams generated ticks from the clock`() = runTest {
        val adapter = ReplayAdapter(intervalMs = 1, stepMs = 10_000, clock = { 1_000_000 })
        val ticks = adapter.trades(listOf("BTCUSDT")).take(3).toList()
        assertEquals(listOf(1_000_000L, 1_010_000L, 1_020_000L), ticks.map { it.timeMs })
    }

    @Test
    fun `recordings parse, skip comments, and reject bad lines`() {
        val rec = parseRecordedTrades("timeMs,ticker,price,size\n# note\n1000,btcusdt,10.5,1\n1500,ETHUSDT,3,2\n")
        assertEquals(listOf(RecordedTrade(0, "BTCUSDT", 10.5, 1.0), RecordedTrade(500, "ETHUSDT", 3.0, 2.0)), rec)
        assertFailsWith<IllegalArgumentException> { parseRecordedTrades("1,BTC,x,1") }
        assertFailsWith<IllegalArgumentException> { parseRecordedTrades("2,BTC,1,1\n1,BTC,1,1") }
    }

    @Test
    fun `recorded trades play with their offsets and repeat`() = runTest {
        val rec = parseRecordedTrades("1000,BTCUSDT,10,1\n1400,BTCUSDT,11,1")
        val ticks = ReplayAdapter(recording = rec, clock = { 100 }).trades(listOf("BTCUSDT")).take(3).toList()
        assertEquals(listOf(100L, 500L, 1_500L), ticks.map { it.timeMs })
        assertEquals(listOf(10.0, 11.0, 10.0), ticks.map { it.price })
    }

    @Test
    fun `provider reads its own settings`() {
        val feed = ReplayProvider().create(HttpClient(), mapOf("REPLAY_SYMBOLS" to "aaplxusdt"))
        assertEquals(listOf("AAPLXUSDT"), feed.tickers)
        assertEquals("REPLAY", feed.adapter.exchange)
        assertEquals(ReplayProvider.DEFAULT_SYMBOLS, ReplayProvider().create(HttpClient(), emptyMap()).tickers)
    }
}
