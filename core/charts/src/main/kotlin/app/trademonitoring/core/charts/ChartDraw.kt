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
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.NewsMarker
import app.trademonitoring.core.charts.scale.PriceRange
import app.trademonitoring.core.charts.scale.PriceScale
import app.trademonitoring.core.charts.scale.TimeRange
import app.trademonitoring.core.charts.scale.TimeScale
import app.trademonitoring.core.charts.scale.nearestIndex
import app.trademonitoring.core.charts.scale.niceTicks
import app.trademonitoring.core.charts.scale.timeTicks
import app.trademonitoring.core.charts.scale.visibleIndices

/** The share of the plot height that the volume bars take when they are shown. */
internal const val VOLUME_SHARE = 0.2f

/** Reusable paths, so drawing a frame allocates nothing. */
internal class ChartPaths {
    val line = Path()
    val fill = Path()
}

/** Everything one frame of a chart needs; [plotWidth] x [plotHeight] is the plot without the axes. */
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
) {
    /** The height of the price plot; the volume bars sit below it. */
    val priceHeight: Float = if (showVolume) plotHeight * (1 - VOLUME_SHARE) else plotHeight
    val timeScale = TimeScale(range, plotWidth)
    val priceScale = PriceScale(priceRange, priceHeight)

    /** The largest visible volume (0 when the volume bars are off), the scale of the volume bars. */
    val volumeMax: Double = if (showVolume) candles.visibleIndices(range, intervalMs).maxOfOrNull { candles[it].volume } ?: 0.0 else 0.0
}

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
    val colors: ChartColors,
    val formatters: ChartFormatters,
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
    colors = colors,
    formatters = formatters,
)

private fun staticIndices(frame: ChartFrame): IntRange {
    val all = visible(frame)
    return if (all.isEmpty()) all else all.first..minOf(all.last, frame.candles.lastIndex - 1)
}

private fun dynamicIndices(frame: ChartFrame): IntRange {
    val all = visible(frame)
    return if (!all.isEmpty() && all.last == frame.candles.lastIndex) all.last..all.last else IntRange.EMPTY
}

/** The cached part: grid, labels and every visible candle but the last. */
internal fun DrawScope.drawStatic(frame: ChartFrame, text: TextMeasurer, labelStyle: TextStyle) {
    if (frame.showAxes) drawGridAndLabels(frame, text, labelStyle)
    val indices = staticIndices(frame)
    clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
        if (frame.showVolume) drawVolume(frame, indices)
        if (frame.type == ChartType.Candles) drawCandles(frame, indices) else drawBars(frame, indices)
    }
}

/** What changes with a tick or a touch: the last candle, the markers and the crosshair. */
internal fun DrawScope.drawDynamic(frame: ChartFrame, text: TextMeasurer, labelStyle: TextStyle) {
    val indices = dynamicIndices(frame)
    clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
        if (frame.showVolume) drawVolume(frame, indices)
        if (frame.type == ChartType.Candles) drawCandles(frame, indices) else drawBars(frame, indices)
        drawMarkers(frame)
    }
    frame.crosshair?.let { drawCrosshair(frame, it, text, labelStyle.copy(color = frame.colors.crosshairLabelText)) }
}

internal fun DrawScope.drawChart(frame: ChartFrame, paths: ChartPaths, text: TextMeasurer, labelStyle: TextStyle) {
    val c = frame.colors
    if (frame.showAxes) drawGridAndLabels(frame, text, labelStyle)
    clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
        if (frame.showVolume) drawVolume(frame, visible(frame))
        when (frame.type) {
            ChartType.Candles -> drawCandles(frame, visible(frame))
            ChartType.Bars -> drawBars(frame, visible(frame))
            ChartType.Line -> drawLine(frame, paths, fill = false)
            ChartType.Area -> drawLine(frame, paths, fill = true)
        }
        drawMarkers(frame)
    }
    frame.crosshair?.let { drawCrosshair(frame, it, text, labelStyle.copy(color = c.crosshairLabelText)) }
}

private fun DrawScope.drawGridAndLabels(frame: ChartFrame, text: TextMeasurer, style: TextStyle) {
    val c = frame.colors
    val gridWidth = 1.dp.toPx()
    val pad = 4.dp.toPx()
    // Price levels: horizontal lines and labels on the right axis.
    val priceCount = maxOf(2, (frame.priceHeight / 44.dp.toPx()).toInt())
    for (price in niceTicks(frame.priceRange, priceCount)) {
        val y = frame.priceScale.yOf(price)
        drawLine(c.grid, Offset(0f, y), Offset(frame.plotWidth, y), gridWidth)
        val label = text.measure(frame.formatters.price(price), style)
        drawText(label, topLeft = Offset(frame.plotWidth + pad, y - label.size.height / 2f))
    }
    // Time marks: vertical lines and labels on the bottom axis.
    val timeCount = maxOf(2, (frame.plotWidth / 76.dp.toPx()).toInt())
    for (t in timeTicks(frame.range, timeCount)) {
        val x = frame.timeScale.xOf(t)
        drawLine(c.grid, Offset(x, 0f), Offset(x, frame.plotHeight), gridWidth)
        val label = text.measure(frame.formatters.axisTime(t), style)
        drawText(label, topLeft = Offset(x - label.size.width / 2f, frame.plotHeight + pad))
    }
}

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
    val volumeHeight = frame.plotHeight * VOLUME_SHARE
    val up = frame.colors.up.copy(alpha = frame.colors.volumeAlpha)
    val down = frame.colors.down.copy(alpha = frame.colors.volumeAlpha)
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val h = (k.volume / frame.volumeMax).toFloat() * volumeHeight
        drawRect(if (k.close >= k.open) up else down, Offset(x - half, frame.plotHeight - h), Size(half * 2, h))
    }
}

/** News markers sit on the bottom edge of the plot, as small circles. */
internal val MARKER_RADIUS = 4.dp
internal val MARKER_INSET = 6.dp // from the bottom edge of the plot to the center of the marker


private fun DrawScope.drawMarkers(frame: ChartFrame) {
    val inset = MARKER_INSET.toPx()
    for (m in frame.markers) {
        if (m.timeMs < frame.range.fromMs || m.timeMs > frame.range.toMs) continue
        drawCircle(frame.colors.marker, MARKER_RADIUS.toPx(), Offset(frame.timeScale.xOf(m.timeMs), frame.plotHeight - inset))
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
