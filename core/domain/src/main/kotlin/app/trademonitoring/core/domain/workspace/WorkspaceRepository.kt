package app.trademonitoring.core.domain.workspace

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow

/**
 * Workspaces (named grids), their slots with the link group, and the active workspace and slot.
 * Implemented in `core:data` on Room; `core:testing` has an in-memory fake.
 */
interface WorkspaceRepository {
    val workspaces: Flow<List<Workspace>>

    /** The workspace the grid shows; null only before [ensureWorkspace] ran on an empty database. */
    val activeWorkspace: Flow<Workspace?>

    /** The slot that "Add to slot" writes to, or null when none is selected. */
    val activeSlotIndex: Flow<Int?>

    /** Returns the active workspace id and creates a default `Main` workspace (one slot) if there is none. */
    suspend fun ensureWorkspace(): Long

    suspend fun createWorkspace(name: String, layout: Layout): Long

    suspend fun renameWorkspace(id: Long, name: String)

    /** Deletes it; when it was active, the first remaining workspace becomes active. */
    suspend fun deleteWorkspace(id: Long)

    suspend fun setActiveWorkspace(id: Long)

    /**
     * Changes the layout. Slots that no longer fit are hidden, not lost: a larger layout shows them again
     * (see [resizeSlots]).
     */
    suspend fun setLayout(id: Long, layout: Layout)

    suspend fun setActiveSlot(index: Int?)

    suspend fun setSlotSymbol(workspaceId: Long, slotIndex: Int, symbol: Symbol?)

    suspend fun setSlotTimeframe(workspaceId: Long, slotIndex: Int, timeframe: Timeframe)

    suspend fun setSlotLinkGroup(workspaceId: Long, slotIndex: Int, group: LinkGroup)

    /** Writes [symbol] into the active slot of the active workspace. Returns false when no slot is active. */
    suspend fun setActiveSlotSymbol(symbol: Symbol): Boolean
}
