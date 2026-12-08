package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/**
 * Builds OHLCV candles from trades for every symbol and timeframe. Not thread-safe: one owner coroutine.
 *
 * - [onTick] updates the open candles and returns candles that just closed (a tick from a later bucket closes the previous one).
 * - [closeExpired] closes candles whose time is over even if no new tick arrived (quiet markets).
 * - [drainUpdated] returns open candles changed since the last drain, so live updates can be sent at a fixed rate
 *   instead of on every trade.
 *
 * A tick older than the symbol's open candle is ignored: that candle is already closed and published.
 */
class CandleAggregator(private val timeframes: List<Timeframe> = Timeframe.entries) {
    private class Key(val symbol: Symbol, val timeframe: Timeframe) {
        override fun equals(other: Any?) = other is Key && other.symbol == symbol && other.timeframe == timeframe
        override fun hashCode() = symbol.hashCode() * 31 + timeframe.hashCode()
    }

    private class Building(var candle: Candle, var lastTradeMs: Long)

    private val open = HashMap<Key, Building>()
    private val updated = LinkedHashSet<Key>()

    /** End of the last candle closed by [closeExpired]; ticks before it are late and ignored. */
    private val closedUntil = HashMap<Key, Long>()

    fun onTick(tick: Tick): List<Candle> {
        val closed = ArrayList<Candle>(0)
        for (tf in timeframes) {
            val key = Key(tick.symbol, tf)
            val bucket = tf.bucketStart(tick.timeMs)
            val current = open[key]
            if (current == null && bucket < (closedUntil[key] ?: Long.MIN_VALUE)) continue
            when {
                current == null || bucket > current.candle.openTimeMs -> {
                    if (current != null) {
                        closed += current.candle.copy(closed = true)
                    }
                    open[key] = Building(newCandle(tick, tf, bucket), tick.timeMs)
                }
                bucket == current.candle.openTimeMs -> {
                    val c = current.candle
                    val isLatest = tick.timeMs >= current.lastTradeMs
                    current.candle = c.copy(
                        high = maxOf(c.high, tick.price),
                        low = minOf(c.low, tick.price),
                        close = if (isLatest) tick.price else c.close,
                        volume = c.volume + tick.size,
                    )
                    if (isLatest) current.lastTradeMs = tick.timeMs
                }
                else -> continue // late tick for an already closed candle
            }
            updated += key
        }
        return closed
    }

    fun closeExpired(nowMs: Long): List<Candle> {
        val expired = open.entries.filter { (key, b) -> nowMs >= b.candle.openTimeMs + key.timeframe.millis }
        return expired.map { (key, b) ->
            open.remove(key)
            updated.remove(key)
            closedUntil[key] = b.candle.openTimeMs + key.timeframe.millis
            b.candle.copy(closed = true)
        }
    }

    fun drainUpdated(): List<Candle> {
        val result = updated.mapNotNull { open[it]?.candle }
        updated.clear()
        return result
    }

    private fun newCandle(tick: Tick, tf: Timeframe, bucket: Long) = Candle(
        symbol = tick.symbol,
        timeframe = tf,
        openTimeMs = bucket,
        open = tick.price,
        high = tick.price,
        low = tick.price,
        close = tick.price,
        volume = tick.size,
        closed = false,
    )
}
