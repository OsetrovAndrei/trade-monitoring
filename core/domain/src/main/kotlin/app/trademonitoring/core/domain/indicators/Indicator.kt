package app.trademonitoring.core.domain.indicators

/**
 * An indicator computed one close at a time.
 *
 * [add] commits a finished bar and returns its value. [preview] returns the value the
 * bar would have with [close] as its close, without changing any state, so a still-forming
 * candle can be redrawn on every tick at O(1) cost. Values before the warm-up period ends
 * are [Double.NaN].
 */
interface Indicator<T> {
    /** Number of closes needed before the first real value. */
    val warmUp: Int

    fun add(close: Double): T

    fun preview(close: Double): T
}

/** Runs a fresh-state [Indicator] over [closes] and returns one value per close. */
fun <T> Indicator<T>.series(closes: DoubleArray): List<T> = closes.map { add(it) }
