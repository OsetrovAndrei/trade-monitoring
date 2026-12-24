package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/**
 * Builds OHLCV candles from trades for every symbol and timeframe. Thread-safe.
 *
 * - [onTick] updates the open candles and returns candles that just closed (a tick from a later bucket closes the previous one).
 * - [closeExpired] closes candles whose time is over even if no new tick arrived (quiet markets).
 * - [drainUpdated] returns open candles changed since the last drain, so live updates can be sent at a fixed rate
 *   instead of on every trade.
 *
 * A tick older than the symbol's open candle is ignored: that candle is already closed and published.
 *
 * The first candle of a series is [partial][consumePartial]: trades may have happened before this service listened.
 */
class CandleAggregator(private val timeframes: List<Timeframe> = Timeframe.entries) {
    private class Key(val symbol: Symbol, val timeframe: Timeframe) {
        override fun equals(other: Any?) = other is Key && other.symbol == symbol && other.timeframe == timeframe
        override fun hashCode() = symbol.hashCode() * 31 + timeframe.hashCode()
    }

    private class Building(var candle: Candle, var lastTradeMs: Long, val partial: Boolean)

    private val open = HashMap<Key, Building>()
    private val updated = LinkedHashSet<Key>()

    /** End of the last candle closed by [closeExpired]; ticks before it are late and ignored. */
    private val closedUntil = HashMap<Key, Long>()

    /** Keys and open times of closed candles that may miss trades, until [consumePartial] takes them. */
    private val partialClosed = HashSet<Pair<Key, Long>>()

    /** Series that have had a candle, so their next ones are complete. */
    private val started = HashSet<Key>()

    @Synchronized
    fun onTick(tick: Tick): List<Candle> {
        val closed = ArrayList<Candle>(0)
        for (tf in timeframes) {
            val key = Key(tick.symbol, tf)
            val bucket = tf.bucketStart(tick.timeMs)
            val current = open[key]
            if (current == null && bucket < (closedUntil[key] ?: Long.MIN_VALUE)) continue
            val first = started.add(key)
            when {
                current == null || bucket > current.candle.openTimeMs -> {
                    if (current != null) closed += close(key, current)
                    open[key] = Building(newCandle(tick, tf, bucket), tick.timeMs, partial = first)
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

    @Synchronized
    fun closeExpired(nowMs: Long): List<Candle> {
        val expired = open.entries.filter { (key, b) -> nowMs >= b.candle.openTimeMs + key.timeframe.millis }
        return expired.map { (key, b) ->
            open.remove(key)
            updated.remove(key)
            closedUntil[key] = b.candle.openTimeMs + key.timeframe.millis
            close(key, b)
        }
    }

    @Synchronized
    fun drainUpdated(): List<Candle> {
        val result = updated.mapNotNull { open[it]?.candle }
        updated.clear()
        return result
    }

    /** The forming candle of a series as it is now; null before its first trade and between a close and the next trade. */
    @Synchronized
    fun forming(symbol: Symbol, timeframe: Timeframe): Candle? = open[Key(symbol, timeframe)]?.candle

    /** True when [candle], just closed, may miss trades; asking clears the mark. */
    @Synchronized
    fun consumePartial(candle: Candle): Boolean = partialClosed.remove(Key(candle.symbol, candle.timeframe) to candle.openTimeMs)

    /**
     * Completes the forming candles of [symbol] with what was traded before this service listened:
     * [earlier] are closed candles of shorter timeframes, oldest first, not overlapping each other.
     */
    @Synchronized
    fun seed(symbol: Symbol, earlier: List<Candle>, nowMs: Long) {
        for (tf in timeframes) {
            val bucket = tf.bucketStart(nowMs)
            val parts = earlier.filter { it.openTimeMs >= bucket && it.openTimeMs < bucket + tf.millis }
            if (parts.isEmpty()) continue
            val key = Key(symbol, tf)
            val current = open[key]
            if (current != null && current.candle.openTimeMs != bucket) continue
            val seeded = Candle(
                symbol = symbol,
                timeframe = tf,
                openTimeMs = bucket,
                open = parts.first().open,
                high = maxOf(parts.maxOf { it.high }, current?.candle?.high ?: Double.NEGATIVE_INFINITY),
                low = minOf(parts.minOf { it.low }, current?.candle?.low ?: Double.POSITIVE_INFINITY),
                close = current?.candle?.close ?: parts.last().close,
                volume = parts.sumOf { it.volume } + (current?.candle?.volume ?: 0.0),
                closed = false,
            )
            open[key] = Building(seeded, current?.lastTradeMs ?: parts.last().openTimeMs, partial = true)
            updated += key
        }
    }

    /** Drops everything about [symbol] when its trades stop coming: a cut-off candle must not be published as closed. */
    @Synchronized
    fun forget(symbol: Symbol) {
        open.keys.removeAll { it.symbol == symbol }
        updated.removeAll { it.symbol == symbol }
        closedUntil.keys.removeAll { it.symbol == symbol }
        started.removeAll { it.symbol == symbol }
        partialClosed.removeAll { it.first.symbol == symbol }
    }

    private fun close(key: Key, building: Building): Candle {
        if (building.partial) partialClosed += key to building.candle.openTimeMs
        return building.candle.copy(closed = true)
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
