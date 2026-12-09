package app.trademonitoring.server.market

import app.trademonitoring.server.exchange.parseTickers

/**
 * Which exchanges the market service runs. Set by the `EXCHANGES` environment variable: comma-separated names
 * (`binance,bybit`); not set means the exchanges that are on by default; an empty string turns all off;
 * an unknown name fails at startup. Everything else an exchange needs (`BINANCE_SYMBOLS`, `BYBIT_WS_URL`, ...)
 * is read by its own module from [env], so a new exchange adds no settings here.
 */
data class MarketConfig(
    /** Lower-case exchange names; null when `EXCHANGES` is not set. */
    val exchanges: Set<String>?,
    val env: Map<String, String> = emptyMap(),
) {
    companion object {
        /** No external exchanges: for tests and offline local runs. */
        val NONE = MarketConfig(emptySet())

        fun fromEnv(env: Map<String, String> = System.getenv()) = MarketConfig(
            exchanges = env["EXCHANGES"]?.let { parseTickers(it).map(String::lowercase).toSet() },
            env = env,
        )
    }
}
