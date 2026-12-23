package app.trademonitoring.feature.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import app.trademonitoring.core.charts.ChartColors
import app.trademonitoring.core.charts.ChartFormatters
import app.trademonitoring.core.charts.ChartHistogram
import app.trademonitoring.core.charts.ChartLine
import app.trademonitoring.core.charts.ChartPane
import app.trademonitoring.core.charts.scale.PriceRange
import app.trademonitoring.core.common.DateFormatters
import app.trademonitoring.core.common.PriceFormatter
import app.trademonitoring.core.designsystem.theme.TmColors
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.model.Timeframe
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

private const val DAY_MS = 86_400_000L
private val RSI_RANGE = PriceRange(0.0, 100.0)
private val RSI_LEVELS = listOf(30.0, 70.0)
private val RSI_BAND = 30.0..70.0
private val MACD_LEVELS = listOf(0.0)
private val RSI_FORMAT: (Double) -> String = { it.toInt().toString() }

/** What the chart paints with: theme colors and locale-aware formatters, remembered so the chart cache stays valid. */
@Immutable
internal class ChartSlotStyle(
    val colors: ChartColors,
    val formatters: ChartFormatters,
    val theme: TmColors,
    val indicatorNames: Map<ChartIndicator, String>,
    val locale: Locale,
)

@Composable
internal fun rememberChartStyle(timeframe: Timeframe): ChartSlotStyle {
    val theme = TmTheme.colors
    val locale = currentLocale()
    val names = ChartIndicator.entries.associateWith { indicatorName(it) }
    return remember(theme, locale, timeframe, names) {
        ChartSlotStyle(
            colors = chartColors(theme),
            formatters = chartFormatters(locale, timeframe, ZoneId.systemDefault()),
            theme = theme,
            indicatorNames = names,
            locale = locale,
        )
    }
}

internal fun chartColors(theme: TmColors) = ChartColors(
    up = theme.market.up,
    down = theme.market.down,
    line = theme.chart.line,
    grid = theme.chart.grid,
    axisText = theme.text.tertiary,
    crosshair = theme.text.secondary,
    crosshairLabelBackground = theme.text.primary,
    crosshairLabelText = theme.text.onAccent,
    marker = theme.accent.base,
    level = theme.chart.level,
)

internal fun chartFormatters(locale: Locale, timeframe: Timeframe, zone: ZoneId): ChartFormatters {
    val daily = timeframe.millis >= DAY_MS
    return ChartFormatters(
        price = { PriceFormatter.format(it, locale) },
        axisTime = { t ->
            // Intraday axes show the time, and the date where a day starts.
            val midnight = Instant.ofEpochMilli(t).atZone(zone).toLocalTime() == LocalTime.MIDNIGHT
            if (daily || midnight) DateFormatters.date(t, zone, locale) else DateFormatters.time(t, zone, locale)
        },
        crosshairTime = { t -> if (daily) DateFormatters.date(t, zone, locale) else DateFormatters.dateTime(t, zone, locale) },
        zone = zone,
    )
}

@Composable
internal fun indicatorName(indicator: ChartIndicator): String = when (indicator) {
    ChartIndicator.SMA -> stringResource(R.string.chart_indicator_sma, ChartIndicator.SMA_PERIOD)
    ChartIndicator.EMA -> stringResource(R.string.chart_indicator_ema, ChartIndicator.EMA_PERIOD)
    ChartIndicator.RSI -> stringResource(R.string.chart_indicator_rsi, ChartIndicator.RSI_PERIOD)
    ChartIndicator.MACD -> stringResource(
        R.string.chart_indicator_macd,
        ChartIndicator.MACD_FAST,
        ChartIndicator.MACD_SLOW,
        ChartIndicator.MACD_SIGNAL,
    )
}

/** One entry of the legend over the price: an indicator name with its value. */
@Immutable
internal class LegendEntry(val text: String, val color: Color)

/** The indicator part of a chart: lines over the price, panes below it and the legend for the lines. */
@Immutable
internal class IndicatorDrawing(
    val lines: List<ChartLine>,
    val panes: List<ChartPane>,
    val legend: List<LegendEntry>,
) {
    companion object {
        val NONE = IndicatorDrawing(emptyList(), emptyList(), emptyList())
    }
}

/**
 * Turns the computed indicator values into what the chart draws. [legendIndex] is the candle whose values the legend
 * and the pane labels show (the crosshair's, or the last).
 */
@Composable
internal fun rememberIndicatorDrawing(values: IndicatorValues, legendIndex: Int, style: ChartSlotStyle): IndicatorDrawing =
    remember(values, legendIndex, style) { indicatorDrawing(values, legendIndex, style) }

internal fun indicatorDrawing(values: IndicatorValues, legendIndex: Int, style: ChartSlotStyle): IndicatorDrawing {
    if (values === IndicatorValues.NONE) return IndicatorDrawing.NONE
    val chart = style.theme.chart
    val market = style.theme.market
    val price = style.formatters.price
    fun DoubleArray.at(i: Int): Double = getOrNull(i) ?: Double.NaN
    fun label(name: String?, vararg v: Double): String =
        listOfNotNull(name).plus(v.filter { it.isFinite() }.map(price)).joinToString("  ")

    val lines = ArrayList<ChartLine>(2)
    val legend = ArrayList<LegendEntry>(2)
    values.sma?.let {
        lines += ChartLine("sma", it, chart.ma)
        legend += LegendEntry(label(style.indicatorNames[ChartIndicator.SMA], it.at(legendIndex)), chart.ma)
    }
    values.ema?.let {
        lines += ChartLine("ema", it, chart.ema)
        legend += LegendEntry(label(style.indicatorNames[ChartIndicator.EMA], it.at(legendIndex)), chart.ema)
    }
    val panes = ArrayList<ChartPane>(2)
    values.rsi?.let { rsi ->
        val v = rsi.at(legendIndex)
        panes += ChartPane(
            id = "rsi",
            lines = listOf(ChartLine("rsi", rsi, chart.rsi)),
            range = RSI_RANGE,
            levels = RSI_LEVELS,
            band = RSI_BAND,
            bandColor = chart.rsiBand,
            label = listOfNotNull(style.indicatorNames[ChartIndicator.RSI], v.takeIf { it.isFinite() }?.let { String.format(style.locale, "%.1f", it) })
                .joinToString("  "),
            format = RSI_FORMAT,
        )
    }
    values.macd?.let { macd ->
        panes += ChartPane(
            id = "macd",
            lines = listOf(ChartLine("macd", macd.macd, chart.macd), ChartLine("signal", macd.signal, chart.macdSignal)),
            histogram = ChartHistogram(macd.histogram, market.upFill, market.downFill),
            levels = MACD_LEVELS,
            label = label(style.indicatorNames[ChartIndicator.MACD], macd.macd.at(legendIndex), macd.signal.at(legendIndex)),
            format = price,
        )
    }
    return IndicatorDrawing(lines, panes, legend)
}
