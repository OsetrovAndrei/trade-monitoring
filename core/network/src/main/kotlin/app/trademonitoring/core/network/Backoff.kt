package app.trademonitoring.core.network

import kotlin.random.Random

/**
 * Reconnect delay: [initialMs] doubled per failed attempt up to [maxMs], with ±[jitter] so many clients
 * do not reconnect in lockstep. [attempt] counts from 0.
 */
class Backoff(
    private val initialMs: Long = 1_000,
    private val maxMs: Long = 30_000,
    private val jitter: Double = 0.2,
    private val random: Random = Random.Default,
) {
    fun delayMs(attempt: Int): Long {
        require(attempt >= 0) { "attempt must not be negative" }
        val base = if (attempt >= 20) maxMs else minOf(maxMs, initialMs shl attempt)
        val factor = 1.0 + (random.nextDouble() * 2 - 1) * jitter
        return (base * factor).toLong().coerceIn(1, maxMs)
    }
}
