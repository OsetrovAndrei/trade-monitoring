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
        assertTrue(isPhone(400))
        assertFalse(isPhone(600))
        assertEquals(1, gridSpecFor(Layout.ONE, 400f, 700f, smallestScreenDp = 400).cells.size)
        assertEquals(2, gridSpecFor(Layout.NINE, 400f, 700f, smallestScreenDp = 400).cells.size)
        // A portrait phone stacks its two slots.
        assertEquals(1 to 2, gridSpecFor(Layout.FOUR, 400f, 700f, smallestScreenDp = 400).let { it.columns to it.rows })
    }

    @Test
    fun tabletShowsTheWholeLayout() {
        assertEquals(9, gridSpecFor(Layout.NINE, 1280f, 650f, smallestScreenDp = 800).cells.size)
        assertEquals(6, gridSpecFor(Layout.ONE_PLUS_FIVE, 800f, 1100f, smallestScreenDp = 800).cells.size)
    }

    /** Tab S3 landscape: the top bar and the tabs leave the grid less than 600 dp of height. */
    @Test
    fun tabletStaysATabletWhenTheGridAreaIsLow() {
        val spec = gridSpecFor(Layout.FOUR, 1000f, 590f, smallestScreenDp = 768)
        assertEquals(4, spec.cells.size)
        assertEquals(2 to 2, spec.columns to spec.rows)
    }

    @Test
    fun phoneIsOfferedOnlyTheLayoutsItCanShow() {
        assertEquals(listOf(Layout.ONE, Layout.TWO), layoutChoices(phone = true))
        assertEquals(Layout.entries.toList(), layoutChoices(phone = false))
    }

    @Test
    fun phoneMarksTheChoiceThatMatchesWhatItShows() {
        assertEquals(Layout.TWO, selectedChoice(Layout.NINE, phone = true))
        assertEquals(Layout.ONE, selectedChoice(Layout.ONE, phone = true))
        assertEquals(Layout.NINE, selectedChoice(Layout.NINE, phone = false))
    }
}
