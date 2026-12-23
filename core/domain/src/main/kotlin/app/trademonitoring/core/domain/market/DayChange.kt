package app.trademonitoring.core.domain.market

/** 24 hours. */
const val DAY_MS: Long = 86_400_000L

/**
 * The change over 24 hours, the one rule for every screen (the watchlist and the chart show the same number): the last
 * close against the close of the candle that opened 24 hours before the last one, in percent.
 *
 * The candles are given by [size], [openTimeMs] and [close] (oldest first, [intervalMs] apart). The reference candle is
 * the newest one opened at or before that time; when it opened a whole interval or more before it, the series has a
 * hole there and the result is null rather than a change against an old price. Null too when the series does not reach
 * back 24 hours or the reference close is 0.
 */
fun dayChangePercent(size: Int, intervalMs: Long, openTimeMs: (Int) -> Long, close: (Int) -> Double): Double? {
    val reference = dayReferenceIndex(size, intervalMs, openTimeMs)
    if (reference < 0) return null
    val base = close(reference)
    if (base == 0.0) return null
    return (close(size - 1) / base - 1) * 100
}

/** The index of the reference candle of [dayChangePercent], or -1 without one. */
fun dayReferenceIndex(size: Int, intervalMs: Long, openTimeMs: (Int) -> Long): Int {
    if (size == 0) return -1
    val target = openTimeMs(size - 1) - DAY_MS
    var lo = 0
    var hi = size - 1
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (openTimeMs(mid) <= target) {
            found = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    if (found < 0 || target - openTimeMs(found) >= intervalMs) return -1
    return found
}
