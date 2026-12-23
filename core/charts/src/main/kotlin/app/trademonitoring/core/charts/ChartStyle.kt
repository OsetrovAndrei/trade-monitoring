package app.trademonitoring.core.charts

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Everything the chart paints with. The engine has no colors of its own: the caller derives them from the theme
 * (`core:designsystem`), so the chart follows theme switches.
 */
@Immutable
data class ChartColors(
    val up: Color,
    val down: Color,
    val line: Color,
    val grid: Color,
    val axisText: Color,
    val crosshair: Color,
    val crosshairLabelBackground: Color,
    val crosshairLabelText: Color,
    val marker: Color,
    /** Dashed level lines in indicator panes (RSI 30 and 70, MACD 0). */
    val level: Color = grid,
    /** Opacity of the volume bars below the price plot. */
    val volumeAlpha: Float = 0.35f,
)

/** Turns numbers into text, so the chart knows nothing about locales, currencies or the time zone. */
@Immutable
data class ChartFormatters(
    /** Price axis labels and the crosshair price. */
    val price: (Double) -> String,
    /** Time axis labels (UTC milliseconds). */
    val axisTime: (Long) -> String,
    /** The time label of the crosshair, usually more precise than [axisTime]. */
    val crosshairTime: (Long) -> String = axisTime,
    /** The zone the time marks align to: day marks fall on its midnight. Use the zone [axisTime] formats in. */
    val zone: ZoneId = ZoneOffset.UTC,
) {
    companion object {
        private val DAY = DateTimeFormatter.ofPattern("dd.MM", Locale.US).withZone(ZoneOffset.UTC)
        private val MINUTE = DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(ZoneOffset.UTC)
        private val FULL = DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale.US).withZone(ZoneOffset.UTC)

        /** UTC times and prices with a precision that follows the magnitude. For previews and tests. */
        val Default = ChartFormatters(
            price = { v ->
                val decimals = when {
                    v >= 100 -> 2
                    v >= 1 -> 4
                    else -> 6
                }
                String.format(Locale.US, "%.${decimals}f", v)
            },
            axisTime = { t -> if (Math.floorMod(t, 86_400_000L) == 0L) DAY.format(Instant.ofEpochMilli(t)) else MINUTE.format(Instant.ofEpochMilli(t)) },
            crosshairTime = { t -> FULL.format(Instant.ofEpochMilli(t)) },
        )
    }
}
