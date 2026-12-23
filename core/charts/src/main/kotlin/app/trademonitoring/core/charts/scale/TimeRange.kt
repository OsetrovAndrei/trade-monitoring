package app.trademonitoring.core.charts.scale

import kotlin.math.roundToLong

/** The visible time window of a chart, UTC milliseconds. Pure math: pan, zoom and clamping. */
data class TimeRange(val fromMs: Long, val toMs: Long) {
    init {
        require(toMs > fromMs) { "Empty time range: $fromMs..$toMs" }
    }

    val widthMs: Long get() = toMs - fromMs

    fun panBy(deltaMs: Long): TimeRange = TimeRange(fromMs + deltaMs, toMs + deltaMs)

    /**
     * Zooms by [factor] (above 1 zooms in) keeping the point at [anchorMs] at the same relative position.
     * The new width stays within [minWidthMs]..[maxWidthMs].
     */
    fun zoomAround(factor: Double, anchorMs: Long, minWidthMs: Long, maxWidthMs: Long): TimeRange {
        require(factor > 0.0) { "factor must be positive" }
        val newWidth = (widthMs / factor).roundToLong().coerceIn(minWidthMs, maxOf(minWidthMs, maxWidthMs))
        val anchorFraction = (anchorMs - fromMs).toDouble() / widthMs
        val newFrom = anchorMs - (anchorFraction * newWidth).roundToLong()
        return TimeRange(newFrom, newFrom + newWidth)
    }

    /** Shifts the range (keeping its width) so that it stays within [minFromMs]..[maxToMs] when it fits there. */
    fun shiftInto(minFromMs: Long, maxToMs: Long): TimeRange {
        var from = fromMs
        if (from + widthMs > maxToMs) from = maxToMs - widthMs
        if (from < minFromMs) from = minFromMs
        return if (from == fromMs) this else TimeRange(from, from + widthMs)
    }
}

/**
 * The pan limit of a chart over candles from [firstMs] to [lastMs]: at most half a screen empty before the oldest and
 * a tenth after the newest. When the data is too short for both, it stays at the right edge.
 */
fun TimeRange.clampToData(firstMs: Long, lastMs: Long): TimeRange {
    val to = toMs.coerceAtLeast(firstMs + widthMs / 2).coerceAtMost(lastMs + widthMs / 10)
    return if (to == toMs) this else TimeRange(to - widthMs, to)
}

/** Maps time to the x coordinate inside a plot [widthPx] wide and back. */
class TimeScale(val range: TimeRange, val widthPx: Float) {
    fun xOf(timeMs: Long): Float = ((timeMs - range.fromMs).toDouble() / range.widthMs * widthPx).toFloat()

    fun timeAt(x: Float): Long = range.fromMs + (x.toDouble() / widthPx * range.widthMs).roundToLong()

    /** Width of [intervalMs] in pixels. */
    fun widthOf(intervalMs: Long): Float = (intervalMs.toDouble() / range.widthMs * widthPx).toFloat()
}
