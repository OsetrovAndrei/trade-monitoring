package app.trademonitoring.core.charts.scale

/** On a refit, the room added beyond the value that left the range, as a fraction of the new span. */
private const val HEADROOM = 0.2

/**
 * How far a fitted range may reach past the held one. A fitted range has free room around its values
 * ([PriceRange.around]), so with this much of an overlap the values themselves are still inside.
 */
private const val PADDING_SLACK = 0.05

/** Values that take less than this share of the held range get a new one, so a hold never leaves a chart flat. */
private const val MIN_FILL = 0.5

/**
 * Keeps a value scale still while a live candle grows. A scale fitted anew on every tick moves every candle of the chart
 * each time the newest one sets another high or low, which at a high zoom is much of the time.
 *
 * Within one view the held range stays while the values fit into it. Once they do not, it is refitted with [HEADROOM] on
 * that side, so a running price moves the chart in a few steps, not on every trade. A new view ([scaleView]) is always
 * fitted exactly.
 */
internal class SteadyRange(private val slack: Double = PADDING_SLACK) {
    private var view: Any? = null
    private var held: PriceRange? = null

    /** The range to draw with. [fitted] is the exact one for the values now; [view] is what [scaleView] gives. */
    fun next(view: Any, fitted: PriceRange?): PriceRange? {
        val current = held.takeIf { this.view == view }
        this.view = view
        held = when {
            fitted == null -> null
            current == null || fitted.span < current.span * MIN_FILL -> fitted
            else -> widen(current, fitted)
        }
        return held
    }

    private fun widen(current: PriceRange, fitted: PriceRange): PriceRange {
        val below = fitted.min < current.min - fitted.span * slack
        val above = fitted.max > current.max + fitted.span * slack
        if (!below && !above) return current
        val room = fitted.span * HEADROOM
        return PriceRange(
            min = if (below) fitted.min - room else minOf(current.min, fitted.min),
            max = if (above) fitted.max + room else maxOf(current.max, fitted.max),
        )
    }
}

/**
 * Equal while only the newest of [candles] changes and the chart shows the same [range]. Anything else (a pan, a zoom, a
 * new candle, history that loads in parts) is another view, so its scales take no room left over from before.
 */
internal fun scaleView(candles: List<ChartCandle>, range: TimeRange): Any =
    listOf(range, candles.size, candles.firstOrNull()?.timeMs, candles.getOrNull(candles.size - 2))

/** The held scales of one chart: the price, the volume bars and the indicator panes. */
internal class SteadyScales {
    private val price = SteadyRange()
    private val volume = SteadyRange(slack = 0.0) // the highest bar fills the volume scale, there is no room above it
    private val panes = mutableMapOf<String, SteadyRange>()

    fun price(view: Any, fitted: PriceRange?): PriceRange? = price.next(view, fitted)

    fun volumeMax(view: Any, max: Double): Double =
        volume.next(view, if (max > 0.0) PriceRange(0.0, max) else null)?.max ?: 0.0

    fun pane(id: String, view: Any, fitted: PriceRange?): PriceRange? =
        panes.getOrPut(id) { SteadyRange() }.next(view, fitted)
}
