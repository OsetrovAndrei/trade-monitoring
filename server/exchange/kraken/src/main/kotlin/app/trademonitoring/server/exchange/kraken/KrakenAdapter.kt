package app.trademonitoring.server.exchange.kraken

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
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.seconds

/**
 * Kraken public spot data for tokenized stocks (xStocks): the WebSocket v2 `trade` channel and REST OHLC.
 * No API key is needed. Tickers are written as `AAPLXUSD`, see [KrakenSymbols].
 */
class KrakenAdapter(
    private val client: HttpClient,
    private val url: String = "wss://ws.kraken.com/v2",
    private val restUrl: String = "https://api.kraken.com",
    private val symbolsPerConnection: Int = 100,
    private val clock: () -> Long = System::currentTimeMillis,
) : ExchangeAdapter {
    private val log = LoggerFactory.getLogger(KrakenAdapter::class.java)

    override val exchange = "KRAKEN"
    override val status = StreamStatusRegistry()

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val pairs = tickers.distinct().mapNotNull { ticker ->
            KrakenSymbols.pair(ticker).also { if (it == null) log.warn("Kraken: {} is not an xStock pair, skipped", ticker) }
        }
        if (pairs.isEmpty()) return emptyFlow()
        val specs = pairs.chunked(symbolsPerConnection).mapIndexed { i, chunk ->
            StreamSpec(
                name = "kraken#$i",
                url = url,
                onOpen = { outgoing.send(Frame.Text(KrakenMessages.subscribeRequest(chunk))) },
                heartbeat = Heartbeat(20.seconds, KrakenMessages.PING),
                idleTimeout = 60.seconds,
                parse = KrakenMessages::parse,
            )
        }
        return client.tickStream(specs, status)
    }

    /** Closed candles from `GET /0/public/OHLC`. Kraken keeps only the latest 720 of each interval. */
    override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> {
        val pair = requireNotNull(KrakenSymbols.pair(ticker)) { "$ticker is not an xStock pair" }
        val response = client.get("$restUrl/0/public/OHLC") {
            parameter("pair", pair)
            parameter("interval", KrakenMessages.interval(timeframe))
            parameter("asset_class", "tokenized_asset")
            // `since` is exclusive, so step back one interval; the range is applied below.
            fromMs?.let { parameter("since", (it - timeframe.millis) / 1_000) }
        }
        val body = response.bodyAsText()
        check(response.status.isSuccess()) { "Kraken OHLC ${response.status}: ${body.take(200)}" }
        return KrakenMessages.parseCandles(body, Symbol.of(exchange, ticker.trim().uppercase()), timeframe, clock())
            .filter { (fromMs == null || it.openTimeMs >= fromMs) && (toMs == null || it.openTimeMs < toMs) }
            .takeLast(limit.coerceAtLeast(0))
    }
}
