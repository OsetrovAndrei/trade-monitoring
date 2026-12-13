package app.trademonitoring.feature.workspace

import app.trademonitoring.core.domain.workspace.Layout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GridGeometryTest {
    @Test
    fun everyLayoutHasOneCellPerSlot() {
        for (layout in Layout.entries) {
            for (landscape in listOf(true, false)) {
                assertEquals(layout.slotCount, gridSpec(layout, landscape).cells.size, "$layout landscape=$landscape")
            }
        }
    }

    @Test
    fun cellsStayInsideTheGridAndDoNotOverlap() {
        for (layout in Layout.entries) {
            for (landscape in listOf(true, false)) {
                val spec = gridSpec(layout, landscape)
                val taken = mutableSetOf<Pair<Int, Int>>()
                spec.cells.forEach { cell ->
                    assertTrue(cell.col + cell.colSpan <= spec.columns && cell.row + cell.rowSpan <= spec.rows, "$layout $cell")
                    for (c in cell.col until cell.col + cell.colSpan) {
                        for (r in cell.row until cell.row + cell.rowSpan) {
                            assertTrue(taken.add(c to r), "$layout overlaps at $c,$r")
                        }
                    }
                }
                // The big-slot layouts and the uniform ones fill the whole grid.
                assertEquals(spec.columns * spec.rows, taken.size, "$layout has holes")
            }
        }
    }

    @Test
    fun portraitSwapsRowsAndColumns() {
        val wide = gridSpec(Layout.THREE, landscape = true)
        val tall = gridSpec(Layout.THREE, landscape = false)
        assertEquals(3 to 1, wide.columns to wide.rows)
        assertEquals(1 to 3, tall.columns to tall.rows)
    }

    @Test
    fun onePlusThreeHasABigSlotOnTheLeft() {
        val spec = gridSpec(Layout.ONE_PLUS_THREE, landscape = true)
        assertEquals(GridCell(0, 0, colSpan = 2, rowSpan = 3), spec.cells.first())
    }

    @Test
    fun phoneShowsAtMostTwoSlots() {
        assertTrue(isPhone(400f, 800f))
        assertFalse(isPhone(1280f, 800f))
        assertEquals(1, gridSpecFor(Layout.ONE, 400f, 800f).cells.size)
        assertEquals(2, gridSpecFor(Layout.NINE, 400f, 800f).cells.size)
        // A portrait phone stacks its two slots.
        assertEquals(1 to 2, gridSpecFor(Layout.FOUR, 400f, 800f).let { it.columns to it.rows })
    }

    @Test
    fun tabletShowsTheWholeLayout() {
        assertEquals(9, gridSpecFor(Layout.NINE, 1280f, 800f).cells.size)
        assertEquals(6, gridSpecFor(Layout.ONE_PLUS_FIVE, 800f, 1280f).cells.size)
    }
}
