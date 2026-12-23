package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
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
            bus.subscriberCount.first { it >= BUS_SUBSCRIBERS_WITH_ONE_CLIENT }

            suspend fun publish(t: Tick) =
                bus.publish(Subjects.trade(t.symbol.exchange, t.symbol.ticker), ContractJson.encodeToString(Tick.serializer(), t).encodeToByteArray())

            publish(Tick(eth, 3_000.0, 1.0, 1))
            publish(Tick(btc, 90_000.0, 0.5, 2))

            val update = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.TickUpdate(Tick(btc, 90_000.0, 0.5, 2)), update)
        }
    }

    @Test
    fun `client receives candles only for subscribed timeframes`() = testApplication {
        val bus = InMemoryEventBus()
        application { marketModule(config, bus) }
        val ws = createClient { install(WebSockets) }
        val btc = Symbol("BYBIT:BTCUSDT")

        ws.webSocket("/ws/v1/market") {
            send(Frame.Text(ContractJson.encodeToString(ClientMessage.serializer(), ClientMessage.Subscribe(listOf(btc), listOf(Timeframe.M1)))))
            val ack = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.Subscribed(listOf(btc), listOf(Timeframe.M1)), ack)
            bus.subscriberCount.first { it >= BUS_SUBSCRIBERS_WITH_ONE_CLIENT }

            suspend fun publish(c: Candle) =
                bus.publish(Subjects.candle(c.symbol.exchange, c.symbol.ticker, c.timeframe.code), ContractJson.encodeToString(Candle.serializer(), c).encodeToByteArray())

            val hourly = Candle(btc, Timeframe.H1, 0, 1.0, 2.0, 0.5, 1.5, 10.0, closed = false)
            val minute = hourly.copy(timeframe = Timeframe.M1)
            publish(hourly)
            publish(minute)

            val update = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())
            assertEquals(ServerMessage.CandleUpdate(minute), update)
        }
    }

    /** A quiet symbol may not trade for hours: without its forming candle the chart would show an old close. */
    @Test
    fun `a subscriber gets the forming candles at once`() = testApplication {
        val bus = InMemoryEventBus()
        val btc = Symbol("BYBIT:BTCUSDT")
        fun forming(tf: Timeframe) = Candle(btc, tf, 0, 1.0, 2.0, 0.5, 1.5, 10.0, closed = false)
        application { installRealtimeGateway(bus) { symbol, tf -> forming(tf).takeIf { symbol == btc } } }
        val ws = createClient { install(WebSockets) }

        ws.webSocket("/ws/v1/market") {
            suspend fun subscribe(symbols: List<Symbol>, vararg timeframes: Timeframe) =
                send(Frame.Text(ContractJson.encodeToString(ClientMessage.serializer(), ClientMessage.Subscribe(symbols, timeframes.toList()))))
            suspend fun receive() = ContractJson.decodeFromString(ServerMessage.serializer(), (incoming.receive() as Frame.Text).readText())

            subscribe(listOf(btc), Timeframe.H1)
            assertEquals(ServerMessage.Subscribed(listOf(btc), listOf(Timeframe.H1)), receive())
            assertEquals(ServerMessage.CandleUpdate(forming(Timeframe.H1)), receive())

            subscribe(emptyList(), Timeframe.H1, Timeframe.M1) // only the added timeframe is sent
            assertEquals(ServerMessage.Subscribed(listOf(btc), listOf(Timeframe.M1, Timeframe.H1)), receive())
            assertEquals(ServerMessage.CandleUpdate(forming(Timeframe.M1)), receive())
        }
    }
}
