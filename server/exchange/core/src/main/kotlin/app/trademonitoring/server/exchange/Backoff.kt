package app.trademonitoring.server.exchange

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Delay before reconnecting: doubles up to [max], plus random jitter of up to 20%,
 * so that after an exchange outage all connections don't rush back in the same second.
 * Exchanges ban frequent reconnects (Bybit: at most 500 connections per 5 minutes).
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
