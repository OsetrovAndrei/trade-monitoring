package app.trademonitoring.server.exchange.kraken

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.ktor.server.websocket.WebSockets as ServerWebSockets

private val AAPL = Symbol("KRAKEN:AAPLXUSD")

private fun trade(type: String, price: String) =
    """{"channel":"trade","type":"$type","data":[{"symbol":"AAPLx/USD","side":"buy","price":$price,"qty":0.5,""" +
        """"ord_type":"market","trade_id":1,"timestamp":"2023-09-25T07:49:37.708706Z"}]}"""

private const val TIME_MS = 1_695_628_177_708L

class KrakenTest {
    @Test
    fun `symbols convert both ways`() {
        assertEquals("AAPLx/USD", KrakenSymbols.pair("aaplxusd"))
        assertEquals("AAPLXUSD", KrakenSymbols.ticker("AAPLx/USD"))
        assertEquals("NFLXx/USDT", KrakenSymbols.pair("NFLXXUSDT"))
        assertNull(KrakenSymbols.pair("BTCUSD"))
        assertNull(KrakenSymbols.pair("AIR.FRXUSD"))
        assertNull(KrakenSymbols.ticker("BTC/USD"))
    }

    @Test
    fun `only trade updates become ticks`() {
        assertEquals(listOf(Tick(AAPL, 251.5, 0.5, TIME_MS)), KrakenMessages.parse(trade("update", "251.5")))
        assertTrue(KrakenMessages.parse(trade("snapshot", "251.5")).isEmpty())
        assertTrue(KrakenMessages.parse("""{"channel":"heartbeat"}""").isEmpty())
        assertTrue(KrakenMessages.parse("""{"method":"subscribe","success":false,"error":"Currency pair not supported"}""").isEmpty())
    }

    @Test
    fun `adapter subscribes with Kraken names and emits ticks`() = testApplication {
        var request = ""
        application {
            install(ServerWebSockets)
            routing {
                webSocket("/v2") {
                    request = (incoming.receive() as Frame.Text).readText()
                    send(Frame.Text(trade("update", "251.5")))
                    for (frame in incoming) Unit
                }
            }
        }
        val client = createClient { install(WebSockets) }
        val adapter = KrakenAdapter(client, url = "ws://localhost/v2")

        val ticks = adapter.trades(listOf("AAPLXUSD", "TSLAXUSD", "BTCUSD")).take(1).toList()

        assertEquals(listOf(Tick(AAPL, 251.5, 0.5, TIME_MS)), ticks)
        assertEquals("""{"method":"subscribe","params":{"channel":"trade","symbol":["AAPLx/USD","TSLAx/USD"],"snapshot":false}}""", request)
    }

    @Test
    fun `candles are closed, inside the range and the newest of it`() = runTest {
        val rows = (0..4).joinToString { """[${it * 60},"1","2","0.5","1.5","1.2","$it",3]""" }
        var url = ""
        val http = HttpClient(MockEngine { url = it.url.toString(); respond("""{"error":[],"result":{"AAPLx/USD":[$rows],"last":180}}""") })
        // At 270 s the candle opened at 240 s is still forming.
        val adapter = KrakenAdapter(http, restUrl = "https://kraken.test", clock = { 270_000 })

        val candles = adapter.candles("AAPLXUSD", Timeframe.M1, fromMs = 60_000, toMs = null, limit = 2)

        assertEquals(listOf(120_000L, 180_000L), candles.map { it.openTimeMs })
        assertEquals(3.0, candles.last().volume)
        assertTrue("asset_class=tokenized_asset" in url && "since=0" in url && "interval=1" in url, url)
    }

    @Test
    fun `an error reply throws`() {
        assertFailsWith<IllegalStateException> {
            KrakenMessages.parseCandles("""{"error":["EGeneral:Too many requests"]}""", AAPL, Timeframe.M1, 0)
        }
    }

    @Test
    fun `catalog links each xStock to its stock`() = runTest {
        val body = """{"error":[],"result":{
            "AAPLxUSD":{"wsname":"AAPLx/USD"},"AIR.FRxUSD":{"wsname":"AIR.FRx/USD"},"AAPLxCHF":{"wsname":"AAPLx/CHF"},"XXBTZUSD":{"wsname":"XBT/USD"}}}"""
        val source = KrakenInstrumentSource(HttpClient(MockEngine { respond(body) }))

        val instrument = source.instruments().single()

        assertEquals(AAPL, instrument.symbol)
        assertEquals("Apple (xStock)", instrument.name)
        assertEquals("AAPLX", instrument.baseAsset)
        assertEquals(Symbol("FINNHUB:AAPL"), instrument.underlying)
    }

    @Test
    fun `provider reads its settings`() {
        val http = HttpClient(MockEngine { respond("") })
        assertEquals(KrakenProvider.DEFAULT_SYMBOLS, KrakenProvider().create(http, emptyMap()).tickers)
        assertEquals(listOf("SPYXUSD"), KrakenProvider().create(http, mapOf("KRAKEN_SYMBOLS" to "spyxusd")).tickers)
    }
}
