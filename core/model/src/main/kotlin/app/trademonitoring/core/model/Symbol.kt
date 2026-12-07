package app.trademonitoring.core.model

import kotlinx.serialization.Serializable

/**
 * Универсальный идентификатор инструмента в формате `БИРЖА:ТИКЕР`, например `BINANCE:BTCUSDT`.
 * Биржа хранится в верхнем регистре, тикер как есть у провайдера.
 */
@Serializable
@JvmInline
value class Symbol(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Ожидается формат БИРЖА:ТИКЕР, получено '$value'" }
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
