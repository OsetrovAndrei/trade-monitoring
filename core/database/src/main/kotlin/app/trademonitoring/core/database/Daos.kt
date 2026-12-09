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

@Dao
abstract class CandleDao {
    /** The newest [limit] candles, newest first. */
    @Query("SELECT * FROM candles WHERE symbol = :symbol AND timeframe = :timeframe ORDER BY openTimeMs DESC LIMIT :limit")
    abstract fun observeNewest(symbol: String, timeframe: String, limit: Int): Flow<List<CandleEntity>>

    @Query("SELECT MIN(openTimeMs) FROM candles WHERE symbol = :symbol AND timeframe = :timeframe")
    abstract suspend fun oldestOpenTime(symbol: String, timeframe: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(candles: List<CandleEntity>)

    /** Keeps the newest [keep] candles of one series and deletes the rest. */
    @Query(
        "DELETE FROM candles WHERE symbol = :symbol AND timeframe = :timeframe AND openTimeMs < " +
            "(SELECT MIN(openTimeMs) FROM (SELECT openTimeMs FROM candles WHERE symbol = :symbol AND timeframe = :timeframe " +
            "ORDER BY openTimeMs DESC LIMIT :keep))",
    )
    abstract suspend fun prune(symbol: String, timeframe: String, keep: Int)

    @Transaction
    open suspend fun upsertAndPrune(candles: List<CandleEntity>, keep: Int) {
        upsert(candles)
        candles.map { it.symbol to it.timeframe }.distinct().forEach { (symbol, tf) -> prune(symbol, tf, keep) }
    }
}
