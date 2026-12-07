package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Tick
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.DefaultWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val log = LoggerFactory.getLogger("ExchangeStream")

/** Клиентская пульсация: что и как часто отправлять бирже, чтобы она не закрыла соединение. */
data class Heartbeat(val interval: Duration, val message: String)

/**
 * Описание одного WebSocket-соединения с биржей.
 *
 * @param name имя для логов и `/status/exchanges`, например `binance#0`.
 * @param onOpen сообщения после подключения (подписки); вызывается заново после каждого переподключения.
 * @param parse разбор текстового кадра; служебные ответы биржи (pong, подтверждения) возвращают пустой список.
 * @param idleTimeout если за это время не пришло ни одного кадра, соединение считается мёртвым и пересоздаётся.
 */
class StreamSpec(
    val name: String,
    val url: String,
    val onOpen: suspend DefaultWebSocketSession.() -> Unit = {},
    val heartbeat: Heartbeat? = null,
    val idleTimeout: Duration = 60.seconds,
    val parse: (String) -> List<Tick>,
)

/** HTTP-клиент для потоков бирж. Один на сервис: у CIO свой пул потоков. */
fun exchangeHttpClient(): HttpClient = HttpClient(CIO) {
    install(WebSockets) {
        pingIntervalMillis = 20_000
    }
}

/**
 * Держит соединения из [specs] открытыми и сливает их сделки в один поток.
 * Обрыв, ошибка разбора кадра или тишина дольше `idleTimeout` ведут к переподключению с [Backoff].
 */
fun HttpClient.tickStream(
    specs: List<StreamSpec>,
    status: StreamStatusRegistry,
    backoff: () -> Backoff = { Backoff() },
): Flow<Tick> = specs.map { spec -> singleStream(spec, status, backoff()) }.merge()

private fun HttpClient.singleStream(spec: StreamSpec, status: StreamStatusRegistry, backoff: Backoff): Flow<Tick> = channelFlow {
    var firstAttempt = true
    while (isActive) {
        if (!firstAttempt) status.update(spec.name) { it.copy(reconnects = it.reconnects + 1) }
        firstAttempt = false
        try {
            webSocket(spec.url) {
                log.info("{}: connected to {}", spec.name, spec.url)
                status.update(spec.name) { it.copy(connected = true, lastError = null) }
                spec.onOpen(this)
                val pinger = spec.heartbeat?.let { hb ->
                    launch {
                        while (isActive) {
                            delay(hb.interval)
                            outgoing.send(Frame.Text(hb.message))
                        }
                    }
                }
                try {
                    while (true) {
                        val frame = withTimeoutOrNull(spec.idleTimeout) { incoming.receiveCatching() }
                            ?: error("no data for ${spec.idleTimeout}")
                        val received = frame.getOrNull() ?: break
                        if (received !is Frame.Text) continue
                        val ticks = runCatching { spec.parse(received.readText()) }
                            .onFailure { log.warn("{}: cannot parse frame: {}", spec.name, it.message) }
                            .getOrDefault(emptyList())
                        val now = System.currentTimeMillis()
                        status.update(spec.name) { it.copy(messages = it.messages + 1, lastMessageAtMs = now) }
                        if (ticks.isNotEmpty()) backoff.reset()
                        ticks.forEach { this@channelFlow.send(it) }
                    }
                } finally {
                    pinger?.cancel()
                }
            }
            log.warn("{}: closed by exchange", spec.name)
            status.update(spec.name) { it.copy(connected = false, lastError = "closed by exchange") }
        } catch (e: CancellationException) {
            status.update(spec.name) { it.copy(connected = false) }
            throw e
        } catch (e: Exception) {
            log.warn("{}: connection failed: {}", spec.name, e.message ?: e::class.simpleName)
            status.update(spec.name) { it.copy(connected = false, lastError = e.message ?: e::class.simpleName) }
        }
        delay(backoff.next())
    }
}
