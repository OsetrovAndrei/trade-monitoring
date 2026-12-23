package app.trademonitoring.server.exchange.finnhub

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamSpec
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.exchange.tickStream
import io.ktor.client.HttpClient
import io.ktor.http.encodeURLParameter
import io.ktor.websocket.Frame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.minutes

/**
 * Live trades of US stocks from Finnhub's WebSocket. Needs an API key; the free plan allows one connection with
 * [MAX_SYMBOLS] symbols, personal use only, and has no candle history. Outside US trading hours it is silent.
 */
class FinnhubAdapter(
    private val client: HttpClient,
    private val apiKey: String,
    private val url: String = "wss://ws.finnhub.io",
) : ExchangeAdapter {
    override val exchange = "FINNHUB"
    override val status = StreamStatusRegistry()

    /** One connection per key on the free plan, so only the configured symbols stream. */
    override val onDemand = false
    override val hasHistory = false

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val unique = tickers.map { it.uppercase() }.distinct().take(MAX_SYMBOLS)
        if (unique.isEmpty() || apiKey.isBlank()) return emptyFlow()
        val spec = StreamSpec(
            name = "finnhub#0",
            // The key goes in the query (the only documented way); the stream redacts it from logs and status.
            url = "$url?token=${apiKey.encodeURLParameter()}",
            onOpen = { unique.forEach { outgoing.send(Frame.Text(FinnhubMessages.subscribeRequest(it))) } },
            // Finnhub pings quiet connections itself; a longer silence than this means the connection is gone.
            idleTimeout = 5.minutes,
            parse = FinnhubMessages::parse,
        )
        return client.tickStream(listOf(spec), status)
    }

    /**
     * The free plan has no candle history, so there is nothing to backfill: an empty answer tells the history service
     * to serve what was recorded and not to ask again. Without a key the exchange is off and says "not supported".
     */
    override suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> =
        if (apiKey.isBlank()) super.candles(ticker, timeframe, fromMs, toMs, limit) else emptyList()

    companion object {
        const val MAX_SYMBOLS = 50
    }
}
