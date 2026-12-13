package app.trademonitoring.feature.workspace

import app.trademonitoring.core.domain.workspace.Layout

/** One cell of the grid, in grid units. A cell may span several columns or rows (the big slot of `1+3`). */
data class GridCell(val col: Int, val row: Int, val colSpan: Int = 1, val rowSpan: Int = 1) {
    fun transposed() = GridCell(col = row, row = col, colSpan = rowSpan, rowSpan = colSpan)
}

/** A grid of [columns] by [rows] units. [cells] are ordered like the slots: cell `i` shows slot `i`. */
data class GridSpec(val columns: Int, val rows: Int, val cells: List<GridCell>) {
    fun transposed() = GridSpec(columns = rows, rows = columns, cells = cells.map { it.transposed() })
}

/** Below this shorter side (dp) the screen is a phone: the grid shows at most [PHONE_MAX_SLOTS] slots. */
const val PHONE_MIN_SIDE_DP = 600
const val PHONE_MAX_SLOTS = 2

/** The grid of [layout] on a wide screen. [landscape] false turns every row into a column. */
fun gridSpec(layout: Layout, landscape: Boolean): GridSpec {
    val wide = when (layout) {
        Layout.ONE -> GridSpec(1, 1, listOf(GridCell(0, 0)))
        Layout.TWO -> uniform(columns = 2, rows = 1)
        Layout.THREE -> uniform(columns = 3, rows = 1)
        Layout.FOUR -> uniform(columns = 2, rows = 2)
        Layout.SIX -> uniform(columns = 3, rows = 2)
        Layout.NINE -> uniform(columns = 3, rows = 3)
        // One big slot on the left and three stacked on the right.
        Layout.ONE_PLUS_THREE -> GridSpec(
            columns = 3,
            rows = 3,
            cells = listOf(GridCell(0, 0, colSpan = 2, rowSpan = 3), GridCell(2, 0), GridCell(2, 1), GridCell(2, 2)),
        )
        // One big slot in the top-left corner and five around it.
        Layout.ONE_PLUS_FIVE -> GridSpec(
            columns = 3,
            rows = 3,
            cells = listOf(
                GridCell(0, 0, colSpan = 2, rowSpan = 2),
                GridCell(2, 0), GridCell(2, 1),
                GridCell(0, 2), GridCell(1, 2), GridCell(2, 2),
            ),
        )
    }
    return if (landscape) wide else wide.transposed()
}

/** True for a phone: the shorter side of the screen is below [PHONE_MIN_SIDE_DP]. */
fun isPhone(widthDp: Float, heightDp: Float): Boolean = minOf(widthDp, heightDp) < PHONE_MIN_SIDE_DP

/**
 * The grid for a screen of the given size. A phone shows one slot, or two for any bigger layout; the
 * other slots keep their instruments and show again on a tablet.
 */
fun gridSpecFor(layout: Layout, widthDp: Float, heightDp: Float): GridSpec {
    val landscape = widthDp >= heightDp
    val shown = if (isPhone(widthDp, heightDp)) {
        if (layout.slotCount == 1) Layout.ONE else Layout.TWO
    } else {
        layout
    }
    return gridSpec(shown, landscape)
}

private fun uniform(columns: Int, rows: Int) = GridSpec(
    columns,
    rows,
    List(columns * rows) { GridCell(col = it % columns, row = it / columns) },
)
