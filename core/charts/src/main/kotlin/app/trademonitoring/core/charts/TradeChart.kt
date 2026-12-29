package app.trademonitoring.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartLayout
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.NewsMarker
import app.trademonitoring.core.charts.scale.PriceRange
import app.trademonitoring.core.charts.scale.PriceScale
import app.trademonitoring.core.charts.scale.SteadyScales
import app.trademonitoring.core.charts.scale.TimeScale
import app.trademonitoring.core.charts.scale.clampToData
import app.trademonitoring.core.charts.scale.defaultRange
import app.trademonitoring.core.charts.scale.nearestIndex
import app.trademonitoring.core.charts.scale.scaleView
import app.trademonitoring.core.charts.scale.visibleIndices
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val PRICE_AXIS_WIDTH = 64.dp
private val TIME_AXIS_HEIGHT = 22.dp
private val MARKER_HIT_RADIUS = 24.dp
private val PANE_GAP = 6.dp
private val PANE_INSET = 3.dp
private const val MIN_VISIBLE_BARS = 8L

/**
 * A price chart: candles, bars, line or area over [candles] (sorted by time, [intervalMs] apart), with optional
 * volume and news markers.
 *
 * [cacheHistory] keeps the grid and every candle but the last in a layer that is redrawn only when the view, the scale or the
 * history changes, so a live tick costs a few primitives. Candles and bars only; only the last candle may change in place.
 * [showAxes] false drops the grid, the axes and their labels, and the plot fills the whole chart (for small slots).
 *
 * Indicators: [lines] are drawn over the price (moving averages) and fitted into the price scale; each of [panes] is a
 * strip below the price on the same time axis (RSI, MACD). Their values follow the candles index by index, under the
 * same rule as the candles: only the last value may change in place.
 *
 * The scales are fitted to the candles in view and then held while the last one grows ([SteadyScales]), so a tick moves
 * the last candle and not the whole chart.
 *
 * Gestures: one finger pans, two fingers zoom, a long press then drag shows the crosshair, a tap on a marker
 * calls [onMarkerClick]. The visible range lives in [state], which keeps following new candles after a gesture that left
 * the newest one in view. The crosshair of the touch is reported to
 * [onCrosshairChange] (null when the finger lifts); [crosshair] draws the crosshair of another chart at the same
 * time, and the finger's own crosshair wins while it is down.
 */
