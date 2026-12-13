package app.trademonitoring.core.charts.scale

/** The share of the main plot height that the volume bars take when they are shown. */
internal const val VOLUME_SHARE = 0.2f

/** The share of the plot height one indicator pane takes. */
internal const val PANE_SHARE = 0.18f

/** All panes together never take more than this share of the plot height, so the price stays readable. */
internal const val MAX_PANES_SHARE = 0.5f

/**
 * Splits the plot vertically (the plot is the chart without its axes, [plotHeight] tall, 0 at the top):
 * the main plot with the price (and the volume bars at its bottom) on top, then [paneCount] indicator panes,
 * each starting with a gap of [paneGap] that separates it from what is above.
 */
internal class ChartLayout(
    val plotHeight: Float,
    showVolume: Boolean,
    val paneCount: Int,
    private val paneGap: Float = 0f,
) {
    init {
        require(paneCount >= 0) { "paneCount must not be negative" }
    }

    /** The height of one pane, its gap included. */
    val paneSlot: Float = if (paneCount == 0) 0f else plotHeight * minOf(PANE_SHARE, MAX_PANES_SHARE / paneCount)

    /** The height of the main plot: price and volume. */
    val mainHeight: Float = plotHeight - paneSlot * paneCount

    /** The height of the price part of the main plot; the volume bars sit below it. */
    val priceHeight: Float = if (showVolume) mainHeight * (1 - VOLUME_SHARE) else mainHeight

    /** The top edge of the drawing area of pane [index] (below its gap). */
    fun paneTop(index: Int): Float {
        require(index in 0 until paneCount) { "No pane $index" }
        return mainHeight + paneSlot * index + paneGap.coerceAtMost(paneSlot / 2)
    }

    /** The height of the drawing area of a pane. */
    val paneHeight: Float = (paneSlot - paneGap.coerceAtMost(paneSlot / 2)).coerceAtLeast(0f)

    /** The pane that contains [y], or null when [y] is in the main plot or outside the plot. */
    fun paneAt(y: Float): Int? {
        if (paneCount == 0 || y < mainHeight || y > plotHeight) return null
        return ((y - mainHeight) / paneSlot).toInt().coerceAtMost(paneCount - 1)
    }
}

/**
 * Fits the finite values of [series] at [indices] (NaN means no value), plus [include] (e.g. a zero level, so it stays in
 * view). [padding] is added above and below as a fraction of the span; a flat series gets a window around its value.
 * Returns null when there is no finite value at all.
 */
internal fun fitValues(
    series: List<DoubleArray>,
    indices: IntRange,
    padding: Double = 0.08,
    include: List<Double> = emptyList(),
): PriceRange? {
    var lo = Double.POSITIVE_INFINITY
    var hi = Double.NEGATIVE_INFINITY
    var any = false
    for (values in series) {
        if (indices.isEmpty()) break
        val from = indices.first.coerceAtLeast(0)
        val to = indices.last.coerceAtMost(values.lastIndex)
        for (i in from..to) {
            val v = values[i]
            if (!v.isFinite()) continue
            any = true
            if (v < lo) lo = v
            if (v > hi) hi = v
        }
    }
    if (!any) return null
    for (v in include) {
        if (!v.isFinite()) continue
        lo = minOf(lo, v)
        hi = maxOf(hi, v)
    }
    return PriceRange.around(lo, hi, padding)
}
