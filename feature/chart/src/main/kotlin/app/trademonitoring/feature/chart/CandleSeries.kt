package app.trademonitoring.feature.chart

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.domain.market.DAY_MS
import java.util.TreeMap

/**
 * The candles of one slot, merged from three sources: the cached history (Room keeps only the newest candles), the
 * pages loaded by scroll-back and the live updates. Candles are keyed by open time, so the sources may overlap and
 * arrive in any order; once seen, a candle stays (the history window moving on never opens a gap).
 *
 * The forming candle is kept apart: it changes on every trade and is laid over the rest by [snapshot].
 * Not thread-safe: one coroutine at a time.
 */
class CandleSeries {
    private val known = TreeMap<Long, ChartCandle>()
    private var forming: ChartCandle? = null

    /** The open time of the oldest candle, the point scroll-back continues from; null while empty. */
    val oldestTimeMs: Long?
        get() = known.firstEntry()?.key ?: forming?.timeMs

    /** The open time of the newest candle, the forming one included; null while empty. */
    val newestTimeMs: Long?
        get() = maxOf(known.lastEntry()?.key ?: Long.MIN_VALUE, forming?.timeMs ?: Long.MIN_VALUE).takeIf { !isEmpty }

    /**
     * The open time to load older candles before so that the 24 h change gets its reference candle: the series may be
     * too short, or have a hole there (stale cache under the newest page). Null when it has one, or while empty.
     */
    fun missingDayReferenceBeforeMs(intervalMs: Long): Long? {
        val newest = newestTimeMs ?: return null
        val target = newest - DAY_MS
        val reference = known.floorKey(target)
        if (reference != null && target - reference < intervalMs) return null
        return known.higherKey(target) ?: newest
    }

    val isEmpty: Boolean get() = known.isEmpty() && forming == null

    /**
     * Grows whenever something before the newest known candle changed: a candle was inserted there (a prepended page,
     * a filled gap) or got different values. Work that only follows appends, such as the indicators, starts over then.
     */
    var revision: Int = 0
        private set

    /** Adds cached history or a scroll-back page. A newer version of a candle replaces the older one. */
    fun addAll(candles: List<Candle>) {
        for (c in candles) put(c.toChart())
        dropStaleForming()
    }

    /**
     * Adds a live update. A closed candle joins the history; an open one becomes the forming candle, and the forming
     * candle it replaces joins the history when it is older (in case its closed version never came).
     */
    fun addLive(candle: Candle) {
        val chart = candle.toChart()
        val current = forming
        if (current != null && chart.timeMs < current.timeMs) {
            // A late update of an older candle: only a closed one is worth keeping.
            if (candle.closed) put(chart)
            return
        }
        if (current != null && chart.timeMs > current.timeMs) put(current)
        if (candle.closed) {
            put(chart)
            forming = null
        } else {
            forming = chart
        }
        dropStaleForming()
    }

    /** All candles oldest first, the forming candle last (it replaces a cached version of the same time). */
    fun snapshot(): List<ChartCandle> {
        val f = forming
        val result = ArrayList<ChartCandle>(known.size + 1)
        if (f == null) {
            result.addAll(known.values)
        } else {
            for (c in known.headMap(f.timeMs, false).values) result += c
            result += f
        }
        return result
    }

    private fun put(candle: ChartCandle) {
        val newest = known.lastEntry()?.key
        val previous = known.put(candle.timeMs, candle)
        val inserted = previous == null && newest != null && candle.timeMs < newest
        val changed = previous != null && previous != candle && candle.timeMs < (newest ?: Long.MIN_VALUE)
        if (inserted || changed) revision++
    }

    /** A forming candle older than the newest known one is outdated: the history has moved past it. */
    private fun dropStaleForming() {
        val f = forming ?: return
        val newest = known.lastEntry()?.key ?: return
        if (newest > f.timeMs) forming = null
    }
}

internal fun Candle.toChart() = ChartCandle(openTimeMs, open, high, low, close, volume)
