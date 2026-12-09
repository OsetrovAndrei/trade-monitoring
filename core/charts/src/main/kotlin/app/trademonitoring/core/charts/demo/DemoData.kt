package app.trademonitoring.core.charts.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.trademonitoring.core.charts.scale.ChartCandle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

internal const val DEMO_INTERVAL_MS = 60_000L
internal const val CHART_COUNT = 9
internal const val CANDLE_COUNT = 500
private const val TICK_PERIOD_MS = 250L
private const val TICKS_PER_CANDLE = 12 // a new candle every 3 seconds, so the demo shows appends as well as ticks
internal val SYMBOLS = listOf("BTC", "ETH", "SOL", "BNB", "XRP", "DOGE", "ADA", "AAPLx", "TSLAx")

/** Where the time of a tick goes, for the frame meter; touched on the main thread only. */
internal object DemoTimers {
    var drawNanos = 0L
    var draws = 0
    var tickNanos = 0L
    var ticks = 0

    fun reset() {
        drawNanos = 0; draws = 0; tickNanos = 0; ticks = 0
    }
}

/** [CHART_COUNT] series of [CANDLE_COUNT] candles that tick live while [ticking] is true (off isolates the cost of drawing). */
@Composable
internal fun rememberLiveSeries(ticking: Boolean = true): List<MutableState<List<ChartCandle>>> {
    val series = remember {
        val random = Random(42)
        val end = System.currentTimeMillis() / DEMO_INTERVAL_MS * DEMO_INTERVAL_MS
        List(CHART_COUNT) { i -> mutableStateOf(randomCandles(random, CANDLE_COUNT, end, startPrice = 50.0 * (i + 1))) }
    }
    LaunchedEffect(ticking) {
        if (!ticking) return@LaunchedEffect
        val random = Random(7)
        var n = 0
        while (true) {
            delay(TICK_PERIOD_MS)
            n++
            val append = n % TICKS_PER_CANDLE == 0
            val start = System.nanoTime()
            for (s in series) {
                val list = s.value
                s.value = if (append) {
                    list.drop(1) + nextCandle(random, list.last().timeMs + DEMO_INTERVAL_MS, list.last().close)
                } else {
                    list.dropLast(1) + tick(random, list.last())
                }
            }
            DemoTimers.tickNanos += System.nanoTime() - start
            DemoTimers.ticks++
        }
    }
    return series
}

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
