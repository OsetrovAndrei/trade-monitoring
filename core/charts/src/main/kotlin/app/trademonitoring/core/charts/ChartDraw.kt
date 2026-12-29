package app.trademonitoring.core.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartLayout
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.PriceExtremes
import app.trademonitoring.core.charts.scale.extremeLabelTops
import app.trademonitoring.core.charts.scale.priceExtremes
import app.trademonitoring.core.charts.scale.NewsMarker
import app.trademonitoring.core.charts.scale.PriceRange
import app.trademonitoring.core.charts.scale.PriceScale
import app.trademonitoring.core.charts.scale.SteadyScales
import app.trademonitoring.core.charts.scale.TimeRange
import app.trademonitoring.core.charts.scale.TimeScale
import app.trademonitoring.core.charts.scale.VOLUME_SHARE
import app.trademonitoring.core.charts.scale.fitValues
import app.trademonitoring.core.charts.scale.nearestIndex
import app.trademonitoring.core.charts.scale.niceTicks
import app.trademonitoring.core.charts.scale.scaleView
import app.trademonitoring.core.charts.scale.timeTicks
import app.trademonitoring.core.charts.scale.visibleIndices
import java.time.Instant

/** Reusable paths, so drawing a frame allocates no path. */
internal class ChartPaths {
    val line = Path()
    val fill = Path()
}

/** Everything one frame of a chart needs; [plotWidth] x [plotHeight] is the plot without the axes, panes included. */
internal class ChartFrame(
    val candles: List<ChartCandle>,
    val intervalMs: Long,
    val type: ChartType,
    val range: TimeRange,
    val priceRange: PriceRange,
    val plotWidth: Float,
    val plotHeight: Float,
    val showVolume: Boolean,
    val showAxes: Boolean,
    val markers: List<NewsMarker>,
    val crosshair: ChartCrosshair?,
    val colors: ChartColors,
    val formatters: ChartFormatters,
    val lines: List<ChartLine> = emptyList(),
    val panes: List<ChartPane> = emptyList(),
    paneGap: Float = 0f,
    /** Kept free above and below the values of a pane, so a line at the edge of a fixed range is not cut in half. */
    val paneInset: Float = 0f,
    scales: SteadyScales = SteadyScales(),
) {
    val layout = ChartLayout(plotHeight, showVolume, panes.size, paneGap)

    /** The height of the main plot (price and volume); the panes sit below it. */
    val mainHeight: Float get() = layout.mainHeight

    /** The height of the price plot; the volume bars sit below it. */
    val priceHeight: Float get() = layout.priceHeight
    val timeScale = TimeScale(range, plotWidth)
    val priceScale = PriceScale(priceRange, priceHeight)

    private val scaleView = scaleView(candles, range)

    /** The top of the scale of the volume bars: at least the largest visible volume; 0 when the bars are off. */
    val volumeMax: Double =
        if (showVolume) scales.volumeMax(scaleView, candles.visibleIndices(range, intervalMs).maxOfOrNull { candles[it].volume } ?: 0.0) else 0.0

    /** The highest and lowest price on screen, marked on the right of the chart; null without visible candles. */
    val extremes: PriceExtremes? = priceExtremes(candles, type, candles.visibleIndices(range))

    /**
     * The scale of each pane, null when the pane has nothing to show in view (or no room). A pane without a fixed range
     * fits its visible values, the last one included, and holds that scale while they stay inside (as the price does).
     */
    val paneScales: List<PriceScale?> = run {
        val indices = candles.visibleIndices(range, intervalMs)
        panes.map { pane ->
            val height = layout.paneHeight - 2 * paneInset
            if (height <= 0f) return@map null
            val drawn = pane.range ?: scales.pane(
                id = pane.id,
                view = scaleView,
                fitted = fitValues(
                    series = pane.lines.map { it.values } + listOfNotNull(pane.histogram?.values),
                    indices = indices,
                    include = pane.levels,
                ),
            )
            drawn?.let { PriceScale(it, height) }
        }
    }
}

/** What the cached drawing of one line or histogram depends on: everything but its last value. */
internal data class SeriesKey(
    val id: String,
    val color: Color,
    val color2: Color,
    val width: Float,
    val size: Int,
    val previous: Double,
)

internal data class PaneKey(
    val id: String,
    val range: PriceRange?,
    val series: List<SeriesKey>,
    val levels: List<Double>,
    val band: ClosedFloatingPointRange<Double>?,
    val bandColor: Color,
    val format: ((Double) -> String)?,
)

