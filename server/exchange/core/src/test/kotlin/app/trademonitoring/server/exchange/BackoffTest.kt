package app.trademonitoring.server.exchange

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class BackoffTest {
    /** Random, который всегда даёт 0: паузы без случайной добавки. */
    private val noJitter = object : Random() {
        override fun nextBits(bitCount: Int) = 0
    }

    @Test
    fun `doubles up to the cap and resets`() {
        val backoff = Backoff(initial = 1.seconds, max = 8.seconds, random = noJitter)
        assertEquals(listOf(1, 2, 4, 8, 8).map { it.seconds }, List(5) { backoff.next() })
        backoff.reset()
        assertEquals(1.seconds, backoff.next())
    }

    @Test
    fun `jitter adds at most 20 percent`() {
        val backoff = Backoff(initial = 10.seconds, max = 10.seconds)
        repeat(100) {
            val d = backoff.next()
            assertTrue(d >= 10.seconds && d <= 12.seconds, "unexpected $d")
        }
    }
}
