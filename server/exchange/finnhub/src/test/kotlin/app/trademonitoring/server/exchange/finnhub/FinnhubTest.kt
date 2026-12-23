package app.trademonitoring.server.exchange.finnhub

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.CandlesNotSupportedException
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

private const val FRAME = """{"type":"trade","data":[{"s":"AAPL","p":261.74,"t":1582641390,"v":100,"c":["1"]}]}"""
private val TICK = Tick(Symbol("FINNHUB:AAPL"), 261.74, 100.0, 1_582_641_390)

class FinnhubTest {
    private val http = HttpClient(MockEngine { respond("") })

    @Test
    fun `parses trades and ignores the rest`() {
        assertEquals(listOf(TICK), FinnhubMessages.parse(FRAME))
        assertTrue(FinnhubMessages.parse("""{"type":"ping"}""").isEmpty())
        assertTrue(FinnhubMessages.parse("""{"type":"error","msg":"Subscribing to too many symbols"}""").isEmpty())
    }

    @Test
    fun `adapter sends the key, subscribes each symbol and emits ticks`() = testApplication {
        var token: String? = null
        val requests = mutableListOf<String>()
        application {
            install(ServerWebSockets)
            routing {
                webSocket("/") {
                    token = call.request.queryParameters["token"]
                    repeat(2) { requests += (incoming.receive() as Frame.Text).readText() }
                    send(Frame.Text(FRAME))
                    for (frame in incoming) Unit
                }
            }
        }
        val client = createClient { install(WebSockets) }
        val adapter = FinnhubAdapter(client, apiKey = "test-key", url = "ws://localhost/")

        assertEquals(listOf(TICK), adapter.trades(listOf("aapl", "TSLA")).take(1).toList())
        assertEquals("test-key", token)
        assertEquals(listOf("""{"type":"subscribe","symbol":"AAPL"}""", """{"type":"subscribe","symbol":"TSLA"}"""), requests)
    }

    @Test
    fun `without a key it is off`() = runTest {
        val env = mapOf("FINNHUB_API_KEY" to "", "FINNHUB_SYMBOLS" to "AAPL")
        val feed = FinnhubProvider().create(http, env)

        assertTrue(feed.tickers.isEmpty())
        assertNull(FinnhubInstrumentSourceProvider().create(http, env))
        assertFailsWith<CandlesNotSupportedException> { feed.adapter.candles("AAPL", Timeframe.M1, null, null, 10) }
    }

    @Test
    fun `with a key it streams at most 50 symbols and lists only those`() = runTest {
        val many = listOf("BRK.B") + (1..60).map { "S$it" }
        val env = mapOf("FINNHUB_API_KEY" to "k", "FINNHUB_SYMBOLS" to many.joinToString(","))

        val feed = FinnhubProvider().create(http, env)
        val listed = FinnhubInstrumentSourceProvider().create(http, env)!!.instruments()

        assertEquals((1..50).map { "S$it" }, feed.tickers)
        assertEquals(feed.tickers, listed.map { it.symbol.ticker })
        assertTrue(feed.adapter.candles("S1", Timeframe.M1, null, null, 10).isEmpty())
    }
}
