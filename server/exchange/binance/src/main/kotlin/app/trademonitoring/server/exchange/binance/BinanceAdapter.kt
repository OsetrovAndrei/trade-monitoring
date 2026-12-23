package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamSpec
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.exchange.tickStream
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Binance spot: aggregated trades `<ticker>@aggTrade` over a combined stream.
 * The subscription lives in the URL, so nothing needs to be re-sent after a reconnect.
 * Binance drives the heartbeat (server pings), Ktor answers pongs itself.
 * Binance drops connections every 24 hours; that is an ordinary reconnect.
 */
class BinanceAdapter(
    private val client: HttpClient,
    private val baseUrl: String = "wss://stream.binance.com:9443",
    private val streamsPerConnection: Int = 200,
    private val restUrl: String = "https://api.binance.com",
    private val clock: () -> Long = System::currentTimeMillis,
) : ExchangeAdapter {
    override val exchange: String = "BINANCE"
    override val status: StreamStatusRegistry = StreamStatusRegistry()

    init {
        require(streamsPerConnection in 1..1024) { "Binance allows up to 1024 streams per connection" }
    }

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val unique = tickers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (unique.isEmpty()) return emptyFlow()
        val specs = unique.chunked(streamsPerConnection).mapIndexed { i, chunk ->
            StreamSpec(
                name = "binance#$i",
                url = streamUrl(chunk),
                // A connection for a few quiet pairs can be silent for minutes without being dead.
                idleTimeout = if (chunk.size < QUIET_CHUNK) 5.minutes else 60.seconds,
                parse = BinanceMessages::parse,
            )
        }
        return client.tickStream(specs, status)
    }

    internal fun streamUrl(tickers: List<String>): String =
        "$baseUrl/stream?streams=" + tickers.joinToString("/") { "${it.lowercase()}@aggTrade" }

    /** Closed candles from `GET /api/v3/klines` (1000 at most per call). `endTime` is inclusive there, `toMs` is not. */
    override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> {
        val size = limit.coerceIn(1, MAX_KLINES)
        // With a start time Binance answers with the oldest candles from it, and the newest ones are wanted here,
        // so the start moves up to [size] candles before the end. Crypto trades around the clock: no gaps to allow for.
        val start = fromMs?.let { maxOf(it, (toMs ?: clock()) - size * timeframe.millis) }
        val response = client.get("$restUrl/api/v3/klines") {
            parameter("symbol", ticker.trim().uppercase())
            parameter("interval", timeframe.code)
            start?.let { parameter("startTime", it) }
            toMs?.let { parameter("endTime", it - 1) }
            parameter("limit", size)
        }
        val body = response.bodyAsText()
        check(response.status.isSuccess()) { "Binance klines ${response.status}: ${body.take(200)}" }
        return BinanceMessages.parseKlines(body, Symbol.of(exchange, ticker.trim().uppercase()), timeframe, clock())
    }

    private companion object {
        const val MAX_KLINES = 1000
        const val QUIET_CHUNK = 5
    }
}
