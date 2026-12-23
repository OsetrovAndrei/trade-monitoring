package app.trademonitoring.server.exchange.finnhub

import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.InstrumentSource
import app.trademonitoring.server.exchange.InstrumentSourceProvider
import app.trademonitoring.server.exchange.XStocks
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("Finnhub")

/**
 * Settings: `FINNHUB_API_KEY` (without it Finnhub is off: no stream and no catalog entries), `FINNHUB_SYMBOLS`
 * (comma-separated US tickers, default [DEFAULT_SYMBOLS], at most [FinnhubAdapter.MAX_SYMBOLS]) and `FINNHUB_WS_URL`.
 */
internal class FinnhubSettings(env: Map<String, String>) {
    val apiKey: String = env["FINNHUB_API_KEY"]?.trim().orEmpty()
    val wsUrl: String = env["FINNHUB_WS_URL"]?.takeIf { it.isNotBlank() } ?: "wss://ws.finnhub.io"

    /** The symbols that will stream. A dot (`BRK.B`) would split the bus subject of the ticker, so such ones are dropped. */
    val symbols: List<String> = if (apiKey.isEmpty()) {
        emptyList()
    } else {
        val requested = env["FINNHUB_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS
        val usable = requested.filter { '.' !in it && Symbol.parseOrNull("FINNHUB:$it") != null }
        if (usable.size < requested.size) log.warn("Finnhub: skipped symbols {}", requested - usable.toSet())
        if (usable.size > FinnhubAdapter.MAX_SYMBOLS) {
            log.warn("Finnhub: only the first {} symbols are streamed", FinnhubAdapter.MAX_SYMBOLS)
        }
        usable.take(FinnhubAdapter.MAX_SYMBOLS)
    }

    companion object {
        val DEFAULT_SYMBOLS = listOf(
            "AAPL", "TSLA", "NVDA", "MSFT", "GOOGL", "AMZN", "META", "SPY", "QQQ", "MSTR", "COIN", "CRCL", "HOOD",
        )
    }
}

class FinnhubProvider : ExchangeProvider {
    override val name = "finnhub"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val settings = FinnhubSettings(env)
        if (settings.apiKey.isEmpty()) log.info("Finnhub is off: FINNHUB_API_KEY is not set")
        return ExchangeFeed(FinnhubAdapter(http, settings.apiKey, settings.wsUrl), settings.symbols)
    }
}

/**
 * The stocks that stream, and no others: search must not offer a stock that would never get a price.
 * A fixed list, so no request is made.
 */
class FinnhubInstrumentSource(private val symbols: List<String>) : InstrumentSource {
    override val exchange = "FINNHUB"

    override suspend fun instruments(): List<Instrument> = symbols.map {
        Instrument(
            symbol = Symbol.of(exchange, it),
            name = XStocks.NAMES[it] ?: it,
            type = InstrumentType.STOCK,
            baseAsset = it,
            quoteAsset = "USD",
            origin = ContentOrigin.US,
        )
    }
}

class FinnhubInstrumentSourceProvider : InstrumentSourceProvider {
    override val name = "finnhub"
    override fun create(http: HttpClient, env: Map<String, String>): InstrumentSource? =
        FinnhubSettings(env).symbols.takeIf { it.isNotEmpty() }?.let(::FinnhubInstrumentSource)
}
