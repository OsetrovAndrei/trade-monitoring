package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.Heartbeat
import app.trademonitoring.server.exchange.StreamSpec
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.exchange.tickStream
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.seconds

/**
 * Bybit v5 public spot trade stream (`publicTrade.<TICKER>`).
 * Tokenized stocks (xStocks such as `AAPLXUSDT`) are ordinary spot pairs on Bybit,
 * so they take the same path: just add the ticker to the list.
 *
 * @param topicsPerConnection how many tickers to keep on one connection.
 */
class BybitAdapter(
    private val client: HttpClient,
    private val url: String = "wss://stream.bybit.com/v5/public/spot",
    private val topicsPerConnection: Int = 100,
    private val restUrl: String = "https://api.bybit.com",
    private val clock: () -> Long = System::currentTimeMillis,
) : ExchangeAdapter {
    override val exchange = "BYBIT"
    override val status = StreamStatusRegistry()

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val unique = tickers.map { it.uppercase() }.distinct()
        if (unique.isEmpty()) return emptyFlow()
        val specs = unique.chunked(topicsPerConnection).mapIndexed { i, chunk ->
            StreamSpec(
                name = "bybit#$i",
                url = url,
                onOpen = { BybitMessages.subscribeRequests(chunk).forEach { outgoing.send(Frame.Text(it)) } },
                // Bybit drops connections without a heartbeat; it recommends a ping every 20 seconds.
                heartbeat = Heartbeat(20.seconds, BybitMessages.PING),
                idleTimeout = 60.seconds,
                parse = BybitMessages::parse,
            )
        }
        return client.tickStream(specs, status)
    }

    /** Closed candles from `GET /v5/market/kline` (1000 at most per call). `end` is inclusive there, `toMs` is not. */
    override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> {
        val size = limit.coerceIn(1, MAX_KLINES)
        // The newest candles of the range are wanted: the start moves up to [size] candles before the end, so the
        // answer does not depend on which end of a longer range the venue cuts.
        val start = fromMs?.let { maxOf(it, (toMs ?: clock()) - size * timeframe.millis) }
        val response = client.get("$restUrl/v5/market/kline") {
            parameter("category", "spot")
            parameter("symbol", ticker.trim().uppercase())
            parameter("interval", BybitMessages.interval(timeframe))
            start?.let { parameter("start", it) }
            // Bybit wants `end` whenever `start` is given.
            (toMs?.minus(1) ?: fromMs?.let { clock() })?.let { parameter("end", it) }
            parameter("limit", size)
        }
        val body = response.bodyAsText()
        check(response.status.isSuccess()) { "Bybit kline ${response.status}: ${body.take(200)}" }
        return BybitMessages.parseKlines(body, Symbol.of(exchange, ticker.trim().uppercase()), timeframe, clock())
    }

    private companion object {
        const val MAX_KLINES = 1000
    }
}
