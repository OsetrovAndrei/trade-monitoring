package app.trademonitoring.feature.chart

import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.domain.indicators.Ema
import app.trademonitoring.core.domain.indicators.Indicator
import app.trademonitoring.core.domain.indicators.Macd
import app.trademonitoring.core.domain.indicators.Rsi
import app.trademonitoring.core.domain.indicators.Sma

/** The indicators a slot can show, with the periods of the design (MA 10, EMA 21, RSI 14, MACD 12 26 9). */
enum class ChartIndicator {
    SMA,
    EMA,
    RSI,
    MACD,
    ;

    companion object {
        const val SMA_PERIOD = 10
        const val EMA_PERIOD = 21
        const val RSI_PERIOD = 14
        const val MACD_FAST = 12
        const val MACD_SLOW = 26
        const val MACD_SIGNAL = 9
    }
}

/**
 * Indicator values aligned with the candles: index i belongs to candle i, NaN where there is no value (warm-up).
 * A series is null when its indicator is off. The arrays are never changed after they are handed out.
 */
class IndicatorValues(
    val sma: DoubleArray? = null,
    val ema: DoubleArray? = null,
    val rsi: DoubleArray? = null,
    val macd: MacdSeries? = null,
) {
    companion object {
        val NONE = IndicatorValues()
    }
}

class MacdSeries(val macd: DoubleArray, val signal: DoubleArray, val histogram: DoubleArray)

/**
 * Computes the indicators of a growing candle series incrementally. Each [compute] call takes the whole series; when it
 * is the previous one with the last candle updated or new candles appended, only those are processed (the committed
 * candles keep their state and the forming one is previewed). Anything else, such as history prepended by scroll-back
 * or a corrected earlier candle, starts over, which is O(n) and still cheap.
 *
 * Not thread-safe: one instance per series, used from one coroutine at a time.
 */
class IndicatorCalculator {
    private val tracks = HashMap<ChartIndicator, Track<*>>()

    private var revision = 0

    /**
     * [revision] tells of changes that cannot be seen from the candles alone (see [CandleSeries.revision]): a new value
     * starts every indicator over.
     */
    fun compute(candles: List<ChartCandle>, enabled: Set<ChartIndicator>, revision: Int = 0): IndicatorValues {
        if (revision != this.revision) {
            tracks.clear()
            this.revision = revision
        }
        tracks.keys.retainAll(enabled)
        if (candles.isEmpty() || enabled.isEmpty()) return IndicatorValues.NONE
        fun <T> track(kind: ChartIndicator, create: () -> Indicator<T>): Track<T> {
            @Suppress("UNCHECKED_CAST")
            return tracks.getOrPut(kind) { Track(create) } as Track<T>
        }
        return IndicatorValues(
            sma = if (ChartIndicator.SMA in enabled) track(ChartIndicator.SMA) { Sma(ChartIndicator.SMA_PERIOD) }.run(candles).toDoubles() else null,
            ema = if (ChartIndicator.EMA in enabled) track(ChartIndicator.EMA) { Ema(ChartIndicator.EMA_PERIOD) }.run(candles).toDoubles() else null,
            rsi = if (ChartIndicator.RSI in enabled) track(ChartIndicator.RSI) { Rsi(ChartIndicator.RSI_PERIOD) }.run(candles).toDoubles() else null,
            macd = if (ChartIndicator.MACD in enabled) {
                val values = track(ChartIndicator.MACD) {
                    Macd(ChartIndicator.MACD_FAST, ChartIndicator.MACD_SLOW, ChartIndicator.MACD_SIGNAL)
                }.run(candles)
                MacdSeries(
                    macd = DoubleArray(values.size) { values[it].macd },
                    signal = DoubleArray(values.size) { values[it].signal },
                    histogram = DoubleArray(values.size) { values[it].histogram },
                )
            } else {
                null
            },
        )
    }

    private fun List<Double>.toDoubles(): DoubleArray = DoubleArray(size) { this[it] }

    /** One indicator over the series: committed values for every candle but the last, which is previewed. */
    private class Track<T>(private val create: () -> Indicator<T>) {
        private var indicator: Indicator<T> = create()
        private val committed = ArrayList<T>()
        private var firstTimeMs = Long.MIN_VALUE
        private var lastCommittedTimeMs = Long.MIN_VALUE
        private var lastCommittedClose = Double.NaN

        fun run(candles: List<ChartCandle>): List<T> {
            if (!continues(candles)) reset(candles.first().timeMs)
            val lastIndex = candles.lastIndex
            for (i in committed.size until lastIndex) {
                val candle = candles[i]
                committed += indicator.add(candle.close)
                lastCommittedTimeMs = candle.timeMs
                lastCommittedClose = candle.close
            }
            val result = ArrayList<T>(candles.size)
            result.addAll(committed)
            result += indicator.preview(candles[lastIndex].close)
            return result
        }

        /** True when [candles] extend what is committed: same start, and the last committed candle is unchanged. */
        private fun continues(candles: List<ChartCandle>): Boolean {
            if (candles.first().timeMs != firstTimeMs) return false
            val n = committed.size
            if (n == 0) return true
            if (candles.size <= n) return false // shorter than what was committed: something was dropped
            val last = candles[n - 1]
            return last.timeMs == lastCommittedTimeMs && last.close == lastCommittedClose
        }

        private fun reset(firstTimeMs: Long) {
            indicator = create()
            committed.clear()
            this.firstTimeMs = firstTimeMs
            lastCommittedTimeMs = Long.MIN_VALUE
            lastCommittedClose = Double.NaN
        }
    }
}
