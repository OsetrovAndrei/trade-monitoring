package app.trademonitoring.server.exchange

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Пауза перед переподключением: растёт вдвое до [max], плюс случайная добавка до 20%,
 * чтобы после сбоя биржи все соединения не ломились обратно в одну и ту же секунду.
 * Биржи банят за частые переподключения (Bybit: не больше 500 соединений за 5 минут).
 */
class Backoff(
    private val initial: Duration = 1.seconds,
    private val max: Duration = 30.seconds,
    private val random: Random = Random.Default,
) {
    private var attempt = 0

    fun next(): Duration {
        val base = (initial * (1 shl attempt.coerceAtMost(20))).coerceAtMost(max)
        if (base < max) attempt++
        val jitter = (base.inWholeMilliseconds * 0.2 * random.nextDouble()).toLong().milliseconds
        return base + jitter
    }

    fun reset() {
        attempt = 0
    }
}
