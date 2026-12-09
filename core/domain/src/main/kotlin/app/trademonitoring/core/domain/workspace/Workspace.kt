package app.trademonitoring.core.domain.workspace

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/** Grid layouts. [slotCount] is the number of slots the grid shows (a phone may show fewer, that is a UI matter). */
enum class Layout(val slotCount: Int) {
    ONE(1),
    TWO(2),
    THREE(3),
    FOUR(4),
    SIX(6),
    NINE(9),
    ONE_PLUS_THREE(4),
    ONE_PLUS_FIVE(6),
}

/**
 * Slots with the same group follow one instrument and timeframe (stream 3.1 implements the syncing).
 * [NONE] means the slot is independent.
 */
enum class LinkGroup { NONE, A, B, C, D }

/** One grid cell. [symbol] is null for an empty slot. */
data class Slot(
    val index: Int,
    val symbol: Symbol? = null,
    val timeframe: Timeframe = Timeframe.H1,
    val linkGroup: LinkGroup = LinkGroup.NONE,
)

data class Workspace(
    val id: Long,
    val name: String,
    val layout: Layout,
    /** Always [Layout.slotCount] slots, ordered by index. */
    val slots: List<Slot>,
)
