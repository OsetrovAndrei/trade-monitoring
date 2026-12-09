package app.trademonitoring.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// Enums and symbols are stored as strings (layout name, Timeframe code, "EXCHANGE:TICKER") so a schema never
// depends on enum ordinals.

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val layout: String,
)

@Entity(
    tableName = "slots",
    primaryKeys = ["workspaceId", "slotIndex"],
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SlotEntity(
    val workspaceId: Long,
    val slotIndex: Int,
    val symbol: String?,
    val timeframe: String,
    val linkGroup: String,
)

data class WorkspaceWithSlots(
    @Embedded val workspace: WorkspaceEntity,
    @Relation(parentColumn = "id", entityColumn = "workspaceId") val slots: List<SlotEntity>,
)

/** A single row (id 0): which workspace and slot are active. [workspaceId] is nulled when that workspace is deleted. */
@Entity(
    tableName = "active_state",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("workspaceId")],
)
data class ActiveStateEntity(
    @PrimaryKey val id: Int = 0,
    val workspaceId: Long?,
    val slotIndex: Int?,
)

@Entity(tableName = "watchlists")
data class WatchlistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "watchlist_items",
    primaryKeys = ["watchlistId", "symbol"],
    foreignKeys = [
        ForeignKey(
            entity = WatchlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["watchlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WatchlistItemEntity(
    val watchlistId: Long,
    val symbol: String,
    val position: Int,
)

data class WatchlistWithItems(
    @Embedded val watchlist: WatchlistEntity,
    @Relation(parentColumn = "id", entityColumn = "watchlistId") val items: List<WatchlistItemEntity>,
)

/** A cached candle. The key is one candle of one symbol and timeframe, so re-fetching a page just overwrites. */
@Entity(tableName = "candles", primaryKeys = ["symbol", "timeframe", "openTimeMs"])
data class CandleEntity(
    val symbol: String,
    val timeframe: String,
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean,
)
