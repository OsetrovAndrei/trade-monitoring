package app.trademonitoring.core.domain.indicators

/** Simple moving average of the last [period] closes. */
class Sma(val period: Int) : Indicator<Double> {
    init {
        require(period >= 1) { "period must be >= 1" }
    }

    private val window = DoubleArray(period)
    private var count = 0
    private var next = 0
    private var sum = 0.0

    override val warmUp: Int get() = period

    override fun add(close: Double): Double {
        val result = preview(close)
        if (count == period) sum -= window[next] else count++
        sum += close
        window[next] = close
        next = (next + 1) % period
        return result
    }

    override fun preview(close: Double): Double {
        if (count + 1 < period) return Double.NaN
        val dropped = if (count == period) window[next] else 0.0
        return (sum - dropped + close) / period
    }
}
