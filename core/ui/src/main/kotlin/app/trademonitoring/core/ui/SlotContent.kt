package app.trademonitoring.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/**
 * What one slot of the workspace grid shows. `feature:chart` implements it (a chart slot), `feature:workspace`
 * lays the slots out and renders each one through this contract, so neither module depends on the other.
 *
 * Bind it with `@Binds` or `@Provides` of a single value. The binding is optional (`@BindsOptionalOf` in
 * [UiContractsModule]): the grid handles the missing implementation by drawing an empty slot.
 */
interface SlotContent {
    /** Draws the slot. It must fill [modifier]; the grid owns the slot's size, border and selection ring. */
    @Composable
    fun Content(slot: SlotParams, actions: SlotActions, modifier: Modifier)
}

/** What the grid knows about a slot and passes down. Immutable: a new value is created on every change. */
@Immutable
data class SlotParams(
    val slotId: String,
    /** The instrument shown, or null for an empty slot. */
    val symbol: Symbol?,
    val timeframe: Timeframe,
    /** Slots with the same link group follow one another's crosshair and range (stream 3.1); null when unlinked. */
    val linkGroup: Int? = null,
    /** The slot the user works with: the one that receives "Add to slot" from search and watchlists. */
    val isActive: Boolean = false,
    /** True while the slot is shown full screen instead of in the grid. */
    val isFullscreen: Boolean = false,
)

/**
 * One-way events from a slot to the grid. The grid decides what happens: it owns the workspace state.
 * It has no value equality, so the grid must `remember` one instance per slot, or every recomposition redraws all slots.
 */
@Immutable
class SlotActions(
    /** The user wants another instrument in this slot (the grid opens the [InstrumentPicker]). */
    val onPickInstrument: () -> Unit = {},
    /** The user changed the timeframe inside the slot. */
    val onTimeframeChanged: (Timeframe) -> Unit = {},
    /** The user touched the slot, so it becomes the active one. */
    val onActivate: () -> Unit = {},
    /** The user asks to open or close the full-screen mode of this slot. */
    val onToggleFullscreen: () -> Unit = {},
)
