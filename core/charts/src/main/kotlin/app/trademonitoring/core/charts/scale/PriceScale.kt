package app.trademonitoring.core.charts.scale

import kotlin.math.abs

/** The visible price window. [max] is above [min]. */
data class PriceRange(val min: Double, val max: Double) {
    init {
        require(max > min) { "Empty price range: $min..$max" }
    }

    val span: Double get() = max - min

    companion object {
        /**
         * Fits the visible [candles] (all of the series when [candles] is a slice): wicks for candles and bars,
         * closes for line and area. [padding] is added above and below as a fraction of the span.
         * A flat series gets a window around its price, so the scale is never empty. Returns null for no candles.
         */
        fun fit(candles: List<ChartCandle>, type: ChartType, padding: Double = 0.08): PriceRange? {
            if (candles.isEmpty()) return null
            var lo = Double.POSITIVE_INFINITY
            var hi = Double.NEGATIVE_INFINITY
            val wicks = type == ChartType.Candles || type == ChartType.Bars
            for (c in candles) {
                lo = minOf(lo, if (wicks) c.low else c.close)
                hi = maxOf(hi, if (wicks) c.high else c.close)
            }
            if (!lo.isFinite() || !hi.isFinite()) return null
            val span = hi - lo
            if (span <= 0.0) {
                val half = maxOf(abs(hi) * 0.005, 0.5)
                return PriceRange(lo - half, hi + half)
            }
            return PriceRange(lo - span * padding, hi + span * padding)
        }
    }
}

/** Maps price to the y coordinate of a plot [heightPx] tall (0 at the top) and back. */
class PriceScale(val range: PriceRange, val heightPx: Float) {
    fun yOf(price: Double): Float = (heightPx - (price - range.min) / range.span * heightPx).toFloat()

    fun priceAt(y: Float): Double = range.min + (heightPx - y) / heightPx * range.span
}