/**
 * What the cached part of a chart (grid, labels and every candle but the last) depends on. While the key is equal the
 * cached layer is drawn again as is, so a tick that only moves the last candle redraws a few primitives, not hundreds.
 * The history is taken as unchanged while its size, first time and last-but-one candle are the same: only the last
 * candle may change in place.
 */
internal data class StaticKey(
    val size: Int,
    val firstTimeMs: Long,
    val previous: ChartCandle,
    val intervalMs: Long,
    val type: ChartType,
    val range: TimeRange,
    val priceRange: PriceRange,
    val volumeMax: Double,
    val plotWidth: Float,
    val plotHeight: Float,
    val showVolume: Boolean,
    val showAxes: Boolean,
    val extremes: PriceExtremes?,
    val colors: ChartColors,
    val formatters: ChartFormatters,
    val lines: List<SeriesKey>,
    val panes: List<PaneKey>,
)

/** Only candles and bars are cached; a line or an area is one path, which has no history to save. */
internal fun ChartFrame.canCacheHistory(): Boolean =
    (type == ChartType.Candles || type == ChartType.Bars) && candles.size > 2

internal fun ChartFrame.staticKey() = StaticKey(
    size = candles.size,
    firstTimeMs = candles.first().timeMs,
    previous = candles[candles.size - 2],
    intervalMs = intervalMs,
    type = type,
    range = range,
    priceRange = priceRange,
    volumeMax = volumeMax,
    plotWidth = plotWidth,
    plotHeight = plotHeight,
    showVolume = showVolume,
    showAxes = showAxes,
    extremes = extremes,
    colors = colors,
    formatters = formatters,
    lines = lines.map { it.key(candles.size) },
    panes = panes.mapIndexed { i, pane ->
        PaneKey(
            id = pane.id,
            range = paneScales[i]?.range,
            series = pane.lines.map { it.key(candles.size) } + listOfNotNull(pane.histogram?.key(candles.size)),
            levels = pane.levels,
            band = pane.band,
            bandColor = pane.bandColor,
            format = pane.format,
        )
    },
)

private fun ChartLine.key(candleCount: Int) =
    SeriesKey(id, color, color, width.value, values.size, values.getOrNull(candleCount - 2) ?: Double.NaN)

private fun ChartHistogram.key(candleCount: Int) =
    SeriesKey("histogram", positive, negative, 0f, values.size, values.getOrNull(candleCount - 2) ?: Double.NaN)

private fun staticIndices(frame: ChartFrame): IntRange {
    val all = visible(frame)
    return if (all.isEmpty()) all else all.first..minOf(all.last, frame.candles.lastIndex - 1)
}

private fun dynamicIndices(frame: ChartFrame): IntRange {
    val all = visible(frame)
    return if (!all.isEmpty() && all.last == frame.candles.lastIndex) all.last..all.last else IntRange.EMPTY
}

/** The cached part: grid, labels, every visible candle but the last and the indicators up to that candle. */
internal fun DrawScope.drawStatic(frame: ChartFrame, paths: ChartPaths, text: TextMeasurer, labelStyle: TextStyle) {
    if (frame.showAxes) drawGridAndLabels(frame, text, labelStyle)
    val indices = staticIndices(frame)
    clipRect(0f, 0f, frame.plotWidth, frame.mainHeight) {
        if (frame.showVolume) drawVolume(frame, indices)
        if (frame.type == ChartType.Candles) drawCandles(frame, indices) else drawBars(frame, indices)
        for (line in frame.lines) drawSeriesLine(line, indices, paths, frame.timeScale, frame.candles) { frame.priceScale.yOf(it) }
    }
    drawPanesStatic(frame, indices, paths, text, labelStyle)
}

/** What changes with a tick or a touch: the last candle and indicator values, the markers and the crosshair. */
internal fun DrawScope.drawDynamic(frame: ChartFrame, text: TextMeasurer, labelStyle: TextStyle) {
    val indices = dynamicIndices(frame)
    clipRect(0f, 0f, frame.plotWidth, frame.mainHeight) {
        if (frame.showVolume) drawVolume(frame, indices)
        if (frame.type == ChartType.Candles) drawCandles(frame, indices) else drawBars(frame, indices)
        for (line in frame.lines) drawLastSegment(line, indices, frame.timeScale, frame.candles) { frame.priceScale.yOf(it) }
        drawMarkers(frame)
    }
    drawPanesDynamic(frame, indices, text, labelStyle)
    drawExtremeLabels(frame, text, labelStyle)
    frame.crosshair?.let { drawCrosshair(frame, it, text, labelStyle.copy(color = frame.colors.crosshairLabelText)) }
}

