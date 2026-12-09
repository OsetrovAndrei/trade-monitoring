package app.trademonitoring.core.charts.scale

/** Candles are sorted by time; these helpers binary-search them. */

/** The indices of the candles inside [range] widened by [marginMs] on both sides; empty when none. */
fun List<ChartCandle>.visibleIndices(range: TimeRange, marginMs: Long = 0): IntRange {
    val first = lowerBound(range.fromMs - marginMs)
    val last = lowerBound(range.toMs + marginMs + 1) - 1
    return if (first <= last) first..last else IntRange.EMPTY
}

/** The index of the candle closest to [timeMs], or -1 for an empty list. */
fun List<ChartCandle>.nearestIndex(timeMs: Long): Int {
    if (isEmpty()) return -1
    val after = lowerBound(timeMs)
    if (after == 0) return 0
    if (after == size) return size - 1
    return if (timeMs - this[after - 1].timeMs <= this[after].timeMs - timeMs) after - 1 else after
}

/** The first index whose time is at least [timeMs] (the size when there is none). */
private fun List<ChartCandle>.lowerBound(timeMs: Long): Int {
    var lo = 0
    var hi = size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (this[mid].timeMs < timeMs) lo = mid + 1 else hi = mid
    }
    return lo
}

/**
 * The window a chart shows until the user moves it: the last [visibleCount] candles and [rightPaddingBars] empty
 * bars after them. Null for no candles.
 */
fun List<ChartCandle>.defaultRange(intervalMs: Long, visibleCount: Int = 120, rightPaddingBars: Int = 6): TimeRange? {
    if (isEmpty()) return null
    val last = last().timeMs
    return TimeRange(last - (visibleCount - 1) * intervalMs, last + rightPaddingBars * intervalMs)
}
