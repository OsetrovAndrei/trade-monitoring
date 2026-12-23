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

private val SECRET_PARAMETER = Regex("""\b(token|apikey|api_key)=[^&\s"'\]\)]+""", RegexOption.IGNORE_CASE)

/** Hides API keys carried in URLs, which also end up in exception messages. */
internal fun redactSecrets(text: String): String = SECRET_PARAMETER.replace(text) { "${it.groupValues[1]}=***" }

/** Client heartbeat: what to send to the exchange and how often, so it keeps the connection open. */
data class Heartbeat(val interval: Duration, val message: String)

/**
 * One WebSocket connection to an exchange.
 *
 * @param name name for logs and `/status/exchanges`, e.g. `binance#0`.
 * @param onOpen messages after connecting (subscriptions); called again after every reconnect.
 * @param parse parses a text frame; exchange control replies (pong, acks) return an empty list.
 * @param idleTimeout if no frame arrives within this time, the connection is considered dead and recreated.
 */
class StreamSpec(
    val name: String,
    val url: String,
    val onOpen: suspend DefaultWebSocketSession.() -> Unit = {},
    val heartbeat: Heartbeat? = null,
    val idleTimeout: Duration = 60.seconds,
    val parse: (String) -> List<Tick>,
)

/** HTTP client for exchange streams. One per service: CIO has its own thread pool. */
fun exchangeHttpClient(): HttpClient = HttpClient(CIO) {
    install(WebSockets) {
        pingIntervalMillis = 20_000
    }
}

/**
 * Keeps the connections from [specs] open and merges their trades into one stream.
 * A drop, a frame parse error or silence longer than `idleTimeout` leads to a reconnect with [Backoff].
 */
fun HttpClient.tickStream(
    specs: List<StreamSpec>,
    status: StreamStatusRegistry,
    backoff: () -> Backoff = { Backoff() },
): Flow<Tick> = specs.map { spec -> singleStream(spec, status, backoff()) }.merge()

private fun HttpClient.singleStream(spec: StreamSpec, status: StreamStatusRegistry, backoff: Backoff): Flow<Tick> = channelFlow {
    val name = status.claim(spec.name)
    var firstAttempt = true
    try {
        while (isActive) {
            if (!firstAttempt) status.update(name) { it.copy(reconnects = it.reconnects + 1) }
            firstAttempt = false
            try {
                webSocket(spec.url) {
                    log.info("{}: connected to {}", name, redactSecrets(spec.url))
                    status.update(name) { it.copy(connected = true, lastError = null) }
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
                                .onFailure { log.warn("{}: cannot parse frame: {}", name, it.message) }
                                .getOrDefault(emptyList())
                            val now = System.currentTimeMillis()
                            status.update(name) { it.copy(messages = it.messages + 1, lastMessageAtMs = now) }
                            if (ticks.isNotEmpty()) backoff.reset()
                            ticks.forEach { this@channelFlow.send(it) }
                        }
                    } finally {
                        pinger?.cancel()
                    }
                }
                log.warn("{}: closed by exchange", name)
                status.update(name) { it.copy(connected = false, lastError = "closed by exchange") }
            } catch (e: CancellationException) {
                status.update(name) { it.copy(connected = false) }
                throw e
            } catch (e: Exception) {
                val error = e.message?.let(::redactSecrets) ?: e::class.simpleName
                log.warn("{}: connection failed: {}", name, error)
                status.update(name) { it.copy(connected = false, lastError = error) }
            }
            delay(backoff.next())
        }
    } finally {
        status.release(name) // after the last state write above
    }
}
