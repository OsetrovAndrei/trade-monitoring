package app.trademonitoring.core.testing

import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.domain.workspace.LinkGroup
import app.trademonitoring.core.domain.workspace.Slot
import app.trademonitoring.core.domain.workspace.Workspace
import app.trademonitoring.core.domain.workspace.WorkspaceRepository
import app.trademonitoring.core.domain.workspace.clampActiveSlot
import app.trademonitoring.core.domain.workspace.emptySlots
import app.trademonitoring.core.domain.workspace.resizeSlots
import app.trademonitoring.core.domain.workspace.updateSlot
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [WorkspaceRepository] with the same rules as the Room one, for ViewModel tests and previews. */
class FakeWorkspaceRepository(initial: List<Workspace> = emptyList()) : WorkspaceRepository {
    private val all = MutableStateFlow(initial)
    private val activeId = MutableStateFlow(initial.firstOrNull()?.id)
    private val activeSlot = MutableStateFlow<Int?>(null)
    /** Every slot a workspace has had, the ones its layout hides included. */
    private val allSlots = mutableMapOf<Long, List<Slot>>()
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    override val workspaces: Flow<List<Workspace>> = all
    override val activeWorkspace: Flow<Workspace?> =
        combine(all, activeId) { list, id -> list.firstOrNull { it.id == id } }
    override val activeSlotIndex: Flow<Int?> = activeSlot

    override suspend fun ensureWorkspace(): Long {
        activeId.value?.takeIf { id -> all.value.any { it.id == id } }?.let { return it }
        val id = all.value.firstOrNull()?.id ?: createWorkspace("Main", Layout.ONE)
        activeId.value = id
        return id
    }

    override suspend fun createWorkspace(name: String, layout: Layout): Long {
        val id = nextId++
        all.update { it + Workspace(id, name, layout, emptySlots(layout)) }
        return id
    }

    override suspend fun renameWorkspace(id: Long, name: String) = change(id) { it.copy(name = name) }

    override suspend fun deleteWorkspace(id: Long) {
        all.update { list -> list.filterNot { it.id == id } }
        if (activeId.value == id) {
            activeId.value = all.value.firstOrNull()?.id
            activeSlot.value = null
        }
    }

    override suspend fun setActiveWorkspace(id: Long) {
        if (all.value.any { it.id == id }) {
            activeId.value = id
            activeSlot.value = null
        }
    }

    override suspend fun setLayout(id: Long, layout: Layout) {
        change(id) {
            val stored = it.slots + allSlots[id].orEmpty().drop(it.slots.size)
            allSlots[id] = stored
            it.copy(layout = layout, slots = resizeSlots(stored, layout))
        }
        if (activeId.value == id) activeSlot.update { clampActiveSlot(it, layout) }
    }

    override suspend fun setActiveSlot(index: Int?) {
        val workspace = all.value.firstOrNull { it.id == activeId.value } ?: return
        activeSlot.value = index?.takeIf { it in workspace.slots.indices }
    }

    override suspend fun setSlotSymbol(workspaceId: Long, slotIndex: Int, symbol: Symbol?) =
        changeSlot(workspaceId, slotIndex) { it.copy(symbol = symbol) }

    override suspend fun setSlotTimeframe(workspaceId: Long, slotIndex: Int, timeframe: Timeframe) =
        changeSlot(workspaceId, slotIndex) { it.copy(timeframe = timeframe) }

    override suspend fun setSlotLinkGroup(workspaceId: Long, slotIndex: Int, group: LinkGroup) =
        changeSlot(workspaceId, slotIndex) { it.copy(linkGroup = group) }

    override suspend fun setActiveSlotSymbol(symbol: Symbol): Boolean {
        val workspaceId = activeId.value ?: return false
        val slotIndex = activeSlot.value ?: return false
        changeSlot(workspaceId, slotIndex) { it.copy(symbol = symbol) }
        return true
    }

    private fun change(id: Long, transform: (Workspace) -> Workspace) =
        all.update { list -> list.map { if (it.id == id) transform(it) else it } }

    private fun changeSlot(workspaceId: Long, slotIndex: Int, transform: (Slot) -> Slot) =
        change(workspaceId) { it.copy(slots = it.slots.updateSlot(slotIndex, transform)) }
}
