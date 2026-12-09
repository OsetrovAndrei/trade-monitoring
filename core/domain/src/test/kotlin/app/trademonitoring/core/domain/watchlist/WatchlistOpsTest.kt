package app.trademonitoring.core.domain.watchlist

import app.trademonitoring.core.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class WatchlistOpsTest {
    private val a = Symbol("BINANCE:BTCUSDT")
    private val b = Symbol("BYBIT:ETHUSDT")
    private val c = Symbol("KRAKEN:AAPLx")

    @Test
    fun `a symbol is added once`() {
        assertEquals(listOf(a, b), listOf(a).withSymbol(b).withSymbol(b))
    }

    @Test
    fun `moving clamps the position and ignores unknown symbols`() {
        val list = listOf(a, b, c)
        assertEquals(listOf(c, a, b), list.movedTo(c, 0))
        assertEquals(listOf(b, c, a), list.movedTo(a, 99))
        assertEquals(listOf(b, a, c), list.movedTo(a, 1))
        assertEquals(list, list.movedTo(Symbol("BINANCE:XRPUSDT"), 0))
        assertEquals(listOf(c, a, b), list.movedTo(c, -5))
    }
}
