package app.trademonitoring.core.charts.scale

/** One candle as the chart engine sees it. [timeMs] is the candle open time in UTC milliseconds. */
data class ChartCandle(
    val timeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0,
)

/** A news marker drawn on the time axis of a chart. [id] is handed back when the marker is tapped. */
data class NewsMarker(val id: String, val timeMs: Long)

/** What the crosshair points at: a time and, when the finger is inside the plot, the price under it. */
data class ChartCrosshair(val timeMs: Long, val price: Double? = null)

enum class ChartType { Candles, Bars, Line, Area }
