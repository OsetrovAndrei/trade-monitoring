package app.trademonitoring.tools.e2e

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.system.exitProcess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * End-to-end check of the market service: subscribes to [symbol] over the WebSocket and waits for live ticks and
 * a closed candle of [timeframe]. Fails with an exception when they do not arrive in [timeout].
 * Works on any open session, so the CI job (through the dev proxy) and the in-process test share it.
 */
suspend fun DefaultClientWebSocketSession.expectTicksAndCandles(
    symbol: Symbol,
    timeframe: Timeframe = Timeframe.M1,
    minTicks: Int = 3,
    timeout: Duration = 60.seconds,
) {
    send(Frame.Text(ContractJson.encodeToString(ClientMessage.serializer(), ClientMessage.Subscribe(listOf(symbol), listOf(timeframe)))))
    var ticks = 0
    var closedCandles = 0
    try {
        withTimeout(timeout) {
            while (ticks < minTicks || closedCandles < 1) {
                val frame = incoming.receive() as? Frame.Text ?: continue
                when (val message = ContractJson.decodeFromString(ServerMessage.serializer(), frame.readText())) {
                    is ServerMessage.TickUpdate -> if (message.tick.symbol == symbol) ticks++
                    is ServerMessage.CandleUpdate -> {
                        val c = message.candle
                        if (c.symbol == symbol && c.timeframe == timeframe && c.closed) closedCandles++
                    }
                    is ServerMessage.Error -> error("Server error ${message.code}: ${message.message}")
                    else -> Unit
                }
            }
        }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        error("Timed out after $timeout: got $ticks ticks and $closedCandles closed ${timeframe.code} candles for $symbol")
    }
}

/**
 * CI entry point. `E2E_BASE_URL` is the dev proxy address (default `http://localhost:8080`), `E2E_SYMBOL` the
 * replay symbol (default `REPLAY:BTCUSDT`). Waits for the market service to answer, then runs the check.
 * Exit code 0 means the check passed.
 */
fun main() {
    val base = (System.getenv("E2E_BASE_URL") ?: "http://localhost:8080").trimEnd('/')
    val symbol = Symbol(System.getenv("E2E_SYMBOL") ?: "REPLAY:BTCUSDT")
    val http = HttpClient(CIO) { install(WebSockets) }
    val ok = kotlinx.coroutines.runBlocking {
        try {
            awaitHealthy(http, "$base${ApiPaths.MARKET}/health", 120.seconds)
            http.webSocket(base.replaceFirst("http", "ws") + ApiPaths.MARKET + ApiPaths.WS_MARKET) {
                expectTicksAndCandles(symbol)
            }
            println("e2e OK: ticks and a closed candle for $symbol arrived through $base")
            true
        } catch (e: Throwable) {
            System.err.println("e2e FAILED: ${e.message}")
            false
        } finally {
            http.close()
        }
    }
    exitProcess(if (ok) 0 else 1)
}

private suspend fun awaitHealthy(http: HttpClient, url: String, timeout: Duration) {
    try {
        withTimeout(timeout) {
            while (!runCatching { http.get(url).status.isSuccess() }.getOrDefault(false)) delay(1.seconds)
        }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        error("$url did not answer in $timeout")
    }
}
