package app.trademonitoring.server.market

/**
 * Какие биржи и инструменты слушает сервис market. Задаётся переменными окружения:
 *
 * - `EXCHANGES` — список бирж через запятую (`binance,bybit`); пустая строка выключает все;
 * - `BINANCE_SYMBOLS`, `BYBIT_SYMBOLS` — тикеры через запятую в формате биржи (`BTCUSDT`);
 * - `BINANCE_WS_URL`, `BYBIT_WS_URL` — адреса потоков, если нужен другой эндпоинт или тестовая сеть.
 *
 * Токенизированные акции на Bybit (xStocks, например `AAPLXUSDT`) — обычные спотовые пары:
 * чтобы их слушать, достаточно добавить тикеры в `BYBIT_SYMBOLS`.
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

        /** Без внешних бирж: для тестов и локального запуска без сети. */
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
