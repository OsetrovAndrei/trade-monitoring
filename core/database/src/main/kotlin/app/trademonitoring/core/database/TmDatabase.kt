package app.trademonitoring.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The client database: workspaces, watchlists (this PR) and the candle cache (added with the REST client).
 * No schema export or migrations yet: nothing is released, so version 1 may still change.
 */
@Database(
    entities = [
        WorkspaceEntity::class,
        SlotEntity::class,
        ActiveStateEntity::class,
        WatchlistEntity::class,
        WatchlistItemEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TmDatabase : RoomDatabase() {
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun watchlistDao(): WatchlistDao
}
