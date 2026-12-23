package app.trademonitoring.core.data

import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.database.ActiveStateEntity
import app.trademonitoring.core.database.SlotEntity
import app.trademonitoring.core.database.WorkspaceDao
import app.trademonitoring.core.database.WorkspaceEntity
import app.trademonitoring.core.database.WorkspaceWithSlots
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomWorkspaceRepository(
    private val dao: WorkspaceDao,
    private val dispatchers: AppDispatchers,
) : WorkspaceRepository {

    override val workspaces: Flow<List<Workspace>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged().flowOn(dispatchers.io)

    override val activeWorkspace: Flow<Workspace?> =
        combine(workspaces, dao.observeActiveState()) { all, state -> all.firstOrNull { it.id == state?.workspaceId } }
            .distinctUntilChanged()
            .flowOn(dispatchers.io)

    override val activeSlotIndex: Flow<Int?> =
        dao.observeActiveState().map { it?.slotIndex }.distinctUntilChanged().flowOn(dispatchers.io)

    override suspend fun ensureWorkspace(): Long = withContext(dispatchers.io) {
        val activeId = dao.activeState()?.workspaceId
        if (activeId != null && dao.find(activeId) != null) return@withContext activeId
        val id = dao.firstId() ?: create("Main", Layout.ONE)
        dao.saveActiveState(ActiveStateEntity(workspaceId = id, slotIndex = dao.activeState()?.slotIndex))
        id
    }

    override suspend fun createWorkspace(name: String, layout: Layout): Long =
        withContext(dispatchers.io) { create(name, layout) }

    override suspend fun renameWorkspace(id: Long, name: String) = withContext(dispatchers.io) { dao.rename(id, name) }

    override suspend fun deleteWorkspace(id: Long) = withContext(dispatchers.io) {
        val wasActive = dao.activeState()?.workspaceId == id
        dao.delete(id)
        if (wasActive) {
            dao.saveActiveState(ActiveStateEntity(workspaceId = dao.firstId(), slotIndex = null))
        }
    }

    override suspend fun setActiveWorkspace(id: Long) = withContext(dispatchers.io) {
        if (dao.find(id) != null) dao.saveActiveState(ActiveStateEntity(workspaceId = id, slotIndex = null))
    }

    override suspend fun setLayout(id: Long, layout: Layout) = withContext(dispatchers.io) {
        val current = dao.find(id) ?: return@withContext
        // The shown slots, repaired if rows are missing; the hidden ones past the layout are already stored.
        val slots = resizeSlots(current.slots.sortedBy { it.slotIndex }.map { it.toDomain() }, layout)
        dao.resize(id, layout.name, slots.map { it.toEntity(id) })
        val state = dao.activeState()
        if (state?.workspaceId == id) {
            dao.saveActiveState(state.copy(slotIndex = clampActiveSlot(state.slotIndex, layout)))
        }
    }

    override suspend fun setActiveSlot(index: Int?) = withContext(dispatchers.io) {
        val state = dao.activeState() ?: return@withContext
        val workspace = state.workspaceId?.let { dao.find(it) }?.toDomain() ?: return@withContext
        val valid = index?.takeIf { it in workspace.slots.indices }
        dao.saveActiveState(state.copy(slotIndex = valid))
    }

    override suspend fun setSlotSymbol(workspaceId: Long, slotIndex: Int, symbol: Symbol?) =
        updateSlot(workspaceId, slotIndex) { it.copy(symbol = symbol) }

    override suspend fun setSlotTimeframe(workspaceId: Long, slotIndex: Int, timeframe: Timeframe) =
        updateSlot(workspaceId, slotIndex) { it.copy(timeframe = timeframe) }

    override suspend fun setSlotLinkGroup(workspaceId: Long, slotIndex: Int, group: LinkGroup) =
        updateSlot(workspaceId, slotIndex) { it.copy(linkGroup = group) }

    override suspend fun setActiveSlotSymbol(symbol: Symbol): Boolean = withContext(dispatchers.io) {
        val state = dao.activeState()
        val workspaceId = state?.workspaceId
        val slotIndex = state?.slotIndex
        if (workspaceId == null || slotIndex == null) return@withContext false
        updateSlot(workspaceId, slotIndex) { it.copy(symbol = symbol) }
        true
    }

    private suspend fun create(name: String, layout: Layout): Long =
        dao.create(
            WorkspaceEntity(name = name, layout = layout.name),
            emptySlots(layout).map { it.toEntity(workspaceId = 0) },
        )

    private suspend fun updateSlot(workspaceId: Long, slotIndex: Int, transform: (Slot) -> Slot) =
        withContext(dispatchers.io) {
            val workspace = dao.find(workspaceId)?.toDomain() ?: return@withContext
            val updated = workspace.slots.updateSlot(slotIndex, transform)[slotIndex]
            dao.upsertSlots(listOf(updated.toEntity(workspaceId)))
        }
}

private fun WorkspaceWithSlots.toDomain(): Workspace {
    val layout = Layout.entries.firstOrNull { it.name == workspace.layout } ?: Layout.ONE
    val stored = slots.sortedBy { it.slotIndex }.map { it.toDomain() }
    // Repair a row set that does not match the layout, instead of crashing the grid.
    return Workspace(workspace.id, workspace.name, layout, resizeSlots(stored, layout))
}

private fun SlotEntity.toDomain() = Slot(
    index = slotIndex,
    symbol = symbol?.let(Symbol::parseOrNull),
    timeframe = Timeframe.fromCode(timeframe) ?: Timeframe.H1,
    linkGroup = LinkGroup.entries.firstOrNull { it.name == linkGroup } ?: LinkGroup.NONE,
)

private fun Slot.toEntity(workspaceId: Long) = SlotEntity(
    workspaceId = workspaceId,
    slotIndex = index,
    symbol = symbol?.value,
    timeframe = timeframe.code,
    linkGroup = linkGroup.name,
)
