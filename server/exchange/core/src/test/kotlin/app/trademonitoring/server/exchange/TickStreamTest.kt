package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets

class TickStreamTest {
    private val btc = Symbol("TEST:BTCUSDT")

    private fun parse(text: String) = listOf(Tick(btc, text.toDouble(), 1.0, 0))

    @Test
    fun `reconnects after the exchange closes the socket and resends subscriptions`() = testApplication {
        val connections = AtomicInteger()
        val subscriptions = mutableListOf<String>()
        application {
            install(WebSockets)
            routing {
                webSocket("/ws") {
                    subscriptions += (incoming.receive() as Frame.Text).readText()
                    val n = connections.incrementAndGet()
                    // Each connection sends one trade and closes, like an exchange dropping the link.
                    send(Frame.Text("$n"))
                }
            }
        }
        val client = createClient { install(ClientWebSockets) }
        val spec = StreamSpec(
            name = "test#0",
            url = "/ws",
            onOpen = { send(Frame.Text("subscribe")) },
            parse = ::parse,
        )
        val status = StreamStatusRegistry()

        val prices = client.tickStream(listOf(spec), status) { Backoff(initial = 10.milliseconds, max = 10.milliseconds) }
            .take(3).toList().map { it.price }

        assertEquals(listOf(1.0, 2.0, 3.0), prices)
        assertEquals(listOf("subscribe", "subscribe", "subscribe"), subscriptions.take(3))
        val snapshot = status.snapshot().single()
        assertEquals("test#0", snapshot.name)
        assertEquals(true, snapshot.reconnects >= 2)
    }

    @Test
    fun `sends heartbeat and drops frames it cannot parse`() = testApplication {
        val received = mutableListOf<String>()
        application {
            install(WebSockets)
            routing {
                webSocket("/ws") {
                    send(Frame.Text("not a number"))
                    received += (incoming.receive() as Frame.Text).readText()
                    send(Frame.Text("7"))
                    incoming.receiveCatching()
                }
            }
        }
        val client = createClient { install(ClientWebSockets) }
        val spec = StreamSpec(
            name = "test#1",
            url = "/ws",
            heartbeat = Heartbeat(20.milliseconds, "ping"),
            parse = ::parse,
        )

        val tick = client.tickStream(listOf(spec), StreamStatusRegistry()).take(1).toList().single()

        assertEquals(7.0, tick.price)
        assertEquals("ping", received.single())
    }
}
