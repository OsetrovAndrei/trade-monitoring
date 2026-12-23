package app.trademonitoring.core.domain.market

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val HOUR = 3_600_000L

class DayChangeTest {
    /** Hourly candles at [hours], closing at 110 except hour 6 (100). */
    private fun change(hours: List<Long>, close: (Long) -> Double = { if (it == 6L) 100.0 else 110.0 }) =
        dayChangePercent(hours.size, HOUR, { hours[it] * HOUR }, { close(hours[it]) })

    @Test
    fun `the last close against the close 24 hours before the last candle`() {
        assertEquals(10.0, change((0L..30L).toList())!!, 1e-9) // 30 h - 24 h = hour 6
    }

    @Test
    fun `a series shorter than a day has no change`() {
        assertNull(change((10L..30L).toList()))
    }

    @Test
    fun `a hole at the reference gives no change instead of one against an old price`() {
        // Hours 2..20 are missing: the newest candle at or before hour 6 is hour 1, five hours early.
        assertNull(change((0L..1L) + (21L..30L)))
        // A hole elsewhere does not matter.
        assertEquals(10.0, change((0L..10L) + (20L..30L))!!, 1e-9)
    }

    @Test
    fun `a zero reference close gives no change`() {
        assertNull(change((0L..30L).toList()) { 0.0 })
    }

    @Test
    fun `daily candles compare with the previous day`() {
        val days = listOf(100.0, 120.0)
        assertEquals(20.0, dayChangePercent(2, DAY_MS, { it * DAY_MS }, { days[it] })!!, 1e-9)
    }
}
