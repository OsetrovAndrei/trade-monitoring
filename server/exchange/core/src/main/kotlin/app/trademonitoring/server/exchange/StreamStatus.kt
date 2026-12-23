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

    private val claimed = ConcurrentHashMap.newKeySet<String>()

    /**
     * Reserves a name for a new connection: [name] itself, or `name-2`, `name-3`... while another [ExchangeAdapter.trades]
     * collection holds it, so that their states stay apart. [release] frees the name; the last state stays visible.
     */
    internal fun claim(name: String): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) name else "$name-$it" }
        .first { claimed.add(it) }
        .also { streams.remove(it) }

    internal fun release(name: String) {
        claimed.remove(name)
    }

    internal fun update(name: String, change: (StreamStatus) -> StreamStatus) {
        streams.compute(name) { _, old -> change(old ?: StreamStatus(name, false, 0, 0, null, null)) }
    }
}
