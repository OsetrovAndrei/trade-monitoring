package app.trademonitoring.server.market

import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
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

/** Максимум подписок на одно соединение: 9 слотов графиков плюс запас на список наблюдения. */
const val MAX_SUBSCRIPTIONS = 64

/**
 * WebSocket `/ws/v1/market`: клиент держит одно соединение и подписывается только на видимые инструменты.
 * Прореживание потока, снапшот из Redis и ContentPolicy добавляются на неделях 6–8.
 */
fun Application.installRealtimeGateway(bus: EventBus) {
    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 30.seconds
    }
    routing {
        webSocket("/ws/v1/market") { handleClient(bus) }
    }
}

private suspend fun DefaultWebSocketServerSession.handleClient(bus: EventBus) {
    val subscriptions = ConcurrentHashMap.newKeySet<Symbol>()

    val forwarder = launch {
        bus.subscribe(Subjects.ALL_TRADES)
            .mapNotNull { msg -> runCatching { ContractJson.decodeFromString(Tick.serializer(), msg.payload.decodeToString()) }.getOrNull() }
            .filter { it.symbol in subscriptions }
            .collect { tick -> send(ServerMessage.TickUpdate(tick)) }
    }

    try {
        for (frame in incoming) {
            if (frame !is Frame.Text) continue
            val message = runCatching { ContractJson.decodeFromString(ClientMessage.serializer(), frame.readText()) }
                .getOrElse {
                    send(ServerMessage.Error("bad_message", "Не удалось разобрать сообщение"))
                    continue
                }
            when (message) {
                is ClientMessage.Subscribe -> {
                    if (subscriptions.size + message.symbols.size > MAX_SUBSCRIPTIONS) {
                        send(ServerMessage.Error("too_many_subscriptions", "Не больше $MAX_SUBSCRIPTIONS инструментов"))
                    } else {
                        subscriptions += message.symbols
                        send(ServerMessage.Subscribed(subscriptions.toList()))
                    }
                }
                is ClientMessage.Unsubscribe -> {
                    subscriptions -= message.symbols.toSet()
                    send(ServerMessage.Subscribed(subscriptions.toList()))
                }
                ClientMessage.Ping -> send(ServerMessage.Pong)
            }
        }
    } catch (e: Exception) {
        log.debug("WebSocket closed: {}", e.message)
    } finally {
        forwarder.cancel()
    }
}

private suspend fun DefaultWebSocketServerSession.send(message: ServerMessage) {
    outgoing.send(Frame.Text(ContractJson.encodeToString(ServerMessage.serializer(), message)))
}