@Composable
fun TradeChart(
    candles: List<ChartCandle>,
    intervalMs: Long,
    colors: ChartColors,
    formatters: ChartFormatters,
    modifier: Modifier = Modifier,
    type: ChartType = ChartType.Candles,
    state: ChartState = rememberChartState(),
    markers: List<NewsMarker> = emptyList(),
    showVolume: Boolean = false,
    showAxes: Boolean = true,
    lines: List<ChartLine> = emptyList(),
    panes: List<ChartPane> = emptyList(),
    cacheHistory: Boolean = true,
    crosshair: ChartCrosshair? = null,
    onCrosshairChange: (ChartCrosshair?) -> Unit = {},
    onMarkerClick: (NewsMarker) -> Unit = {},
) {
    require(intervalMs > 0) { "intervalMs must be positive" }
    val density = LocalDensity.current
    val axisWidthPx = if (showAxes) with(density) { PRICE_AXIS_WIDTH.toPx() } else 0f
    val axisHeightPx = if (showAxes) with(density) { TIME_AXIS_HEIGHT.toPx() } else 0f
    val paneGapPx = with(density) { PANE_GAP.toPx() }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val labelStyle = remember(colors.axisText) { TextStyle(color = colors.axisText, fontSize = 10.sp) }
    val paths = remember { ChartPaths() }
    val historyLayer = rememberGraphicsLayer()
    val cachedKey = remember { arrayOfNulls<StaticKey>(1) }
    var touchCrosshair by remember { mutableStateOf<ChartCrosshair?>(null) }

    val range = candles.lastOrNull()?.let { state.visibleRange(it.timeMs) } ?: candles.defaultRange(intervalMs)
    val scales = remember(state) { SteadyScales() }
    val priceRange = range?.let { r ->
        val fitted = PriceRange.fit(candles, type, indices = candles.visibleIndices(r, intervalMs), lines = lines.map { it.values })
        scales.price(view = listOf(scaleView(candles, r), type, lines.map { it.id }), fitted = fitted)
    }

    // The gesture handlers outlive a composition, so they read the latest values through these.
    val latestCandles by rememberUpdatedState(candles)
    val latestRange by rememberUpdatedState(range)
    val latestPriceRange by rememberUpdatedState(priceRange)
    val latestShowVolume by rememberUpdatedState(showVolume)
    val latestPaneCount by rememberUpdatedState(panes.size)
    val crosshairActive = remember { BooleanArray(1) } // true from a long press until the finger lifts
    val latestMarkers by rememberUpdatedState(markers)
    val latestOnCrosshair by rememberUpdatedState(onCrosshairChange)
    val latestOnMarker by rememberUpdatedState(onMarkerClick)

    Canvas(
        modifier = modifier
            .pointerInput(state, intervalMs, axisWidthPx) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val current = latestRange ?: return@detectTransformGestures
                    val data = latestCandles
                    if (data.isEmpty()) return@detectTransformGestures
                    val plotWidth = (size.width - axisWidthPx).coerceAtLeast(1f)
                    val spanMs = data.last().timeMs - data.first().timeMs
                    val minWidth = intervalMs * MIN_VISIBLE_BARS
                    val maxWidth = maxOf(spanMs * 2, minWidth * 4)
                    val anchor = TimeScale(current, plotWidth).timeAt(centroid.x.coerceIn(0f, plotWidth))
                    var next = current
                    if (zoom != 1f) next = next.zoomAround(zoom.toDouble(), anchor, minWidth, maxWidth)
                    next = next.panBy(-(pan.x / plotWidth * next.widthMs).roundToLong())
                    state.moveTo(next.clampToData(data.first().timeMs, data.last().timeMs), data.last().timeMs, intervalMs)
                }
            }
            .pointerInput(axisWidthPx, axisHeightPx) {
                fun update(position: Offset) {
                    val r = latestRange
                    val data = latestCandles
                    val plotWidth = (size.width - axisWidthPx).coerceAtLeast(1f)
                    val plotHeight = (size.height - axisHeightPx).coerceAtLeast(1f)
                    if (r == null || data.isEmpty()) return
                    val time = TimeScale(r, plotWidth).timeAt(position.x.coerceIn(0f, plotWidth))
                    val snapped = data[data.nearestIndex(time)].timeMs
                    val pr = latestPriceRange
                    val priceHeight = ChartLayout(plotHeight, latestShowVolume, latestPaneCount, paneGapPx).priceHeight
                    val price = if (pr != null && position.y in 0f..priceHeight) PriceScale(pr, priceHeight).priceAt(position.y) else null
                    val next = ChartCrosshair(snapped, price)
                    touchCrosshair = next
                    latestOnCrosshair(next)
                }
                fun end() {
                    touchCrosshair = null
                    latestOnCrosshair(null)
                }
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        crosshairActive[0] = true
                        update(it)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        update(change.position)
                    },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                )
            }
            .pointerInput(axisWidthPx, axisHeightPx) {
                val hitRadiusPx = MARKER_HIT_RADIUS.toPx()
                val inset = MARKER_INSET.toPx()
                detectTapGestures(onPress = { crosshairActive[0] = false }) { tap ->
                    if (crosshairActive[0]) return@detectTapGestures
                    val r = latestRange ?: return@detectTapGestures
                    val plotWidth = (size.width - axisWidthPx).coerceAtLeast(1f)
                    val plotHeight = (size.height - axisHeightPx).coerceAtLeast(1f)
                    // Markers sit at the bottom of the main plot, above the panes.
                    val mainHeight = ChartLayout(plotHeight, latestShowVolume, latestPaneCount, paneGapPx).mainHeight
                    val scale = TimeScale(r, plotWidth)
                    val hit = latestMarkers
                        .filter { it.timeMs in r.fromMs..r.toMs }
                        .minByOrNull { hypot(scale.xOf(it.timeMs) - tap.x, mainHeight - inset - tap.y) }
                    if (hit != null && hypot(scale.xOf(hit.timeMs) - tap.x, mainHeight - inset - tap.y) <= hitRadiusPx) {
                        latestOnMarker(hit)
                    }
                }
            }
            .fillMaxSize(),
    ) {
        if (range == null || priceRange == null) return@Canvas
        val plotWidth = size.width - axisWidthPx
        val plotHeight = size.height - axisHeightPx
        if (plotWidth <= 0f || plotHeight <= 0f) return@Canvas
        val frame = ChartFrame(
            candles = candles,
            intervalMs = intervalMs,
            type = type,
            range = range,
            priceRange = priceRange,
            plotWidth = plotWidth,
            plotHeight = plotHeight,
            showVolume = showVolume,
            showAxes = showAxes,
            markers = markers,
            crosshair = touchCrosshair ?: crosshair,
            colors = colors,
            formatters = formatters,
            lines = lines,
            panes = panes,
            paneGap = paneGapPx,
            paneInset = with(density) { PANE_INSET.toPx() },
            scales = scales,
        )
        if (cacheHistory && frame.canCacheHistory()) {
            val key = frame.staticKey()
            if (key != cachedKey[0]) {
                cachedKey[0] = key
                // Not `record { }`: that hands the block the Canvas's own scope, whose density delegates back to
                // itself on the ViewLayer path (API 28), and the first dp.toPx() overflowed the stack. Record with a
                // plain Density value instead.
                historyLayer.record(Density(this.density, this.fontScale), layoutDirection, IntSize(size.width.roundToInt(), size.height.roundToInt())) {
                    drawStatic(frame, paths, textMeasurer, labelStyle)
                }
            }
            drawLayer(historyLayer)
            drawDynamic(frame, textMeasurer, labelStyle)
        } else {
            drawChart(frame, paths, textMeasurer, labelStyle)
        }
    }
}
