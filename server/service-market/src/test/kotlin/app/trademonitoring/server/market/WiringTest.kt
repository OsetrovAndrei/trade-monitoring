package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.platform.BackfillReply
import app.trademonitoring.server.platform.BackfillRequest
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.Subjects
import io.ktor.client.HttpClient
import io.ktor.server.application.Application
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WiringTest {
    private val http = HttpClient()

    @Test
    fun `the default exchanges are found on the classpath, Finnhub silent without a key`() {
        val feeds = createFeeds(MarketConfig.fromEnv(emptyMap()), http)
        assertEquals(listOf("BINANCE", "BYBIT", "FINNHUB", "KRAKEN"), feeds.map { it.adapter.exchange }.sorted())
        assertEquals(listOf("FINNHUB"), feeds.filter { it.tickers.isEmpty() }.map { it.adapter.exchange })
    }

    @Test
    fun `EXCHANGES picks exchanges and their own settings apply`() {
        val feeds = createFeeds(MarketConfig.fromEnv(mapOf("EXCHANGES" to " Bybit ", "BYBIT_SYMBOLS" to "aaplxusdt")), http)
        assertEquals(listOf("BYBIT"), feeds.map { it.adapter.exchange })
        assertEquals(listOf("AAPLXUSDT"), feeds.single().tickers)
    }

    @Test
    fun `empty EXCHANGES turns all exchanges off`() {
        assertTrue(createFeeds(MarketConfig.fromEnv(mapOf("EXCHANGES" to "")), http).isEmpty())
    }

    @Test
    fun `unknown exchange fails instead of being dropped`() {
        val e = assertFailsWith<IllegalArgumentException> {
            createFeeds(MarketConfig.fromEnv(mapOf("EXCHANGES" to "binance,binanse")), http)
        }
        assertTrue("binanse" in e.message.orEmpty())
    }

    @Test
    fun `a hosted module is installed only by its host`() = testApplication {
        val installed = mutableListOf<String>()
        fun module(n: String, h: String) = object : HostedModule {
            override val name = n
            override val host = h
            override fun install(application: Application, context: HostContext) { installed += n }
        }
        val bus = InMemoryEventBus()
        application {
            marketModule(
                ServiceConfig.fromEnv("market", 0, env = emptyMap()), bus,
                hosted = listOf(module("instruments", "market"), module("history", "core-api")),
            )
        }
        startApplication()
        assertEquals(listOf("instruments"), installed)
    }

    private class CandleAdapter(val candles: List<Candle>? = null) : ExchangeAdapter {
        var askedLimit = 0
        override val exchange = "FAKE"
        override val status = StreamStatusRegistry()
        override fun trades(tickers: Collection<String>): Flow<app.trademonitoring.contract.Tick> = emptyFlow()
        override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> =
            candles?.also { askedLimit = limit } ?: super.candles(ticker, timeframe, fromMs, toMs, limit)
    }

    private fun candle(openMs: Long, closed: Boolean) =
        Candle(Symbol("FAKE:BTC"), Timeframe.M1, openMs, 1.0, 2.0, 0.5, 1.5, 10.0, closed)

    private fun request(adapter: ExchangeAdapter, req: BackfillRequest): BackfillReply = runBlocking {
        val bus = InMemoryEventBus()
        val replies = bus.subscribe(Subjects.backfillReply(req.requestId))
        val job = launch { startBackfillResponder(listOf(adapter), bus).join() }
        try {
            withTimeout(5_000) {
                // The responder subscribes asynchronously: publish until its reply shows up.
                val reply = launch {
                    while (true) {
                        bus.publish(Subjects.BACKFILL_REQUEST, ContractJson.encodeToString(BackfillRequest.serializer(), req).encodeToByteArray())
                        kotlinx.coroutines.delay(20)
                    }
                }
                val msg = replies.first()
                reply.cancel()
                ContractJson.decodeFromString(BackfillReply.serializer(), msg.payload.decodeToString())
            }
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `backfill replies with closed candles only, oldest first`() {
        val adapter = CandleAdapter(listOf(candle(120_000, true), candle(180_000, false), candle(60_000, true)))
        val reply = request(adapter, BackfillRequest("r1", Symbol("FAKE:BTC"), Timeframe.M1))
        assertNull(reply.error)
        assertEquals(listOf(60_000L, 120_000L), reply.candles.map { it.openTimeMs })
    }

    @Test
    fun `backfill keeps the newest candles when over the limit`() {
        val adapter = CandleAdapter((1L..5).map { candle(it * 60_000, true) })
        val reply = request(adapter, BackfillRequest("r2", Symbol("FAKE:BTC"), Timeframe.M1, limit = 2))
        assertEquals(listOf(240_000L, 300_000L), reply.candles.map { it.openTimeMs })
    }

    @Test
    fun `backfill asks for one extra candle to cover the forming one when there is no upper bound`() {
        val adapter = CandleAdapter(listOf(candle(60_000, true)))
        request(adapter, BackfillRequest("r5", Symbol("FAKE:BTC"), Timeframe.M1, limit = 10))
        assertEquals(11, adapter.askedLimit)
        request(adapter, BackfillRequest("r6", Symbol("FAKE:BTC"), Timeframe.M1, toMs = 600_000, limit = 10))
        assertEquals(10, adapter.askedLimit)
    }

    @Test
    fun `backfill says so when the exchange cannot do it or is not running`() {
        assertNotNull(request(CandleAdapter(), BackfillRequest("r3", Symbol("FAKE:BTC"), Timeframe.M1)).error)
        val other = request(CandleAdapter(emptyList()), BackfillRequest("r4", Symbol("KRAKEN:BTC"), Timeframe.M1))
        assertTrue("not running" in other.error.orEmpty())
    }
}
