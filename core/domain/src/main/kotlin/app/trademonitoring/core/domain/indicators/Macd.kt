package app.trademonitoring.core.domain.indicators

/** One MACD bar. All fields are [Double.NaN] until their warm-up ends. */
data class MacdValue(val macd: Double, val signal: Double, val histogram: Double) {
    companion object {
        val NONE = MacdValue(Double.NaN, Double.NaN, Double.NaN)
    }
}

/**
 * MACD: EMA([fast]) - EMA([slow]), a signal EMA of that line and the histogram between them.
 * The signal line is seeded with the simple average of the first [signalPeriod] MACD values.
 */
class Macd(
    val fast: Int = 12,
    val slow: Int = 26,
    val signalPeriod: Int = 9,
) : Indicator<MacdValue> {
    init {
        require(fast in 1 until slow) { "fast must be in 1 until slow" }
        require(signalPeriod >= 1) { "signalPeriod must be >= 1" }
    }

    private val fastEma = Ema(fast)
    private val slowEma = Ema(slow)
    private val signalEma = Ema(signalPeriod)

    override val warmUp: Int get() = slow + signalPeriod - 1

    override fun add(close: Double): MacdValue {
        val line = fastEma.add(close) - slowEma.add(close)
        if (line.isNaN()) return MacdValue.NONE
        return build(line, signalEma.add(line))
    }

    override fun preview(close: Double): MacdValue {
        val line = fastEma.preview(close) - slowEma.preview(close)
        if (line.isNaN()) return MacdValue.NONE
        return build(line, signalEma.preview(line))
    }

    private fun build(line: Double, signal: Double) = MacdValue(line, signal, line - signal)
}
