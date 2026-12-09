package app.trademonitoring.core.domain.workspace

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SlotOpsTest {
    private val btc = Symbol("BINANCE:BTCUSDT")

    @Test
    fun `every layout has the expected slot count`() {
        assertEquals(listOf(1, 2, 3, 4, 6, 9, 4, 6), Layout.entries.map { it.slotCount })
        Layout.entries.forEach { assertEquals(it.slotCount, emptySlots(it).size) }
    }

    @Test
    fun `growing keeps the existing slots and adds empty ones`() {
        val current = emptySlots(Layout.TWO).updateSlot(1) { it.copy(symbol = btc, linkGroup = LinkGroup.A) }
        val grown = resizeSlots(current, Layout.FOUR)
        assertEquals(4, grown.size)
        assertEquals(btc, grown[1].symbol)
        assertEquals(LinkGroup.A, grown[1].linkGroup)
        assertEquals(null, grown[3].symbol)
        assertEquals(listOf(0, 1, 2, 3), grown.map { it.index })
    }

    @Test
    fun `shrinking drops the surplus slots`() {
        val current = emptySlots(Layout.NINE).updateSlot(8) { it.copy(symbol = btc) }
        assertEquals(listOf(0, 1), resizeSlots(current, Layout.TWO).map { it.index })
    }

    @Test
    fun `updateSlot changes one slot and keeps its index`() {
        val slots = emptySlots(Layout.THREE).updateSlot(2) { it.copy(index = 99, timeframe = Timeframe.M5) }
        assertEquals(Timeframe.M5, slots[2].timeframe)
        assertEquals(2, slots[2].index)
        assertEquals(Timeframe.H1, slots[0].timeframe)
        assertFailsWith<IllegalArgumentException> { slots.updateSlot(3) { it } }
    }

    @Test
    fun `the active slot is clamped to the new layout`() {
        assertEquals(1, clampActiveSlot(5, Layout.TWO))
        assertEquals(3, clampActiveSlot(3, Layout.FOUR))
        assertEquals(null, clampActiveSlot(null, Layout.FOUR))
    }
}
