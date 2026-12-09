package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient

/**
 * Registers Bybit in the market service. Settings: `BYBIT_SYMBOLS` (comma-separated, default [DEFAULT_SYMBOLS];
 * an empty string means no tickers) `BYBIT_WS_URL` and `BYBIT_REST_URL` (candles for backfill). Tokenized stocks (xStocks such as `AAPLXUSDT`)
 * are ordinary spot pairs: add the tickers to `BYBIT_SYMBOLS`.
 */
class BybitProvider : ExchangeProvider {
    override val name = "bybit"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val ws = env["BYBIT_WS_URL"]?.takeIf { it.isNotBlank() }
        val rest = env["BYBIT_REST_URL"]?.takeIf { it.isNotBlank() }
        val adapter = BybitAdapter(http, url = ws ?: DEFAULT_WS, restUrl = rest ?: DEFAULT_REST)
        return ExchangeFeed(adapter, env["BYBIT_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS)
    }

    companion object {
        const val DEFAULT_WS = "wss://stream.bybit.com/v5/public/spot"
        const val DEFAULT_REST = "https://api.bybit.com"
        val DEFAULT_SYMBOLS = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "XRPUSDT", "DOGEUSDT")
    }
}
