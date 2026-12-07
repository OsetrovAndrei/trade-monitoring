package app.trademonitoring.contract

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.serialization.Serializable

/** Сделка или обновление цены. Время в миллисекундах UTC. */
@Serializable
data class Tick(
    val symbol: Symbol,
    val price: Double,
    val size: Double,
    val timeMs: Long,
)

@Serializable
data class Candle(
    val symbol: Symbol,
    val timeframe: Timeframe,
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean,
)
