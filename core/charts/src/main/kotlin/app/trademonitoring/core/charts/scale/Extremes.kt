package app.trademonitoring.core.charts.scale

/** The highest and the lowest price among the candles on screen. */
internal data class PriceExtremes(val high: Double, val low: Double)

/**
 * The extremes of the candles at [indices], as the chart draws them: wicks for candles and bars, closes for line and
 * area. Null for no candles.
 */
internal fun priceExtremes(candles: List<ChartCandle>, type: ChartType, indices: IntRange): PriceExtremes? {
    if (indices.isEmpty()) return null
    val wicks = type == ChartType.Candles || type == ChartType.Bars
    var high = Double.NEGATIVE_INFINITY
    var low = Double.POSITIVE_INFINITY
    for (i in indices) {
        val c = candles[i]
        high = maxOf(high, if (wicks) c.high else c.close)
        low = minOf(low, if (wicks) c.low else c.close)
    }
    return PriceExtremes(high, low)
}

/**
 * The top edges of the max and min labels, each [labelHeight] tall: centered on [highY] and [lowY], kept inside
 * 0..[height] and apart from each other (the max stays above).
 */
internal fun extremeLabelTops(highY: Float, lowY: Float, labelHeight: Float, height: Float): Pair<Float, Float> {
    val last = (height - labelHeight).coerceAtLeast(0f)
    var high = (highY - labelHeight / 2).coerceIn(0f, last)
    var low = (lowY - labelHeight / 2).coerceIn(0f, last)
    if (low - high < labelHeight) {
        high = ((high + low - labelHeight) / 2).coerceIn(0f, (last - labelHeight).coerceAtLeast(0f))
        low = high + labelHeight
    }
    return high to low
}
