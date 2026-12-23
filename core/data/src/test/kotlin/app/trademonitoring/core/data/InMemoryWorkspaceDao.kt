package app.trademonitoring.core.data

import app.trademonitoring.core.database.ActiveStateEntity
import app.trademonitoring.core.database.SlotEntity
import app.trademonitoring.core.database.WorkspaceDao
import app.trademonitoring.core.database.WorkspaceEntity
import app.trademonitoring.core.database.WorkspaceWithSlots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [WorkspaceDao] in memory, with the same keys as the tables. */
class InMemoryWorkspaceDao : WorkspaceDao() {
    private val rows = MutableStateFlow<List<WorkspaceWithSlots>>(emptyList())
    private val state = MutableStateFlow<ActiveStateEntity?>(null)
    private var nextId = 1L

    override fun observeAll(): Flow<List<WorkspaceWithSlots>> = rows.map { it }

    override fun observeActiveState(): Flow<ActiveStateEntity?> = state

    override suspend fun activeState(): ActiveStateEntity? = state.value

    override suspend fun find(id: Long): WorkspaceWithSlots? = rows.value.firstOrNull { it.workspace.id == id }

    override suspend fun firstId(): Long? = rows.value.minOfOrNull { it.workspace.id }

    override suspend fun insert(workspace: WorkspaceEntity): Long {
        val id = nextId++
        rows.update { it + WorkspaceWithSlots(workspace.copy(id = id), emptyList()) }
        return id
    }

    override suspend fun upsertSlots(slots: List<SlotEntity>) {
        rows.update { all ->
            all.map { row ->
                val changed = slots.filter { it.workspaceId == row.workspace.id }.associateBy { it.slotIndex }
                row.copy(slots = (row.slots.associateBy { it.slotIndex } + changed).values.toList())
            }
        }
    }

    override suspend fun rename(id: Long, name: String) = change(id) { it.copy(name = name) }

    override suspend fun setLayout(id: Long, layout: String) = change(id) { it.copy(layout = layout) }

    override suspend fun delete(id: Long) {
        rows.update { all -> all.filterNot { it.workspace.id == id } }
    }

    override suspend fun saveActiveState(state: ActiveStateEntity) {
        this.state.value = state
    }

    private fun change(id: Long, transform: (WorkspaceEntity) -> WorkspaceEntity) {
        rows.update { all -> all.map { if (it.workspace.id == id) it.copy(workspace = transform(it.workspace)) else it } }
    }
}
