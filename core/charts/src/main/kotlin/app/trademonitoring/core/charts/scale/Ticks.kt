package app.trademonitoring.core.charts.scale

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Round price levels (steps of 1, 2 or 5 times a power of ten) inside [range], at most about [maxCount]. */
fun niceTicks(range: PriceRange, maxCount: Int): List<Double> {
    if (maxCount < 1) return emptyList()
    val raw = range.span / maxCount
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).map { it * magnitude }.first { it >= raw }
    val first = ceil(range.min / step).toLong()
    val last = floor(range.max / step).toLong()
    // Multiplying the index (not adding the step) keeps the levels free of accumulated rounding error.
    return (first..last).map { cleanUp(it * step, step) }
}

private fun cleanUp(value: Double, step: Double): Double {
    val digits = (-floor(log10(step))).toInt().coerceIn(0, 12)
    val scale = 10.0.pow(digits)
    return Math.round(value * scale) / scale + 0.0 // + 0.0 turns -0.0 into 0.0
}

private val TIME_STEPS_MS = longArrayOf(
    60_000L, 300_000L, 900_000L, 1_800_000L, 3_600_000L, 10_800_000L, 21_600_000L, 43_200_000L,
    86_400_000L, 172_800_000L, 604_800_000L, 2_592_000_000L,
)

/**
 * Times (UTC milliseconds) inside [range] at a round step, at most about [maxCount]. The steps are aligned to the epoch
 * shifted by [offsetMs], the viewer's UTC offset, so day marks fall on local midnight and hour marks on local hours.
 */
fun timeTicks(range: TimeRange, maxCount: Int, offsetMs: Long = 0): List<Long> {
    if (maxCount < 1) return emptyList()
    val raw = range.widthMs.toDouble() / maxCount
    val step = TIME_STEPS_MS.firstOrNull { it >= raw } ?: TIME_STEPS_MS.last()
    val first = Math.floorDiv(range.fromMs + offsetMs + step - 1, step)
    val last = Math.floorDiv(range.toMs + offsetMs, step)
    return (first..last).map { it * step - offsetMs }
}
