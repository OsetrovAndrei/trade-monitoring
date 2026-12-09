package app.trademonitoring.server.market

/**
 * Which exchanges and symbols the market service listens to. Set by environment variables:
 *
 * - `EXCHANGES` — comma-separated exchanges (`binance,bybit`); an empty string turns all off;
 * - `BINANCE_SYMBOLS`, `BYBIT_SYMBOLS` — comma-separated tickers in exchange format (`BTCUSDT`);
 * - `BINANCE_WS_URL`, `BYBIT_WS_URL` — stream URLs, when another endpoint or the testnet is needed.
 *
 * Tokenized stocks on Bybit (xStocks such as `AAPLXUSDT`) are ordinary spot pairs:
 * to listen to them, add the tickers to `BYBIT_SYMBOLS`.
 */
data class MarketConfig(
    val exchanges: Set<String>,
    val binanceSymbols: List<String>,
    val bybitSymbols: List<String>,
    val binanceUrl: String?,
    val bybitUrl: String?,
) {
    companion object {
        val DEFAULT_BINANCE = listOf(
            "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT",
            "DOGEUSDT", "ADAUSDT", "TONUSDT", "AVAXUSDT", "LINKUSDT",
        )
        val DEFAULT_BYBIT = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "XRPUSDT", "DOGEUSDT")

        /** No external exchanges: for tests and offline local runs. */
        val NONE = MarketConfig(emptySet(), emptyList(), emptyList(), null, null)

        fun fromEnv(env: Map<String, String> = System.getenv()) = MarketConfig(
            exchanges = env["EXCHANGES"]?.let { csv(it.lowercase()).toSet() } ?: setOf(BINANCE, BYBIT),
            binanceSymbols = env["BINANCE_SYMBOLS"]?.let { csv(it.uppercase()) } ?: DEFAULT_BINANCE,
            bybitSymbols = env["BYBIT_SYMBOLS"]?.let { csv(it.uppercase()) } ?: DEFAULT_BYBIT,
            binanceUrl = env["BINANCE_WS_URL"]?.takeIf { it.isNotBlank() },
            bybitUrl = env["BYBIT_WS_URL"]?.takeIf { it.isNotBlank() },
        )

        const val BINANCE = "binance"
        const val BYBIT = "bybit"

        private fun csv(raw: String) = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}
