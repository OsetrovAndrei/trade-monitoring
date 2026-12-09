package app.trademonitoring.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The client database: workspaces, watchlists and the candle cache.
 * No schema export or migrations yet: nothing is released, so version 1 may still change.
 */
@Database(
    entities = [
        WorkspaceEntity::class,
        SlotEntity::class,
        ActiveStateEntity::class,
        WatchlistEntity::class,
        WatchlistItemEntity::class,
        CandleEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TmDatabase : RoomDatabase() {
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun candleDao(): CandleDao
}
