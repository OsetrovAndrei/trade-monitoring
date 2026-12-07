package app.trademonitoring.core.model

import kotlinx.serialization.Serializable

/**
 * Universal instrument identifier in `EXCHANGE:TICKER` form, e.g. `BINANCE:BTCUSDT`.
 * The exchange is upper-case; the ticker is kept as the provider spells it.
 */
@Serializable
@JvmInline
value class Symbol(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Expected EXCHANGE:TICKER, got '$value'" }
    }

    val exchange: String get() = value.substringBefore(':')
    val ticker: String get() = value.substringAfter(':')

    override fun toString(): String = value

    companion object {
        private val PATTERN = Regex("^[A-Z0-9_]+:[A-Za-z0-9._\\-]+$")

        fun of(exchange: String, ticker: String): Symbol = Symbol("${exchange.uppercase()}:$ticker")

        fun parseOrNull(raw: String): Symbol? = runCatching { Symbol(raw.trim()) }.getOrNull()
    }
}
