package app.trademonitoring.server.market

import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.Subjects
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class RealtimeGatewayTest {
    private val config = ServiceConfig.fromEnv("market", 0, env = emptyMap())

    @Test
    fun `health endpoint answers`() = testApplication {
        application { marketModule(config, InMemoryEventBus()) }
        assertContains(client.get("/health").bodyAsText(), "\"service\":\"market\"")
    }

    @Test
    fun `client receives ticks only for subscribed symbols`() = testApplication {
        val bus = InMemoryEventBus()
        application { marketModule(config, bus) }
        val ws = createClient { install(WebSockets) }
        val btc = Symbol("BINANCE:BTCUSDT")
        val eth = Symbol("BINANCE:ETHUSDT")

        ws.webSocket("/ws/v1/market") {
            send(Frame.Text(ContractJson.encodeToString(ClientMessage.serializer(), ClientMessage.Subscribe(listOf(btc)))))
            val ack = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.Subscribed(listOf(btc)), ack)
            bus.subscriberCount.first { it > 0 }

            suspend fun publish(t: Tick) =
                bus.publish(Subjects.trade(t.symbol.exchange, t.symbol.ticker), ContractJson.encodeToString(Tick.serializer(), t).encodeToByteArray())

            publish(Tick(eth, 3_000.0, 1.0, 1))
            publish(Tick(btc, 90_000.0, 0.5, 2))

            val update = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.TickUpdate(Tick(btc, 90_000.0, 0.5, 2)), update)
        }
    }
}
