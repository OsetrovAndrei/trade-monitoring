package app.trademonitoring.core.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
    val up = Path()
    val down = Path()
    val wickUp = Path()
    val wickDown = Path()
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
}

internal fun DrawScope.drawChart(frame: ChartFrame, paths: ChartPaths, text: TextMeasurer, labelStyle: TextStyle) {
    val c = frame.colors
    if (frame.showAxes) drawGridAndLabels(frame, text, labelStyle)
    clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
        if (frame.showVolume) drawVolume(frame, paths)
        when (frame.type) {
            ChartType.Candles -> drawCandles(frame, paths)
            ChartType.Bars -> drawBars(frame, paths)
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

private fun DrawScope.drawCandles(frame: ChartFrame, paths: ChartPaths) {
    paths.up.rewind(); paths.down.rewind(); paths.wickUp.rewind(); paths.wickDown.rewind()
    val half = maxOf(0.5f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    for (i in visible(frame)) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val yOpen = frame.priceScale.yOf(k.open)
        val yClose = frame.priceScale.yOf(k.close)
        val rising = k.close >= k.open
        val body = if (rising) paths.up else paths.down
        val wick = if (rising) paths.wickUp else paths.wickDown
        val top = minOf(yOpen, yClose)
        val bottom = maxOf(yOpen, yClose, top + 1f) // a flat candle keeps a 1px body
        body.addRect(Rect(x - half, top, x + half, bottom))
        wick.moveTo(x, frame.priceScale.yOf(k.high))
        wick.lineTo(x, frame.priceScale.yOf(k.low))
    }
    val wickStroke = Stroke(width = 1.dp.toPx())
    drawPath(paths.wickUp, frame.colors.up, style = wickStroke)
    drawPath(paths.wickDown, frame.colors.down, style = wickStroke)
    drawPath(paths.up, frame.colors.up, style = Fill)
    drawPath(paths.down, frame.colors.down, style = Fill)
}

private fun DrawScope.drawBars(frame: ChartFrame, paths: ChartPaths) {
    paths.wickUp.rewind(); paths.wickDown.rewind()
    val tick = maxOf(1f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    for (i in visible(frame)) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val path = if (k.close >= k.open) paths.wickUp else paths.wickDown
        val yOpen = frame.priceScale.yOf(k.open)
        val yClose = frame.priceScale.yOf(k.close)
        path.moveTo(x, frame.priceScale.yOf(k.high))
        path.lineTo(x, frame.priceScale.yOf(k.low))
        path.moveTo(x - tick, yOpen)
        path.lineTo(x, yOpen)
        path.moveTo(x, yClose)
        path.lineTo(x + tick, yClose)
    }
    val stroke = Stroke(width = 1.5.dp.toPx())
    drawPath(paths.wickUp, frame.colors.up, style = stroke)
    drawPath(paths.wickDown, frame.colors.down, style = stroke)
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

private fun DrawScope.drawVolume(frame: ChartFrame, paths: ChartPaths) {
    val indices = visible(frame)
    if (indices.isEmpty()) return
    val maxVolume = indices.maxOf { frame.candles[it].volume }
    if (maxVolume <= 0.0) return
    paths.up.rewind(); paths.down.rewind()
    val half = maxOf(0.5f, frame.timeScale.widthOf(frame.intervalMs) * 0.35f)
    val volumeHeight = frame.plotHeight * VOLUME_SHARE
    for (i in indices) {
        val k = frame.candles[i]
        val x = frame.timeScale.xOf(k.timeMs)
        val h = (k.volume / maxVolume).toFloat() * volumeHeight
        (if (k.close >= k.open) paths.up else paths.down).addRect(Rect(x - half, frame.plotHeight - h, x + half, frame.plotHeight))
    }
    drawPath(paths.up, frame.colors.up.copy(alpha = frame.colors.volumeAlpha), style = Fill)
    drawPath(paths.down, frame.colors.down.copy(alpha = frame.colors.volumeAlpha), style = Fill)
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
        size = androidx.compose.ui.geometry.Size(label.size.width + 2 * pad, label.size.height + 2 * pad),
    )
    drawText(label, color = Color.Unspecified, topLeft = Offset(left + pad, y + pad))
}
