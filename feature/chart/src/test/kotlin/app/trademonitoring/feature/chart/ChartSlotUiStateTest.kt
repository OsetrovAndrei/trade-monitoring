package app.trademonitoring.feature.chart

import app.trademonitoring.core.model.Timeframe
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChartSlotUiStateTest {
    @Test
    fun `a state of another series becomes the loading state of the asked one`() {
        val btc = ChartSlotUiState(symbol = BTC, timeframe = Timeframe.M1, candles = candles(1L..3L).map { it.toChart() })
        assertSame(btc, btc.forSlot(BTC, Timeframe.M1))

        val eth = btc.forSlot(ETH, Timeframe.M1)
        assertEquals(ETH, eth.symbol)
        assertTrue(eth.loading)
        assertTrue(eth.candles.isEmpty())

        val first = ChartSlotUiState().forSlot(BTC, Timeframe.H4) // before the engine's first state
        assertTrue(first.loading)
        assertEquals(Timeframe.H4, first.timeframe)

        val empty = ChartSlotUiState()
        assertSame(empty, empty.forSlot(null, Timeframe.M5))
    }
}
