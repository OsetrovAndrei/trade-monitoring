package app.trademonitoring.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.domain.workspace.WorkspaceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What lives only on screen: nothing here is saved, so a restart opens the grid, not a picker or full screen. */
private data class Transient(
    val fullscreenSlot: Int? = null,
    val pickerSlot: Int? = null,
    val layoutSheetOpen: Boolean = false,
)

@HiltViewModel
class WorkspaceViewModel @Inject constructor(
    private val repository: WorkspaceRepository,
) : ViewModel() {
    private val transient = MutableStateFlow(Transient())

    val state: StateFlow<WorkspaceUiState> = combine(
        repository.activeWorkspace,
        repository.activeSlotIndex,
        transient,
    ) { workspace, activeSlot, local ->
        if (workspace == null) {
            WorkspaceUiState(isLoading = true)
        } else {
            val slotCount = workspace.slots.size
            WorkspaceUiState(
                isLoading = false,
                workspaceId = workspace.id,
                workspaceName = workspace.name,
                layout = workspace.layout,
                slots = workspace.slots,
                activeSlot = activeSlot?.takeIf { it in 0 until slotCount },
                // A layout change or another workspace may remove the slot, then the grid shows again.
                fullscreenSlot = local.fullscreenSlot?.takeIf { it in 0 until slotCount },
                pickerSlot = local.pickerSlot?.takeIf { it in 0 until slotCount },
                layoutSheetOpen = local.layoutSheetOpen,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WorkspaceUiState())

    init {
        // Restores the saved active workspace, or creates the default one on a fresh install.
        viewModelScope.launch { repository.ensureWorkspace() }
    }

    fun onEvent(event: WorkspaceEvent) {
        when (event) {
            is WorkspaceEvent.ActivateSlot -> launch { repository.setActiveSlot(event.index) }
            is WorkspaceEvent.PickInstrument -> {
                transient.update { it.copy(pickerSlot = event.index) }
                launch { repository.setActiveSlot(event.index) }
            }
            is WorkspaceEvent.InstrumentPicked -> {
                val current = state.value
                val slot = current.pickerSlot
                val workspaceId = current.workspaceId
                transient.update { it.copy(pickerSlot = null) }
                if (slot != null && workspaceId != null) {
                    launch { repository.setSlotSymbol(workspaceId, slot, event.symbol) }
                }
            }
            WorkspaceEvent.DismissPicker -> transient.update { it.copy(pickerSlot = null) }
            is WorkspaceEvent.ChangeTimeframe -> state.value.workspaceId?.let { id ->
                launch { repository.setSlotTimeframe(id, event.index, event.timeframe) }
            }
            is WorkspaceEvent.ToggleFullscreen -> transient.update {
                it.copy(fullscreenSlot = if (it.fullscreenSlot == event.index) null else event.index)
            }
            WorkspaceEvent.CloseFullscreen -> transient.update { it.copy(fullscreenSlot = null) }
            WorkspaceEvent.OpenLayoutSheet -> transient.update { it.copy(layoutSheetOpen = true) }
            WorkspaceEvent.DismissLayoutSheet -> transient.update { it.copy(layoutSheetOpen = false) }
            is WorkspaceEvent.SelectLayout -> {
                transient.update { it.copy(layoutSheetOpen = false, fullscreenSlot = null, pickerSlot = null) }
                state.value.workspaceId?.let { id -> launch { repository.setLayout(id, event.layout) } }
            }
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