internal fun DrawScope.drawChart(frame: ChartFrame, paths: ChartPaths, text: TextMeasurer, labelStyle: TextStyle) {
    val c = frame.colors
    if (frame.showAxes) drawGridAndLabels(frame, text, labelStyle)
    val all = visible(frame)
    clipRect(0f, 0f, frame.plotWidth, frame.mainHeight) {
        if (frame.showVolume) drawVolume(frame, all)
        when (frame.type) {
            ChartType.Candles -> drawCandles(frame, all)
            ChartType.Bars -> drawBars(frame, all)
            ChartType.Line -> drawLine(frame, paths, fill = false)
            ChartType.Area -> drawLine(frame, paths, fill = true)
        }
        for (line in frame.lines) drawSeriesLine(line, all, paths, frame.timeScale, frame.candles) { frame.priceScale.yOf(it) }
        drawMarkers(frame)
    }
    drawPanesStatic(frame, all, paths, text, labelStyle)
    drawPanesDynamic(frame, IntRange.EMPTY, text, labelStyle)
    drawExtremeLabels(frame, text, labelStyle)
    frame.crosshair?.let { drawCrosshair(frame, it, text, labelStyle.copy(color = c.crosshairLabelText)) }
}

private fun DrawScope.drawGridAndLabels(frame: ChartFrame, text: TextMeasurer, style: TextStyle) {
    val c = frame.colors
    val gridWidth = 1.dp.toPx()
    val pad = 4.dp.toPx()
    // Price levels: horizontal lines and labels on the right axis.
    val priceCount = maxOf(2, (frame.priceHeight / 44.dp.toPx()).toInt())
    val taken = extremeLabels(frame, text, style)
    for (price in niceTicks(frame.priceRange, priceCount)) {
        val y = frame.priceScale.yOf(price)
        drawLine(c.grid, Offset(0f, y), Offset(frame.plotWidth, y), gridWidth)
        val label = text.measure(frame.formatters.price(price), style)
        val top = y - label.size.height / 2f
        // A level whose number would run into the max or min label keeps only its line.
        if (taken.none { top < it.top + it.height && it.top < top + label.size.height }) {
            drawText(label, topLeft = Offset(frame.plotWidth + pad, top))
        }
    }
    // Time marks: vertical lines and labels on the bottom axis.
    val timeCount = maxOf(2, (frame.plotWidth / 76.dp.toPx()).toInt())
    val offsetMs = frame.formatters.zone.rules.getOffset(Instant.ofEpochMilli(frame.range.toMs)).totalSeconds * 1_000L
    for (t in timeTicks(frame.range, timeCount, offsetMs)) {
        val x = frame.timeScale.xOf(t)
        drawLine(c.grid, Offset(x, 0f), Offset(x, frame.plotHeight), gridWidth)
        val label = text.measure(frame.formatters.axisTime(t), style)
        drawText(label, topLeft = Offset(x - label.size.width / 2f, frame.plotHeight + pad))
    }
}

/** A max or min label on the right of the chart: its text, the color of its kind and the box it takes. */
private class ExtremeLabel(val text: TextLayoutResult, val color: Color, val top: Float, val height: Float)

private fun DrawScope.extremeLabels(frame: ChartFrame, text: TextMeasurer, style: TextStyle): List<ExtremeLabel> {
    val extremes = frame.extremes ?: return emptyList()
    val c = frame.colors
    val high = text.measure(frame.formatters.price(extremes.high), style.copy(color = c.up))
    val low = text.measure(frame.formatters.price(extremes.low), style.copy(color = c.down))
    val height = high.size.height + 2 * EXTREME_PADDING.toPx()
    val (highTop, lowTop) = extremeLabelTops(
        highY = frame.priceScale.yOf(extremes.high),
        lowY = frame.priceScale.yOf(extremes.low),
        labelHeight = height,
        height = frame.priceHeight,
    )
    return listOf(ExtremeLabel(high, c.up, highTop, height), ExtremeLabel(low, c.down, lowTop, height))
}

