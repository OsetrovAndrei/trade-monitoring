package app.trademonitoring.feature.workspace

import androidx.compose.runtime.Immutable
import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.domain.workspace.Slot
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

@Immutable
data class WorkspaceUiState(
    /** True until the active workspace has been read (or created on a fresh install). */
    val isLoading: Boolean = true,
    val workspaceId: Long? = null,
    val workspaceName: String = "",
    val layout: Layout = Layout.ONE,
    val slots: List<Slot> = emptyList(),
    val activeSlot: Int? = null,
    /** The slot shown full screen instead of the grid. */
    val fullscreenSlot: Int? = null,
    /** The slot whose instrument is being picked; the picker is shown while this is set. */
    val pickerSlot: Int? = null,
    val layoutSheetOpen: Boolean = false,
)

sealed interface WorkspaceEvent {
    data class ActivateSlot(val index: Int) : WorkspaceEvent
    data class PickInstrument(val index: Int) : WorkspaceEvent
    data class InstrumentPicked(val symbol: Symbol) : WorkspaceEvent
    data object DismissPicker : WorkspaceEvent
    data class ChangeTimeframe(val index: Int, val timeframe: Timeframe) : WorkspaceEvent
    data class ToggleFullscreen(val index: Int) : WorkspaceEvent
    data object CloseFullscreen : WorkspaceEvent
    data object OpenLayoutSheet : WorkspaceEvent
    data object DismissLayoutSheet : WorkspaceEvent
    data class SelectLayout(val layout: Layout) : WorkspaceEvent
}
