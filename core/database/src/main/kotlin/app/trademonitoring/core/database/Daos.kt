package app.trademonitoring.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WorkspaceDao {
    @Transaction
    @Query("SELECT * FROM workspaces ORDER BY id")
    abstract fun observeAll(): Flow<List<WorkspaceWithSlots>>

    @Query("SELECT * FROM active_state WHERE id = 0")
    abstract fun observeActiveState(): Flow<ActiveStateEntity?>

    @Query("SELECT * FROM active_state WHERE id = 0")
    abstract suspend fun activeState(): ActiveStateEntity?

    @Transaction
    @Query("SELECT * FROM workspaces WHERE id = :id")
    abstract suspend fun find(id: Long): WorkspaceWithSlots?

    @Query("SELECT id FROM workspaces ORDER BY id LIMIT 1")
    abstract suspend fun firstId(): Long?

    @Insert
    abstract suspend fun insert(workspace: WorkspaceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSlots(slots: List<SlotEntity>)

    @Query("DELETE FROM slots WHERE workspaceId = :workspaceId AND slotIndex >= :fromIndex")
    abstract suspend fun deleteSlotsFrom(workspaceId: Long, fromIndex: Int)

    @Query("UPDATE workspaces SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("UPDATE workspaces SET layout = :layout WHERE id = :id")
    abstract suspend fun setLayout(id: Long, layout: String)

    @Query("DELETE FROM workspaces WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveActiveState(state: ActiveStateEntity)

    @Transaction
    open suspend fun create(workspace: WorkspaceEntity, slots: List<SlotEntity>): Long {
        val id = insert(workspace)
        upsertSlots(slots.map { it.copy(workspaceId = id) })
        return id
    }

    @Transaction
    open suspend fun resize(id: Long, layout: String, slots: List<SlotEntity>) {
        setLayout(id, layout)
        deleteSlotsFrom(id, slots.size)
        upsertSlots(slots)
    }
}

@Dao
abstract class WatchlistDao {
    @Transaction
    @Query("SELECT * FROM watchlists ORDER BY id")
    abstract fun observeAll(): Flow<List<WatchlistWithItems>>

    @Transaction
    @Query("SELECT * FROM watchlists WHERE id = :id")
    abstract suspend fun find(id: Long): WatchlistWithItems?

    @Insert
    abstract suspend fun insert(watchlist: WatchlistEntity): Long

    @Query("UPDATE watchlists SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM watchlists WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM watchlist_items WHERE watchlistId = :watchlistId")
    abstract suspend fun clearItems(watchlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItems(items: List<WatchlistItemEntity>)

    /** Replaces the whole ordered list of a watchlist in one transaction. */
    @Transaction
    open suspend fun replaceItems(watchlistId: Long, items: List<WatchlistItemEntity>) {
        clearItems(watchlistId)
        insertItems(items)
    }
}
