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
         * Fits the candles at [indices] (all of them by default): wicks for candles and bars,
         * closes for line and area. [lines] are series drawn over the price (one value per candle, NaN for none, e.g.
         * moving averages); their finite values at [indices] are fitted too. [padding] is added above and below as a
         * fraction of the span. A flat series gets a window around its price, so the scale is never empty.
         * Returns null for no candles.
         */
        fun fit(
            candles: List<ChartCandle>,
            type: ChartType,
            padding: Double = 0.08,
            indices: IntRange = candles.indices,
            lines: List<DoubleArray> = emptyList(),
        ): PriceRange? {
            if (indices.isEmpty()) return null
            var lo = Double.POSITIVE_INFINITY
            var hi = Double.NEGATIVE_INFINITY
            val wicks = type == ChartType.Candles || type == ChartType.Bars
            for (i in indices) {
                val c = candles[i]
                lo = minOf(lo, if (wicks) c.low else c.close)
                hi = maxOf(hi, if (wicks) c.high else c.close)
            }
            for (values in lines) {
                for (i in indices) {
                    val v = values.getOrNull(i) ?: continue
                    if (!v.isFinite()) continue
                    lo = minOf(lo, v)
                    hi = maxOf(hi, v)
                }
            }
            if (!lo.isFinite() || !hi.isFinite()) return null
            return around(lo, hi, padding)
        }

        /** [lo]..[hi] widened by [padding] of the span on both sides; a flat window gets a margin around its value. */
        fun around(lo: Double, hi: Double, padding: Double = 0.08): PriceRange {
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
