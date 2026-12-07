package app.trademonitoring.server.exchange

import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap

/** Снимок состояния одного WebSocket-соединения с биржей. */
@Serializable
data class StreamStatus(
    val name: String,
    val connected: Boolean,
    val reconnects: Int,
    val messages: Long,
    val lastMessageAtMs: Long?,
    val lastError: String?,
)

/** Состояние всех соединений адаптера. Пишут соединения, читает `/status/exchanges`. */
class StreamStatusRegistry {
    private val streams = ConcurrentHashMap<String, StreamStatus>()

    fun snapshot(): List<StreamStatus> = streams.values.sortedBy { it.name }

    internal fun update(name: String, change: (StreamStatus) -> StreamStatus) {
        streams.compute(name) { _, old -> change(old ?: StreamStatus(name, false, 0, 0, null, null)) }
    }
}
