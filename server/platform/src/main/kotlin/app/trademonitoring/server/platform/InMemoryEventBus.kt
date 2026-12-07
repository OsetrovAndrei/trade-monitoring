package app.trademonitoring.server.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter

/** Шина в памяти процесса. Для тестов и событий внутри одного сервиса. */
class InMemoryEventBus(bufferCapacity: Int = 1024) : EventBus {
    private val flow = MutableSharedFlow<BusMessage>(extraBufferCapacity = bufferCapacity)

    override suspend fun publish(subject: String, payload: ByteArray) {
        flow.emit(BusMessage(subject, payload))
    }

    override fun subscribe(pattern: String): Flow<BusMessage> =
        flow.filter { subjectMatches(pattern, it.subject) }

    /** Число активных подписчиков; нужно тестам, чтобы дождаться подписки. */
    val subscriberCount get() = flow.subscriptionCount

    override fun close() = Unit
}
