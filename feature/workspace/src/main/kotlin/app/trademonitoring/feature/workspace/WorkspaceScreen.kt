package app.trademonitoring.feature.workspace

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.components.TmBottomSheet
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmListRow
import app.trademonitoring.core.designsystem.components.TmTopBar
import app.trademonitoring.core.designsystem.glass.glass
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.domain.workspace.Layout as GridLayoutKind
import app.trademonitoring.core.domain.workspace.LinkGroup
import app.trademonitoring.core.domain.workspace.Slot
import app.trademonitoring.core.ui.InstrumentPicker
import app.trademonitoring.core.ui.SlotActions
import app.trademonitoring.core.ui.SlotContent
import app.trademonitoring.core.ui.SlotParams

/** The name the repository gives the workspace it creates on a fresh install; shown translated instead. */
private const val DEFAULT_WORKSPACE_NAME = "Main"

/**
 * The grid screen stateless: it draws [state] and reports [onEvent]. [slotContent] and [picker] are the optional
 * contracts from `core:ui`; without them a slot is empty and "change instrument" is hidden.
 */
@Composable
fun WorkspaceScreen(
    state: WorkspaceUiState,
    onEvent: (WorkspaceEvent) -> Unit,
    slotContent: SlotContent?,
    picker: InstrumentPicker?,
    modifier: Modifier = Modifier,
) {
    val smallestScreenDp = LocalConfiguration.current.smallestScreenWidthDp
    Column(modifier.fillMaxSize()) {
        // Full screen is the chart alone: no title bar, and the route hides the tabs.
        val fullscreen = state.fullscreenSlot?.let { state.slots.getOrNull(it) }
        if (fullscreen == null) {
            TmTopBar(
                title = state.workspaceName.takeIf { it.isNotEmpty() && it != DEFAULT_WORKSPACE_NAME }
                    ?: stringResource(R.string.workspace_default_title),
                actions = {
                    TmButton(
                        text = stringResource(R.string.workspace_layout_action),
                        onClick = { onEvent(WorkspaceEvent.OpenLayoutSheet) },
                        style = TmButtonStyle.Secondary,
                        enabled = !state.isLoading,
                    )
                },
            )
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxSize()
                // Without the bars the chart has to keep clear of the system bars and the cutout itself.
                .then(if (fullscreen != null) Modifier.safeDrawingPadding() else Modifier)
                .padding(horizontal = TmSize.screenPadding)
                .padding(bottom = TmSize.screenPadding),
        ) {
            if (!state.isLoading) {
                if (fullscreen != null) {
                    SlotCell(fullscreen, state, onEvent, slotContent, hasPicker = picker != null, Modifier.fillMaxSize())
                } else {
                    val spec = gridSpecFor(state.layout, maxWidth.value, maxHeight.value, smallestScreenDp)
                    GridLayout(spec, TmSize.chartGridGap, Modifier.fillMaxSize()) {
                        state.slots.take(spec.cells.size).forEach { slot ->
                            key(slot.index) {
                                SlotCell(slot, state, onEvent, slotContent, hasPicker = picker != null, Modifier)
                            }
                        }
                    }
                }
            }
        }
    }

    val pickerSlot = state.pickerSlot?.let { state.slots.getOrNull(it) }
    if (picker != null && pickerSlot != null) {
        picker.Picker(
            current = pickerSlot.symbol,
            onPicked = { onEvent(WorkspaceEvent.InstrumentPicked(it)) },
            onDismiss = { onEvent(WorkspaceEvent.DismissPicker) },
        )
    }
    if (state.layoutSheetOpen) {
        LayoutSheet(current = state.layout, phone = isPhone(smallestScreenDp), onSelect = { onEvent(WorkspaceEvent.SelectLayout(it)) }, onDismiss = { onEvent(WorkspaceEvent.DismissLayoutSheet) })
    }
}

