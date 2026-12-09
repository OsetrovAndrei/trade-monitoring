package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient

/**
 * Registers Bybit in the market service. Settings: `BYBIT_SYMBOLS` (comma-separated, default [DEFAULT_SYMBOLS];
 * an empty string means no tickers) and `BYBIT_WS_URL`. Tokenized stocks (xStocks such as `AAPLXUSDT`)
 * are ordinary spot pairs: add the tickers to `BYBIT_SYMBOLS`.
 */
class BybitProvider : ExchangeProvider {
    override val name = "bybit"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val adapter = env["BYBIT_WS_URL"]?.takeIf { it.isNotBlank() }?.let { BybitAdapter(http, url = it) } ?: BybitAdapter(http)
        return ExchangeFeed(adapter, env["BYBIT_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS)
    }

    companion object {
        val DEFAULT_SYMBOLS = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "XRPUSDT", "DOGEUSDT")
    }
}
