package app.trademonitoring.server.market

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.TimeSource

/** Spaces calls to an exchange: [await] returns at least [interval] after the previous one did. */
class Throttle(private val interval: Duration, private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic) {
    private val mutex = Mutex()
    private var next = clock.markNow()

    suspend fun await() = mutex.withLock {
        delay(-next.elapsedNow())
        next = clock.markNow() + interval
    }
}
