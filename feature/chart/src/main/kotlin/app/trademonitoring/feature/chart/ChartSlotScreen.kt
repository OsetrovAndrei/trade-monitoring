package app.trademonitoring.feature.chart

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.charts.ChartState
import app.trademonitoring.core.charts.TradeChart
import app.trademonitoring.core.charts.scale.ChartCrosshair
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.charts.scale.NewsMarker
import app.trademonitoring.core.charts.scale.nearestIndex
import app.trademonitoring.core.common.PriceFormatter
import app.trademonitoring.core.designsystem.components.PriceChange
import app.trademonitoring.core.designsystem.components.TmBottomSheet
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmChip
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

/** Scroll-back starts when the visible range comes this many candles close to the oldest one. */
private const val LOAD_OLDER_MARGIN_BARS = 20

/** Below this height a slot with indicator panes drops the volume bars. */
private val LOW_SLOT_HEIGHT = 320.dp
// Lower than LOW_SLOT_HEIGHT: one of two portrait slots on a Redmi 9 is about 305 dp and has room for the panes.
private val NO_PANES_SLOT_HEIGHT = 260.dp
// The portrait 9-grid of a tablet is narrow (about 240 dp) rather than low.
private val NO_PANES_SLOT_WIDTH = 260.dp

/**
 * A chart slot, stateless: header (instrument, timeframe, price, change, menu) and the chart.
 * [onPickInstrument] null hides "change instrument" (no `InstrumentPicker` is bound).
 */