/**
 * The highest price on screen (in the up color) and the lowest (in the down color), at their levels: on the price axis,
 * or over the right edge of the plot when the chart has no axes (small slots).
 */
private fun DrawScope.drawExtremeLabels(frame: ChartFrame, text: TextMeasurer, style: TextStyle) {
    val pad = EXTREME_PADDING.toPx()
    for (label in extremeLabels(frame, text, style)) {
        val width = label.text.size.width + 2 * pad
        val left = if (frame.showAxes) frame.plotWidth + 2.dp.toPx() else frame.plotWidth - width
        val topLeft = Offset(left, label.top)
        val size = Size(width, label.height)
        // Over the candles a backdrop keeps the number readable: the text color of a label is the theme's dark side.
        if (!frame.showAxes) drawRect(frame.colors.crosshairLabelText.copy(alpha = EXTREME_BACKDROP_ALPHA), topLeft, size)
        drawRect(label.color.copy(alpha = EXTREME_BACKGROUND_ALPHA), topLeft, size)
        drawText(label.text, topLeft = Offset(left + pad, label.top + pad))
    }
}

private val EXTREME_PADDING = 2.dp
private const val EXTREME_BACKGROUND_ALPHA = 0.18f
private const val EXTREME_BACKDROP_ALPHA = 0.75f

private fun visible(frame: ChartFrame) = frame.candles.visibleIndices(frame.range, frame.intervalMs)

// Candles, bars and volume are drawn as rects and lines, not as one Path per color: the GPU renderer batches these
// primitives, but a Path that changes every frame is rasterized again on the CPU each time (see 1.1 perf notes).

private fun DrawScope.drawCandles(frame: ChartFrame, indices: IntRange) {
    val half = maxOf(0.5f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    val wickHalf = 0.5.dp.toPx()
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val yOpen = frame.priceScale.yOf(k.open)
        val yClose = frame.priceScale.yOf(k.close)
        val color = if (k.close >= k.open) frame.colors.up else frame.colors.down
        val yHigh = frame.priceScale.yOf(k.high)
        drawRect(color, Offset(x - wickHalf, yHigh), Size(wickHalf * 2, frame.priceScale.yOf(k.low) - yHigh))
        val top = minOf(yOpen, yClose)
        drawRect(color, Offset(x - half, top), Size(half * 2, maxOf(yOpen, yClose) - top + 1f)) // a flat candle keeps a 1px body
    }
}

private fun DrawScope.drawBars(frame: ChartFrame, indices: IntRange) {
    val tick = maxOf(1f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    val width = 1.5.dp.toPx()
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val color = if (k.close >= k.open) frame.colors.up else frame.colors.down
        val yOpen = frame.priceScale.yOf(k.open)
        val yClose = frame.priceScale.yOf(k.close)
        drawLine(color, Offset(x, frame.priceScale.yOf(k.high)), Offset(x, frame.priceScale.yOf(k.low)), width)
        drawLine(color, Offset(x - tick, yOpen), Offset(x, yOpen), width)
        drawLine(color, Offset(x, yClose), Offset(x + tick, yClose), width)
    }
}

