package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlin.test.Test
import kotlin.test.assertEquals

class BinanceAdapterTest {
    @Test
    fun `streams aggTrades from combined stream`() = testApplication {
        var requestedStreams: String? = null
        application {
            install(WebSockets)
            routing {
                webSocket("/stream") {
                    requestedStreams = call.request.queryParameters["streams"]
                    for ((s, p) in listOf("BTCUSDT" to "90000.5", "ETHUSDT" to "3000.25")) {
                        val data = """{"e":"aggTrade","E":2,"s":"$s","a":1,"p":"$p","q":"0.5","f":1,"l":1,"T":1700000000000,"m":false,"M":true}"""
                        outgoing.send(Frame.Text("""{"stream":"${s.lowercase()}@aggTrade","data":$data}"""))
                    }
                    awaitCancellation()
                }
            }
        }
        val client = createClient { install(io.ktor.client.plugins.websocket.WebSockets) }
        val adapter = BinanceAdapter(client, baseUrl = "ws://localhost")

        val ticks = adapter.trades(listOf("BTCUSDT", "ETHUSDT")).take(2).toList()

        assertEquals("btcusdt@aggTrade/ethusdt@aggTrade", requestedStreams)
        assertEquals(
            listOf(
                Tick(Symbol("BINANCE:BTCUSDT"), 90000.5, 0.5, 1700000000000),
                Tick(Symbol("BINANCE:ETHUSDT"), 3000.25, 0.5, 1700000000000),
            ),
            ticks,
        )
    }
}
