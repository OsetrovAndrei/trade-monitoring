package app.trademonitoring.core.domain.workspace

/** Empty slots for [layout], indexed from 0. */
fun emptySlots(layout: Layout): List<Slot> = List(layout.slotCount) { Slot(index = it) }

/**
 * Slots for [layout] that keep what the user already set: the first slots are kept as they are,
 * extra slots start empty and surplus slots are dropped.
 */
fun resizeSlots(current: List<Slot>, layout: Layout): List<Slot> =
    List(layout.slotCount) { i -> current.getOrNull(i)?.copy(index = i) ?: Slot(index = i) }

/** Replaces the slot at [index] with the result of [transform]; the index itself cannot change. */
fun List<Slot>.updateSlot(index: Int, transform: (Slot) -> Slot): List<Slot> {
    require(index in indices) { "Slot $index is outside 0..${lastIndex}" }
    return mapIndexed { i, slot -> if (i == index) transform(slot).copy(index = i) else slot }
}

/**
 * The active slot after the layout changed: the same index if it still exists, otherwise the last slot.
 * Null stays null.
 */
fun clampActiveSlot(activeSlot: Int?, layout: Layout): Int? = activeSlot?.coerceIn(0, layout.slotCount - 1)
