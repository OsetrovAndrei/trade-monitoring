package app.trademonitoring.core.charts.demo

import app.trademonitoring.core.charts.scale.ChartCandle
import kotlin.math.abs
import kotlin.random.Random

internal const val DEMO_INTERVAL_MS = 60_000L

/** A random walk of [count] one-minute candles that ends at [endMs]. */
internal fun randomCandles(random: Random, count: Int, endMs: Long, startPrice: Double): List<ChartCandle> {
    val out = ArrayList<ChartCandle>(count)
    var price = startPrice
    val first = endMs - (count - 1) * DEMO_INTERVAL_MS
    for (i in 0 until count) {
        out += nextCandle(random, first + i * DEMO_INTERVAL_MS, price).also { price = it.close }
    }
    return out
}

/** A new candle that opens at [price]. */
internal fun nextCandle(random: Random, timeMs: Long, price: Double): ChartCandle {
    val volatility = price * 0.002
    val close = price + (random.nextDouble() - 0.5) * 2 * volatility
    val high = maxOf(price, close) + random.nextDouble() * volatility
    val low = minOf(price, close) - random.nextDouble() * volatility
    return ChartCandle(timeMs, price, high, low, close, volume = 50 + abs(close - price) / volatility * 100 * random.nextDouble())
}

/** A tick inside the last candle: moves the close and widens the wicks. */
internal fun tick(random: Random, candle: ChartCandle): ChartCandle {
    val volatility = candle.close * 0.0006
    val close = candle.close + (random.nextDouble() - 0.5) * 2 * volatility
    return candle.copy(
        close = close,
        high = maxOf(candle.high, close),
        low = minOf(candle.low, close),
        volume = candle.volume + random.nextDouble() * 10,
    )
}
