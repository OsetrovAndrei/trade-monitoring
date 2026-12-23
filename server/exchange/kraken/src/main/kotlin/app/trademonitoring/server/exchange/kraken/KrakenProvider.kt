package app.trademonitoring.server.exchange.kraken

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.InstrumentSource
import app.trademonitoring.server.exchange.InstrumentSourceProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient

/**
 * Registers Kraken (xStocks) in the market service. Settings: `KRAKEN_SYMBOLS` (comma-separated pairs without the
 * slash, default [DEFAULT_SYMBOLS]; an empty string means no tickers), `KRAKEN_WS_URL` and `KRAKEN_REST_URL`.
 */
class KrakenProvider : ExchangeProvider {
    override val name = "kraken"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val ws = env["KRAKEN_WS_URL"]?.takeIf { it.isNotBlank() }
        val adapter = KrakenAdapter(http, url = ws ?: DEFAULT_WS, restUrl = restUrl(env))
        return ExchangeFeed(adapter, env["KRAKEN_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS)
    }

    companion object {
        const val DEFAULT_WS = "wss://ws.kraken.com/v2"
        const val DEFAULT_REST = "https://api.kraken.com"
        val DEFAULT_SYMBOLS = listOf(
            "AAPL", "TSLA", "NVDA", "MSFT", "GOOGL", "AMZN", "META", "SPY", "QQQ", "MSTR", "COIN", "CRCL", "HOOD",
        ).map { "${it}XUSD" }

        internal fun restUrl(env: Map<String, String>) =
            env["KRAKEN_REST_URL"]?.takeIf { it.isNotBlank() }?.trimEnd('/') ?: DEFAULT_REST
    }
}

class KrakenInstrumentSourceProvider : InstrumentSourceProvider {
    override val name = "kraken"
    override fun create(http: HttpClient, env: Map<String, String>): InstrumentSource =
        KrakenInstrumentSource(http, KrakenProvider.restUrl(env))
}
