package app.trademonitoring.core.network

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackoffTest {
    @Test
    fun `delay doubles up to the cap`() {
        val backoff = Backoff(initialMs = 1_000, maxMs = 30_000, jitter = 0.0)
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (0..6).map { backoff.delayMs(it) })
        assertEquals(30_000L, backoff.delayMs(500))
    }

    @Test
    fun `jitter stays within its bounds`() {
        val backoff = Backoff(initialMs = 1_000, maxMs = 30_000, jitter = 0.2, random = Random(7))
        repeat(200) {
            val d = backoff.delayMs(2)
            assertTrue(d in 3_200..4_800, "delay $d")
        }
    }
}
