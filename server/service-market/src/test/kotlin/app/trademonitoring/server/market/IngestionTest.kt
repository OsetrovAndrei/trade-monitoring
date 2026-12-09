package app.trademonitoring.server.market

import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Trades from an exchange adapter reach a WebSocket client through the bus. */
class IngestionTest {
    private val config = ServiceConfig.fromEnv("market", 0, env = emptyMap())

    private class FakeAdapter : ExchangeAdapter {
        override val exchange = "BYBIT"
        override val status = StreamStatusRegistry()
        val ticks = MutableSharedFlow<Tick>()
        var requested: Collection<String> = emptyList()
        override fun trades(tickers: Collection<String>): Flow<Tick> {
            requested = tickers
            return ticks
        }
    }

    @Test
    fun `exchange ticks reach subscribed websocket clients`() = testApplication {
        val bus = InMemoryEventBus()
        val adapter = FakeAdapter()
        application { marketModule(config, bus, listOf(ExchangeFeed(adapter, listOf("BTCUSDT")))) }
        val ws = createClient { install(WebSockets) }
        val btc = Symbol("BYBIT:BTCUSDT")

        ws.webSocket("/ws/v1/market") {
            send(Frame.Text(ContractJson.encodeToString(ClientMessage.serializer(), ClientMessage.Subscribe(listOf(btc)))))
            incoming.receive() // subscribed
            bus.subscriberCount.first { it >= BUS_SUBSCRIBERS_WITH_ONE_CLIENT }
            adapter.ticks.subscriptionCount.first { it > 0 }

            adapter.ticks.emit(Tick(btc, 91_000.0, 0.01, 42))

            val update = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.TickUpdate(Tick(btc, 91_000.0, 0.01, 42)), update)
        }
        assertEquals(listOf("BTCUSDT"), adapter.requested)
    }

    @Test
    fun `status endpoint lists configured exchanges`() = testApplication {
        val adapter = FakeAdapter()
        application { marketModule(config, InMemoryEventBus(), listOf(ExchangeFeed(adapter, listOf("BTCUSDT", "ETHUSDT")))) }
        val body = client.get("/status/exchanges").bodyAsText()
        assertContains(body, "\"exchange\":\"BYBIT\"")
        assertContains(body, "\"tickers\":2")
    }
}