private fun DrawScope.drawLine(frame: ChartFrame, paths: ChartPaths, fill: Boolean) {
    val indices = frame.candles.visibleIndices(frame.range, frame.intervalMs)
    if (indices.isEmpty()) return
    paths.line.rewind()
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val y = frame.priceScale.yOf(k.close)
        if (i == indices.first) paths.line.moveTo(x, y) else paths.line.lineTo(x, y)
    }
    if (fill) {
        paths.fill.rewind()
        paths.fill.addPath(paths.line)
        paths.fill.lineTo(frame.timeScale.xOf(frame.candles[indices.last].timeMs), frame.priceHeight)
        paths.fill.lineTo(frame.timeScale.xOf(frame.candles[indices.first].timeMs), frame.priceHeight)
        paths.fill.close()
        val brush = Brush.verticalGradient(
            colors = listOf(frame.colors.line.copy(alpha = 0.35f), frame.colors.line.copy(alpha = 0f)),
            startY = 0f,
            endY = frame.priceHeight,
        )
        drawPath(paths.fill, brush, style = Fill)
    }
    drawPath(
        paths.line,
        frame.colors.line,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawVolume(frame: ChartFrame, indices: IntRange) {
    if (indices.isEmpty() || frame.volumeMax <= 0.0) return
    val half = maxOf(0.5f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    val volumeHeight = frame.mainHeight * VOLUME_SHARE
    val up = frame.colors.up.copy(alpha = frame.colors.volumeAlpha)
    val down = frame.colors.down.copy(alpha = frame.colors.volumeAlpha)
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val h = (k.volume / frame.volumeMax).toFloat() * volumeHeight
        drawRect(if (k.close >= k.open) up else down, Offset(x - half, frame.mainHeight - h), Size(half * 2, h))
    }
}

/** News markers sit on the bottom edge of the main plot (above the panes), as small circles. */
internal val MARKER_RADIUS = 4.dp
internal val MARKER_INSET = 6.dp // from the bottom edge of the main plot to the center of the marker

private fun DrawScope.drawMarkers(frame: ChartFrame) {
    val inset = MARKER_INSET.toPx()
    for (m in frame.markers) {
        if (m.timeMs < frame.range.fromMs || m.timeMs > frame.range.toMs) continue
        drawCircle(frame.colors.marker, MARKER_RADIUS.toPx(), Offset(frame.timeScale.xOf(m.timeMs), frame.mainHeight - inset))
    }
}

private fun DrawScope.drawCrosshair(frame: ChartFrame, crosshair: ChartCrosshair, text: TextMeasurer, style: TextStyle) {
    val idx = frame.candles.nearestIndex(crosshair.timeMs)
    if (idx < 0) return
    val snapped = frame.candles[idx].timeMs
    val x = frame.timeScale.xOf(snapped)
    if (x < 0f || x > frame.plotWidth) return
    val c = frame.colors
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    val width = 1.dp.toPx()
    drawLine(c.crosshair, Offset(x, 0f), Offset(x, frame.plotHeight), width, pathEffect = dash)
    val pad = 3.dp.toPx()
    drawLabel(text.measure(frame.formatters.crosshairTime(snapped), style), x, frame.plotHeight + 2.dp.toPx(), c, pad, centerX = true)
    val price = crosshair.price ?: return
    val y = frame.priceScale.yOf(price)
    if (y < 0f || y > frame.priceHeight) return
    drawLine(c.crosshair, Offset(0f, y), Offset(frame.plotWidth, y), width, pathEffect = dash)
    val label = text.measure(frame.formatters.price(price), style)
    drawLabel(label, frame.plotWidth + 2.dp.toPx(), y - label.size.height / 2f - pad, c, pad, centerX = false)
}

/** A text on a filled box; [x] is its center or its left edge, [y] its top edge. */
private fun DrawScope.drawLabel(label: TextLayoutResult, x: Float, y: Float, c: ChartColors, pad: Float, centerX: Boolean) {
    val left = if (centerX) x - label.size.width / 2f - pad else x
    drawRect(
        c.crosshairLabelBackground,
        topLeft = Offset(left, y),
        size = Size(label.size.width + 2 * pad, label.size.height + 2 * pad),
    )
    drawText(label, color = Color.Unspecified, topLeft = Offset(left + pad, y + pad))
}

/**
 * A polyline through the finite values of [line] at [indices]; NaN breaks it. [yOf] maps a value to y.
 * One path per line: the paths are drawn once into the cached layer, or every frame for a line or area chart.
 */
private inline fun DrawScope.drawSeriesLine(
    line: ChartLine,
    indices: IntRange,
    paths: ChartPaths,
    timeScale: TimeScale,
    candles: List<ChartCandle>,
    yOf: (Double) -> Float,
) {
    if (indices.isEmpty()) return
    val path = paths.line
    path.rewind()
    var open = false
    var any = false
    for (i in indices) {
        val v = line.values.getOrNull(i) ?: break
        if (!v.isFinite()) {
            open = false
            continue
        }
        val x = timeScale.xOf(candles[i].timeMs)
        val y = yOf(v)
        if (open) path.lineTo(x, y) else path.moveTo(x, y)
        open = true
        any = true
    }
    if (any) drawPath(path, line.color, style = Stroke(width = line.width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The segment from the last-but-one value to the last one; [indices] holds the last candle when it is in view. */
private inline fun DrawScope.drawLastSegment(
    line: ChartLine,
    indices: IntRange,
    timeScale: TimeScale,
    candles: List<ChartCandle>,
    yOf: (Double) -> Float,
) {
    if (indices.isEmpty()) return
    val last = indices.last
    if (last < 1) return
    val a = line.values.getOrNull(last - 1) ?: return
    val b = line.values.getOrNull(last) ?: return
    if (!a.isFinite() || !b.isFinite()) return
    drawLine(
        line.color,
        Offset(timeScale.xOf(candles[last - 1].timeMs), yOf(a)),
        Offset(timeScale.xOf(candles[last].timeMs), yOf(b)),
        strokeWidth = line.width.toPx(),
        cap = StrokeCap.Round,
    )
}

/** Histogram bars of a pane at [indices], from zero (or the nearest edge of the scale). */
private fun DrawScope.drawHistogram(frame: ChartFrame, histogram: ChartHistogram, indices: IntRange, top: Float, scale: PriceScale) {
    if (indices.isEmpty()) return
    val half = maxOf(0.5f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    val zero = top + scale.yOf(0.0).coerceIn(0f, scale.heightPx)
    for (i in indices) {
        val v = histogram.values.getOrNull(i) ?: break
        if (!v.isFinite()) continue
        val x = frame.timeScale.xOf(frame.candles[i].timeMs)
        val y = top + scale.yOf(v)
        val color = if (v >= 0) histogram.positive else histogram.negative
        drawRect(color, Offset(x - half, minOf(y, zero)), Size(half * 2, maxOf(1f, kotlin.math.abs(y - zero))))
    }
}

/** The parts of the panes that only change with the view: separator, band, levels, histogram and lines up to [indices]. */
private fun DrawScope.drawPanesStatic(frame: ChartFrame, indices: IntRange, paths: ChartPaths, text: TextMeasurer, labelStyle: TextStyle) {
    if (frame.panes.isEmpty()) return
    val c = frame.colors
    val layout = frame.layout
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
    val width = 1.dp.toPx()
    val pad = 4.dp.toPx()
    frame.panes.forEachIndexed { i, pane ->
        val separator = layout.mainHeight + layout.paneSlot * i
        drawLine(c.grid, Offset(0f, separator), Offset(frame.plotWidth, separator), width)
        val scale = frame.paneScales[i] ?: return@forEachIndexed
        val top = layout.paneTop(i)
        val origin = top + frame.paneInset // where the scale starts
        clipRect(0f, top, frame.plotWidth, top + layout.paneHeight) {
            pane.band?.let { band ->
                val y1 = origin + scale.yOf(band.endInclusive)
                val y2 = origin + scale.yOf(band.start)
                drawRect(pane.bandColor, Offset(0f, minOf(y1, y2)), Size(frame.plotWidth, kotlin.math.abs(y2 - y1)))
            }
            for (level in pane.levels) {
                val y = origin + scale.yOf(level)
                drawLine(c.level, Offset(0f, y), Offset(frame.plotWidth, y), width, pathEffect = dash)
            }
            pane.histogram?.let { drawHistogram(frame, it, indices, origin, scale) }
            for (line in pane.lines) drawSeriesLine(line, indices, paths, frame.timeScale, frame.candles) { origin + scale.yOf(it) }
        }
        if (frame.showAxes) {
            val format = pane.format ?: frame.formatters.price
            for (level in pane.levels) {
                val y = origin + scale.yOf(level)
                if (y < top || y > top + layout.paneHeight) continue
                val label = text.measure(format(level), labelStyle)
                drawText(label, topLeft = Offset(frame.plotWidth + pad, y - label.size.height / 2f))
            }
        }
    }
}

/** The parts of the panes that change with a tick: the last histogram bar, the last line segments and the labels. */
private fun DrawScope.drawPanesDynamic(frame: ChartFrame, indices: IntRange, text: TextMeasurer, labelStyle: TextStyle) {
    if (frame.panes.isEmpty()) return
    val layout = frame.layout
    val pad = 4.dp.toPx()
    frame.panes.forEachIndexed { i, pane ->
        val top = layout.paneTop(i)
        val origin = top + frame.paneInset
        val scale = frame.paneScales[i]
        if (scale != null) {
            clipRect(0f, top, frame.plotWidth, top + layout.paneHeight) {
                pane.histogram?.let { drawHistogram(frame, it, indices, origin, scale) }
                for (line in pane.lines) drawLastSegment(line, indices, frame.timeScale, frame.candles) { origin + scale.yOf(it) }
            }
        }
        pane.label?.let { drawText(text.measure(it, labelStyle), topLeft = Offset(pad, top)) }
    }
}
