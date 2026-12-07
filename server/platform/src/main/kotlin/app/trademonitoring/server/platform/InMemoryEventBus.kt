package app.trademonitoring.server.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter

/** In-process bus. For tests and for events within a single service. */
class InMemoryEventBus(bufferCapacity: Int = 1024) : EventBus {
    private val flow = MutableSharedFlow<BusMessage>(extraBufferCapacity = bufferCapacity)

    override suspend fun publish(subject: String, payload: ByteArray) {
        flow.emit(BusMessage(subject, payload))
    }

    override fun subscribe(pattern: String): Flow<BusMessage> =
        flow.filter { subjectMatches(pattern, it.subject) }

    /** Number of active subscribers; tests use it to wait for a subscription. */
    val subscriberCount get() = flow.subscriptionCount

    override fun close() = Unit
}
