package app.trademonitoring.server.exchange

import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap

/** Snapshot of one WebSocket connection to an exchange. */
@Serializable
data class StreamStatus(
    val name: String,
    val connected: Boolean,
    val reconnects: Int,
    val messages: Long,
    val lastMessageAtMs: Long?,
    val lastError: String?,
)

/** State of all adapter connections. Connections write it, `/status/exchanges` reads it. */
class StreamStatusRegistry {
    private val streams = ConcurrentHashMap<String, StreamStatus>()

    fun snapshot(): List<StreamStatus> = streams.values.sortedBy { it.name }

    internal fun update(name: String, change: (StreamStatus) -> StreamStatus) {
        streams.compute(name) { _, old -> change(old ?: StreamStatus(name, false, 0, 0, null, null)) }
    }
}