@Composable
private fun SlotCell(
    slot: Slot,
    state: WorkspaceUiState,
    onEvent: (WorkspaceEvent) -> Unit,
    slotContent: SlotContent?,
    hasPicker: Boolean,
    modifier: Modifier,
) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.card)
    val isActive = state.activeSlot == slot.index
    val isFullscreen = state.fullscreenSlot == slot.index
    val index = slot.index
    val currentOnEvent by rememberUpdatedState(onEvent)
    // SlotActions has no value equality: one instance per slot, or every recomposition redraws all slots.
    val actions = remember(index) {
        SlotActions(
            onPickInstrument = { currentOnEvent(WorkspaceEvent.PickInstrument(index)) },
            onTimeframeChanged = { currentOnEvent(WorkspaceEvent.ChangeTimeframe(index, it)) },
            onActivate = { currentOnEvent(WorkspaceEvent.ActivateSlot(index)) },
            onToggleFullscreen = { currentOnEvent(WorkspaceEvent.ToggleFullscreen(index)) },
        )
    }
    val params = SlotParams(
        slotId = "${state.workspaceId}:$index",
        symbol = slot.symbol,
        timeframe = slot.timeframe,
        linkGroup = slot.linkGroup.takeIf { it != LinkGroup.NONE }?.ordinal,
        isActive = isActive,
        isFullscreen = isFullscreen,
    )
    Box(
        modifier
            .clip(shape)
            .glass(shape)
            .border(if (isActive) 2.dp else 1.dp, if (isActive) colors.accent.focusRing else colors.surface.cardBorder, shape),
    ) {
        if (slotContent != null) {
            slotContent.Content(params, actions, Modifier.fillMaxSize())
        } else {
            EmptySlot(slot, hasPicker, onActivate = actions.onActivate, onPick = actions.onPickInstrument)
        }
    }
}

@Composable
private fun EmptySlot(slot: Slot, hasPicker: Boolean, onActivate: () -> Unit, onPick: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .clickable(onClick = onActivate)
            .padding(TmSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TmSpacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            slot.symbol?.value ?: stringResource(R.string.workspace_slot_empty),
            style = TmTheme.typography.bodyStrong,
            color = TmTheme.colors.text.secondary,
        )
        if (hasPicker) {
            TmButton(stringResource(R.string.workspace_slot_choose), onClick = onPick, style = TmButtonStyle.Secondary)
        }
    }
}

@Composable
private fun LayoutSheet(current: GridLayoutKind, phone: Boolean, onSelect: (GridLayoutKind) -> Unit, onDismiss: () -> Unit) {
    TmBottomSheet(onDismiss) {
        Text(
            stringResource(R.string.workspace_layout_title),
            Modifier.padding(horizontal = TmSize.screenPadding, vertical = TmSpacing.md),
            style = TmTheme.typography.dialogTitle,
            color = TmTheme.colors.text.primary,
        )
        val selected = selectedChoice(current, phone)
        layoutChoices(phone).forEach { layout ->
            TmListRow(
                title = stringResource(layout.labelRes()),
                subtitle = stringResource(R.string.workspace_layout_slots, layout.slotCount),
                selected = layout == selected,
                // Tapping the marked row must not resize the workspace: on a phone it may stand for a bigger layout.
                onClick = { if (layout == selected) onDismiss() else onSelect(layout) },
            )
        }
    }
}

private fun GridLayoutKind.labelRes(): Int = when (this) {
    GridLayoutKind.ONE -> R.string.workspace_layout_1
    GridLayoutKind.TWO -> R.string.workspace_layout_2
    GridLayoutKind.THREE -> R.string.workspace_layout_3
    GridLayoutKind.FOUR -> R.string.workspace_layout_4
    GridLayoutKind.SIX -> R.string.workspace_layout_6
    GridLayoutKind.NINE -> R.string.workspace_layout_9
    GridLayoutKind.ONE_PLUS_THREE -> R.string.workspace_layout_1_3
    GridLayoutKind.ONE_PLUS_FIVE -> R.string.workspace_layout_1_5
}

/** Places child `i` in cell `i` of [spec]; [gap] separates the cells. Extra children are not placed. */
@Composable
private fun GridLayout(spec: GridSpec, gap: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val cellW = (width - gapPx * (spec.columns - 1)) / spec.columns
        val cellH = (height - gapPx * (spec.rows - 1)) / spec.rows
        val placed = measurables.take(spec.cells.size).mapIndexed { i, measurable ->
            val cell = spec.cells[i]
            val w = cell.colSpan * cellW + (cell.colSpan - 1) * gapPx
            val h = cell.rowSpan * cellH + (cell.rowSpan - 1) * gapPx
            val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(0), h.coerceAtLeast(0)))
            Triple(placeable, cell.col * (cellW + gapPx), cell.row * (cellH + gapPx))
        }
        layout(width, height) { placed.forEach { (p, x, y) -> p.place(x, y) } }
    }
}
