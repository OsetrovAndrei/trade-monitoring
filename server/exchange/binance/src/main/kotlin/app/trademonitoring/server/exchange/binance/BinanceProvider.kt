package app.trademonitoring.server.exchange.binance

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient

/**
 * Registers Binance in the market service. Settings: `BINANCE_SYMBOLS` (comma-separated, default [DEFAULT_SYMBOLS];
 * an empty string means no tickers) `BINANCE_WS_URL` (another endpoint or the testnet) and `BINANCE_REST_URL` (candles for backfill).
 */
class BinanceProvider : ExchangeProvider {
    override val name = "binance"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val ws = env["BINANCE_WS_URL"]?.takeIf { it.isNotBlank() }
        val rest = env["BINANCE_REST_URL"]?.takeIf { it.isNotBlank() }
        val adapter = BinanceAdapter(http, baseUrl = ws ?: DEFAULT_WS, restUrl = rest ?: DEFAULT_REST)
        return ExchangeFeed(adapter, env["BINANCE_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS)
    }

    companion object {
        const val DEFAULT_WS = "wss://stream.binance.com:9443"
        const val DEFAULT_REST = "https://api.binance.com"
        val DEFAULT_SYMBOLS = listOf(
            "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT",
            "DOGEUSDT", "ADAUSDT", "TONUSDT", "AVAXUSDT", "LINKUSDT",
        )
    }
}
