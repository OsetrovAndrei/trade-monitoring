package app.trademonitoring.core.domain.indicators

/** Relative strength index with Wilder smoothing; the first value needs [period] + 1 closes. */
class Rsi(val period: Int = 14) : Indicator<Double> {
    init {
        require(period >= 1) { "period must be >= 1" }
    }

    private var prev = Double.NaN
    private var changes = 0
    private var avgGain = 0.0 // running sum until [period] changes are seen, then Wilder average
    private var avgLoss = 0.0

    override val warmUp: Int get() = period + 1

    override fun add(close: Double): Double {
        val result = preview(close)
        if (!prev.isNaN()) {
            val change = close - prev
            val gain = maxOf(change, 0.0)
            val loss = maxOf(-change, 0.0)
            if (changes < period) {
                avgGain += gain
                avgLoss += loss
                changes++
                if (changes == period) {
                    avgGain /= period
                    avgLoss /= period
                }
            } else {
                avgGain = (avgGain * (period - 1) + gain) / period
                avgLoss = (avgLoss * (period - 1) + loss) / period
            }
        }
        prev = close
        return result
    }

    override fun preview(close: Double): Double {
        if (prev.isNaN() || changes + 1 < period) return Double.NaN
        val change = close - prev
        val gain = maxOf(change, 0.0)
        val loss = maxOf(-change, 0.0)
        val g: Double
        val l: Double
        if (changes + 1 == period) {
            g = (avgGain + gain) / period
            l = (avgLoss + loss) / period
        } else {
            g = (avgGain * (period - 1) + gain) / period
            l = (avgLoss * (period - 1) + loss) / period
        }
        return when {
            l == 0.0 -> if (g == 0.0) 50.0 else 100.0
            else -> 100.0 - 100.0 / (1.0 + g / l)
        }
    }
}
