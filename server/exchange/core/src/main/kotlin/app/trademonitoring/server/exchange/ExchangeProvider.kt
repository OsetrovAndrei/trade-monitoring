package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Instrument
import io.ktor.client.HttpClient
import java.util.ServiceLoader

/** What to listen to on one exchange. */
class ExchangeFeed(val adapter: ExchangeAdapter, val tickers: List<String>)

/**
 * How an exchange module plugs into the market service. Each module lists its provider in
 * `META-INF/services/app.trademonitoring.server.exchange.ExchangeProvider`, so a new exchange
 * (or dropping one from the build) needs no edit in the service.
 * The provider reads its own settings (`BINANCE_SYMBOLS`, `BINANCE_WS_URL`, ...) from [create]'s `env`.
 */
interface ExchangeProvider {
    /** The lower-case name used in `EXCHANGES`: `binance`, `bybit`. */
    val name: String

    /** Whether it streams when `EXCHANGES` is not set. */
    val enabledByDefault: Boolean get() = false

    fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed
}

/** A venue's public instrument list, for the catalog hosted by the market service. */
interface InstrumentSource {
    /** Exchange code in upper case, the same as [ExchangeAdapter.exchange]. */
    val exchange: String

    suspend fun instruments(): List<Instrument>
}

/** Registered like [ExchangeProvider], in `META-INF/services/app.trademonitoring.server.exchange.InstrumentSourceProvider`. */
interface InstrumentSourceProvider {
    /** Same name as the matching [ExchangeProvider.name]. */
    val name: String

    /** Null when the venue is switched off by its settings (no API key): nothing is loaded then. */
    fun create(http: HttpClient, env: Map<String, String>): InstrumentSource?
}

fun loadExchangeProviders(): List<ExchangeProvider> = ServiceLoader.load(ExchangeProvider::class.java).toList()

/**
 * Picks the providers that `EXCHANGES` asks for; `null` (variable not set) means the ones enabled by default,
 * an empty set means none. An unknown or duplicated name fails, so a typo cannot silently drop an exchange.
 */
fun selectProviders(requested: Set<String>?, available: List<ExchangeProvider>): List<ExchangeProvider> {
    val duplicates = available.groupBy { it.name }.filterValues { it.size > 1 }.keys
    require(duplicates.isEmpty()) { "Exchange providers registered twice: ${duplicates.sorted().joinToString()}" }
    if (requested == null) return available.filter { it.enabledByDefault }
    val unknown = requested - available.map { it.name }.toSet()
    require(unknown.isEmpty()) {
        "Unknown exchange in EXCHANGES: ${unknown.sorted().joinToString()}. Available: ${available.map { it.name }.sorted().joinToString()}"
    }
    return available.filter { it.name in requested }
}

/** Catalog sources of the exchanges in [exchanges] (lower-case names); sources of other venues are not created. */
fun loadInstrumentSources(http: HttpClient, env: Map<String, String>, exchanges: Set<String>): List<InstrumentSource> =
    ServiceLoader.load(InstrumentSourceProvider::class.java)
        .filter { it.name in exchanges }
        .mapNotNull { it.create(http, env) }

/** Comma-separated list from a setting: trimmed, upper case, no blanks or duplicates. */
fun parseTickers(raw: String): List<String> =
    raw.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
