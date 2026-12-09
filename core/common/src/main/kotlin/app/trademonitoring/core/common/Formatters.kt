package app.trademonitoring.core.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Price formatting. The number of decimals follows the magnitude, so both BTC (67 123.45)
 * and a micro-priced token (0.00001234) stay readable. Not thread-safe per instance, so create one per use.
 */
object PriceFormatter {
    fun format(price: Double, locale: Locale): String {
        if (price.isNaN() || price.isInfinite()) return "—"
        val symbols = DecimalFormatSymbols(locale)
        val abs = kotlin.math.abs(price)
        val decimals = when {
            abs == 0.0 -> 2
            abs >= 1_000 -> 2
            abs >= 1 -> 4
            abs >= 0.01 -> 5
            else -> 8
        }
        val rounded = BigDecimal.valueOf(price).setScale(decimals, RoundingMode.HALF_EVEN)
        return DecimalFormat("#,##0." + "0".repeat(decimals), symbols).format(rounded)
    }

    /** Change in percent with an explicit sign, e.g. `+1.23%`, `−0.50%` (a real minus sign). */
    fun formatPercent(percent: Double, locale: Locale): String {
        if (percent.isNaN() || percent.isInfinite()) return "—"
        val symbols = DecimalFormatSymbols(locale)
        val body = DecimalFormat("0.00", symbols).format(kotlin.math.abs(percent))
        val sign = when {
            percent > 0 -> "+"
            percent < 0 -> "−"
            else -> ""
        }
        return "$sign$body%"
    }
}

/** Date and time formatting for chart axes and news. All formats take the zone explicitly. */
object DateFormatters {
    fun time(epochMs: Long, zone: ZoneId, locale: Locale): String =
        DateTimeFormatter.ofPattern("HH:mm", locale).withZone(zone).format(Instant.ofEpochMilli(epochMs))

    fun date(epochMs: Long, zone: ZoneId, locale: Locale): String =
        DateTimeFormatter.ofPattern("d MMM", locale).withZone(zone).format(Instant.ofEpochMilli(epochMs))

    fun dateTime(epochMs: Long, zone: ZoneId, locale: Locale): String =
        DateTimeFormatter.ofPattern("d MMM, HH:mm", locale).withZone(zone).format(Instant.ofEpochMilli(epochMs))
}