@Composable
internal fun ChartSlotScreen(
    state: ChartSlotUiState,
    isFullscreen: Boolean,
    onEvent: (ChartSlotEvent) -> Unit,
    onTimeframeChanged: (Timeframe) -> Unit,
    onPickInstrument: (() -> Unit)?,
    onToggleFullscreen: () -> Unit,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activate by rememberUpdatedState(onActivate)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // Any touch makes the slot active, without taking the gesture away from the chart.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    activate()
                }
            },
    ) {
        // A small slot of the 9-grid drops the axes and the volume; full screen always shows everything.
        val small = !isFullscreen && (maxWidth < 240.dp || maxHeight < 180.dp)
        // A low or narrow slot (a phone in landscape, the 9-grid) has no room for the RSI and MACD panes; full screen shows them.
        val low = maxHeight < LOW_SLOT_HEIGHT
        val hidePanes = state.hidePanesInLowSlots && !isFullscreen &&
            (maxHeight < NO_PANES_SLOT_HEIGHT || maxWidth < NO_PANES_SLOT_WIDTH)
        Column(Modifier.fillMaxSize()) {
            SlotHeader(
                state = state,
                onPickInstrument = onPickInstrument,
                onOpenMenu = { menuOpen = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.symbol == null -> SlotMessage(
                        text = stringResource(R.string.chart_slot_empty),
                        action = onPickInstrument?.let { stringResource(R.string.chart_slot_pick) to it },
                    )
                    state.candles.isEmpty() && state.loading -> SlotMessage(stringResource(R.string.chart_slot_loading))
                    state.candles.isEmpty() -> SlotMessage(
                        text = stringResource(R.string.chart_slot_error),
                        action = stringResource(R.string.chart_slot_retry) to { onEvent(ChartSlotEvent.Retry) },
                    )
                    else -> SlotChart(state = state, small = small, low = low, hidePanes = hidePanes, onEvent = onEvent)
                }
            }
        }
        if (menuOpen) {
            SlotMenu(
                state = state,
                isFullscreen = isFullscreen,
                onEvent = onEvent,
                onTimeframeChanged = onTimeframeChanged,
                onPickInstrument = onPickInstrument,
                onToggleFullscreen = onToggleFullscreen,
                onDismiss = { menuOpen = false },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotHeader(
    state: ChartSlotUiState,
    onPickInstrument: (() -> Unit)?,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TmTheme.colors
    val type = TmTheme.typography
    val locale = currentLocale()
    val price = rememberHeaderPrice(state)
    Row(
        modifier.padding(horizontal = TmSpacing.md, vertical = TmSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TmSpacing.sm),
    ) {
        // In a narrow slot the price and the change move to a second line instead of squeezing the ticker.
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(TmSpacing.sm)) {
            val centered = Modifier.align(Alignment.CenterVertically)
            val symbol = state.symbol
            Text(
                text = symbol?.ticker ?: stringResource(R.string.chart_slot_no_symbol),
                style = type.symbol,
                color = colors.text.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = centered
                    .then(if (onPickInstrument != null) Modifier.clickable(onClick = onPickInstrument) else Modifier),
            )
            Text(stringResource(state.timeframe.labelRes()), centered, style = type.caption, color = colors.text.secondary)
            price.last?.let {
                Text(PriceFormatter.format(it, locale), centered, style = type.price, color = colors.text.primary, maxLines = 1)
            }
            price.changePercent?.let { PriceChange(it, centered) }
            if (state.offline && state.candles.isNotEmpty()) {
                Text(stringResource(R.string.chart_slot_offline), centered, style = type.micro, color = colors.text.tertiary)
            }
        }
        val menuLabel = stringResource(R.string.chart_slot_menu)
        Text(
            text = "⋯",
            style = type.bodyStrong,
            color = colors.text.secondary,
            modifier = Modifier
                .clip(RoundedCornerShape(TmRadius.control))
                .clickable(onClick = onOpenMenu)
                .semantics { contentDescription = menuLabel }
                .padding(horizontal = TmSpacing.md, vertical = TmSpacing.xxs),
        )
    }
}

@Composable
private fun SlotChart(state: ChartSlotUiState, small: Boolean, low: Boolean, hidePanes: Boolean, onEvent: (ChartSlotEvent) -> Unit) {
    val style = rememberChartStyle(state.timeframe)
    // A new series starts at its latest candles again.
    val chartState = remember(state.symbol, state.timeframe) { ChartState() }
    var crosshair by remember(state.symbol, state.timeframe) { mutableStateOf<ChartCrosshair?>(null) }
    var selectedMarker by remember(state.symbol, state.timeframe) { mutableStateOf<String?>(null) }

    // The candle the legend and the pane labels describe: under the crosshair, else the last one.
    val legendIndex = crosshair?.let { state.candles.nearestIndex(it.timeMs) } ?: state.candles.lastIndex
    val indicators = rememberIndicatorDrawing(state.indicatorValues, legendIndex, style)
    val newsMarkers = remember(state.markers) { state.markers.map { NewsMarker(it.id, it.timeMs) } }

    val oldest by rememberUpdatedState(state.candles.firstOrNull()?.timeMs)
    val newest by rememberUpdatedState(state.candles.lastOrNull()?.timeMs)
    val canLoadOlder by rememberUpdatedState(state.hasMoreHistory && !state.loadingOlder)
    val interval = state.timeframe.millis
    LaunchedEffect(chartState, interval) {
        // The oldest candle while the view is near it, else null: asks once per oldest candle, so a page that still
        // ends in view asks for the next one, and a lifted block after a failure asks again.
        snapshotFlow {
            val from = newest?.let(chartState::visibleRange)?.fromMs
            val first = oldest
            first.takeIf { canLoadOlder && from != null && first != null && from < first + interval * LOAD_OLDER_MARGIN_BARS }
        }.distinctUntilChanged().collect { near -> if (near != null) onEvent(ChartSlotEvent.LoadOlder) }
    }

    Box(Modifier.fillMaxSize()) {
        TradeChart(
            candles = state.candles,
            intervalMs = interval,
            colors = style.colors,
            formatters = style.formatters,
            type = state.chartType,
            state = chartState,
            markers = newsMarkers,
            showVolume = !small && !(low && !hidePanes && indicators.panes.isNotEmpty()),
            showAxes = !small,
            lines = indicators.lines,
            panes = if (hidePanes) emptyList() else indicators.panes,
            onCrosshairChange = { crosshair = it },
            onMarkerClick = { marker -> selectedMarker = marker.id },
        )
        if (indicators.legend.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.TopStart).padding(TmSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(TmSpacing.md),
            ) {
                for (entry in indicators.legend) {
                    Text(entry.text, style = TmTheme.typography.micro, color = entry.color, maxLines = 1)
                }
            }
        }
        val marker = selectedMarker?.let { id -> state.markers.firstOrNull { it.id == id } }
        if (marker != null) {
            Text(
                text = marker.label ?: style.formatters.crosshairTime(marker.timeMs),
                style = TmTheme.typography.caption,
                color = TmTheme.colors.text.primary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(TmSpacing.md)
                    .clip(RoundedCornerShape(TmRadius.control))
                    .background(TmTheme.colors.surface.dialog)
                    .clickable { selectedMarker = null }
                    .padding(horizontal = TmSpacing.md, vertical = TmSpacing.xs),
            )
        }
    }
}

@Composable
private fun SlotMessage(text: String, action: Pair<String, () -> Unit>? = null) {
    Column(
        Modifier.fillMaxSize().padding(TmSpacing.md),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = TmTheme.typography.caption, color = TmTheme.colors.text.secondary)
        if (action != null) {
            TmButton(action.first, onClick = action.second, style = TmButtonStyle.Secondary, modifier = Modifier.padding(top = TmSpacing.md))
        }
    }
}

