package app.trademonitoring.server.platform

import io.nats.client.Connection
import io.nats.client.Nats
import io.nats.client.Options
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.BufferOverflow
import java.time.Duration

/**
 * Шина на NATS. Core NATS для рыночного потока (низкая задержка, без хранения);
 * JetStream-потоки для событий, которые нельзя терять (алерты, новости), добавляются
 * в сервисах через [connection] по мере появления этих функций.
 */
class NatsEventBus(url: String, connectionName: String) : EventBus {
    val connection: Connection = Nats.connect(
        Options.Builder()
            .server(url)
            .connectionName(connectionName)
            .maxReconnects(-1)
            .reconnectWait(Duration.ofSeconds(1))
            .build(),
    )

    override suspend fun publish(subject: String, payload: ByteArray) {
        connection.publish(subject, payload)
    }

    override fun subscribe(pattern: String): Flow<BusMessage> = callbackFlow {
        val dispatcher = connection.createDispatcher { msg -> trySend(BusMessage(msg.subject, msg.data)) }
        dispatcher.subscribe(pattern)
        awaitClose { connection.closeDispatcher(dispatcher) }
    }.buffer(capacity = 4096, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override fun close() {
        connection.close()
    }
}
