package app.trademonitoring.server.exchange.binance

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient

/**
 * Registers Binance in the market service. Settings: `BINANCE_SYMBOLS` (comma-separated, default [DEFAULT_SYMBOLS];
 * an empty string means no tickers) and `BINANCE_WS_URL` (another endpoint or the testnet).
 */
class BinanceProvider : ExchangeProvider {
    override val name = "binance"
    override val enabledByDefault = true

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val adapter = env["BINANCE_WS_URL"]?.takeIf { it.isNotBlank() }?.let { BinanceAdapter(http, baseUrl = it) } ?: BinanceAdapter(http)
        return ExchangeFeed(adapter, env["BINANCE_SYMBOLS"]?.let(::parseTickers) ?: DEFAULT_SYMBOLS)
    }

    companion object {
        val DEFAULT_SYMBOLS = listOf(
            "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT",
            "DOGEUSDT", "ADAUSDT", "TONUSDT", "AVAXUSDT", "LINKUSDT",
        )
    }
}
