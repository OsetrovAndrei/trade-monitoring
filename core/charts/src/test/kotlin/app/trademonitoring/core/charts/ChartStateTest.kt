package app.trademonitoring.core.charts

import app.trademonitoring.core.charts.scale.TimeRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val MIN = 60_000L

class ChartStateTest {
    /** A touch must not stop a live chart: with the newest candle in view, the range moves on with each new candle. */
    @Test
    fun `a range moved with the newest candle in view follows new candles`() {
        val state = ChartState()
        state.moveTo(TimeRange(0, 10 * MIN), newestMs = 9 * MIN)
        assertEquals(TimeRange(0, 10 * MIN), state.visibleRange(9 * MIN))
        assertEquals(TimeRange(3 * MIN, 13 * MIN), state.visibleRange(12 * MIN))
    }

    /** Someone reading history must not be moved: a range without the newest candle stays put when candles arrive. */
    @Test
    fun `a range moved back into history stays`() {
        val state = ChartState()
        state.moveTo(TimeRange(0, 10 * MIN), newestMs = 11 * MIN)
        assertEquals(TimeRange(0, 10 * MIN), state.visibleRange(30 * MIN))
    }

    /** Whoever assigns the range (linked charts) decides alone where the chart is, whatever a gesture did before. */
    @Test
    fun `an assigned range is pinned and followLatest drops it`() {
        val state = ChartState()
        state.moveTo(TimeRange(0, 10 * MIN), newestMs = 9 * MIN)
        state.range = TimeRange(0, 5 * MIN)
        assertEquals(TimeRange(0, 5 * MIN), state.visibleRange(30 * MIN))
        state.followLatest()
        assertNull(state.visibleRange(30 * MIN))
    }
}
