package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

private val log = LoggerFactory.getLogger("RealtimeGateway")

/** Max subscriptions per connection: 9 chart slots plus headroom for the watchlist. */
const val MAX_SUBSCRIPTIONS = 64

/**
 * WebSocket `/ws/v1/market`: the client keeps one connection and subscribes only to visible symbols.
 * [onDemand] hears which symbols are watched, to stream the ones no configured feed has.
 * [forming] gives the current candle of a series, sent on subscribe: the next update of a quiet symbol may be hours away.
 * Throttling and the ContentPreferences.allows filter are added in weeks 6–8.
 */
fun Application.installRealtimeGateway(
    bus: EventBus,
    onDemand: OnDemandStreams? = null,
    forming: (Symbol, Timeframe) -> Candle? = { _, _ -> null },
) {
    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 30.seconds
    }
    routing {
        webSocket("/ws/v1/market") { handleClient(bus, onDemand, forming) }
    }
}

private suspend fun DefaultWebSocketServerSession.handleClient(
    bus: EventBus,
    onDemand: OnDemandStreams?,
    forming: (Symbol, Timeframe) -> Candle?,
) {
    val subscriptions = ConcurrentHashMap.newKeySet<Symbol>()
    val timeframes = ConcurrentHashMap.newKeySet<Timeframe>()

    val forwarder = launch {
        bus.subscribe(Subjects.ALL_TRADES)
            .mapNotNull { msg -> runCatching { ContractJson.decodeFromString(Tick.serializer(), msg.payload.decodeToString()) }.getOrNull() }
            .filter { it.symbol in subscriptions }
            .collect { tick -> send(ServerMessage.TickUpdate(tick)) }
    }
    val candleForwarder = launch {
        bus.subscribe(Subjects.ALL_CANDLES)
            .mapNotNull { msg -> runCatching { ContractJson.decodeFromString(Candle.serializer(), msg.payload.decodeToString()) }.getOrNull() }
            .filter { it.symbol in subscriptions && it.timeframe in timeframes }
            .collect { candle -> send(ServerMessage.CandleUpdate(candle)) }
    }

    try {
        for (frame in incoming) {
            if (frame !is Frame.Text) continue
            val message = runCatching { ContractJson.decodeFromString(ClientMessage.serializer(), frame.readText()) }
                .getOrElse {
                    send(ServerMessage.Error("bad_message", "Could not parse message"))
                    continue
                }
            when (message) {
                is ClientMessage.Subscribe -> {
                    if (subscriptions.size + message.symbols.size > MAX_SUBSCRIPTIONS) {
                        send(ServerMessage.Error("too_many_subscriptions", "At most $MAX_SUBSCRIPTIONS symbols"))
                    } else {
                        val newSymbols = message.symbols.filter { subscriptions.add(it) }
                        val newTimeframes = message.timeframes.filter { timeframes.add(it) }
                        onDemand?.acquire(newSymbols)
                        send(ServerMessage.Subscribed(subscriptions.toList(), timeframes.sorted()))
                        for (symbol in subscriptions) {
                            for (timeframe in if (symbol in newSymbols) timeframes else newTimeframes) {
                                forming(symbol, timeframe)?.let { send(ServerMessage.CandleUpdate(it)) }
                            }
                        }
                    }
                }
                is ClientMessage.Unsubscribe -> {
                    onDemand?.release(message.symbols.filter { subscriptions.remove(it) })
                    timeframes -= message.timeframes.toSet()
                    send(ServerMessage.Subscribed(subscriptions.toList(), timeframes.sorted()))
                }
                ClientMessage.Ping -> send(ServerMessage.Pong)
            }
        }
    } catch (e: Exception) {
        log.debug("WebSocket closed: {}", e.message)
    } finally {
        onDemand?.release(subscriptions.toList())
        forwarder.cancel()
        candleForwarder.cancel()
    }
}

private suspend fun DefaultWebSocketServerSession.send(message: ServerMessage) {
    outgoing.send(Frame.Text(ContractJson.encodeToString(ServerMessage.serializer(), message)))
}