/** The slot's own settings, as in the design's slot menu: instrument, timeframe, chart type, indicators, full screen. */
@Composable
private fun SlotMenu(
    state: ChartSlotUiState,
    isFullscreen: Boolean,
    onEvent: (ChartSlotEvent) -> Unit,
    onTimeframeChanged: (Timeframe) -> Unit,
    onPickInstrument: (() -> Unit)?,
    onToggleFullscreen: () -> Unit,
    onDismiss: () -> Unit,
) {
    TmBottomSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                // A phone in landscape is shorter than the menu; full screen is its last row.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TmSpacing.xl)
                .padding(bottom = TmSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(TmSpacing.md),
        ) {
            state.symbol?.let { Text(it.ticker, style = TmTheme.typography.sheetTitle, color = TmTheme.colors.text.primary) }
            if (onPickInstrument != null) {
                TmButton(
                    stringResource(R.string.chart_slot_change_instrument),
                    onClick = {
                        onDismiss()
                        onPickInstrument()
                    },
                    style = TmButtonStyle.Secondary,
                )
            }
            MenuSection(R.string.chart_slot_section_timeframe) {
                for (tf in Timeframe.entries) {
                    TmChip(stringResource(tf.labelRes()), selected = tf == state.timeframe, onClick = { onTimeframeChanged(tf) })
                }
            }
            MenuSection(R.string.chart_slot_section_type) {
                for (type in ChartType.entries) {
                    TmChip(stringResource(type.labelRes()), selected = type == state.chartType, onClick = { onEvent(ChartSlotEvent.SetChartType(type)) })
                }
            }
            MenuSection(R.string.chart_slot_section_indicators) {
                for (indicator in ChartIndicator.entries) {
                    TmChip(
                        indicatorName(indicator),
                        selected = indicator in state.indicators,
                        onClick = { onEvent(ChartSlotEvent.ToggleIndicator(indicator)) },
                    )
                }
            }
            TmButton(
                stringResource(if (isFullscreen) R.string.chart_slot_exit_fullscreen else R.string.chart_slot_fullscreen),
                onClick = {
                    onDismiss()
                    onToggleFullscreen()
                },
                style = TmButtonStyle.Text,
            )
        }
    }
}

@Composable
private fun MenuSection(@StringRes title: Int, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TmSpacing.xs)) {
        Text(stringResource(title), style = TmTheme.typography.label, color = TmTheme.colors.text.secondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs)) { chips() }
    }
}

@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@StringRes
internal fun Timeframe.labelRes(): Int = when (this) {
    Timeframe.M1 -> R.string.chart_tf_1m
    Timeframe.M5 -> R.string.chart_tf_5m
    Timeframe.M15 -> R.string.chart_tf_15m
    Timeframe.H1 -> R.string.chart_tf_1h
    Timeframe.H4 -> R.string.chart_tf_4h
    Timeframe.D1 -> R.string.chart_tf_1d
}

@StringRes
private fun ChartType.labelRes(): Int = when (this) {
    ChartType.Candles -> R.string.chart_type_candles
    ChartType.Bars -> R.string.chart_type_bars
    ChartType.Line -> R.string.chart_type_line
    ChartType.Area -> R.string.chart_type_area
}
