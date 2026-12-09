package app.trademonitoring.core.domain.indicators

/**
 * Exponential moving average with alpha = 2 / (period + 1), seeded with the simple
 * average of the first [period] closes (the usual charting convention).
 */
class Ema(val period: Int) : Indicator<Double> {
    init {
        require(period >= 1) { "period must be >= 1" }
    }

    private val alpha = 2.0 / (period + 1)
    private var count = 0
    private var seedSum = 0.0
    private var value = Double.NaN

    override val warmUp: Int get() = period

    override fun add(close: Double): Double {
        val result = preview(close)
        if (count < period) {
            seedSum += close
            count++
        }
        value = result
        return result
    }

    override fun preview(close: Double): Double = when {
        count + 1 < period -> Double.NaN
        count + 1 == period -> (seedSum + close) / period
        else -> value + alpha * (close - value)
    }
}
