package app.trademonitoring.feature.chart

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HeaderPriceTest {
    /** Trades come up to ten times a second: the header must stay readable and still end on the latest price. */
    @Test
    fun `numbers change at most once per period and end on the last one`() = runTest {
        val trades = flow {
            for (price in 1..10) {
                emit(price)
                delay(100)
            }
        }
        val shown = mutableListOf<Pair<Long, Int>>()
        trades.atMostEvery(400).collect { shown += currentTime to it }

        assertEquals(1, shown.first().second)
        assertEquals(10, shown.last().second)
        assertEquals(emptyList(), shown.zipWithNext { a, b -> b.first - a.first }.filter { it < 400 })
        assertEquals(4, shown.size)
    }

    /** A quiet instrument: a price that comes after a pause must not wait for the period. */
    @Test
    fun `a number after a pause is shown at once`() = runTest {
        val trades = flow {
            emit(1)
            delay(1_000)
            emit(2)
        }
        val shown = mutableListOf<Pair<Long, Int>>()
        trades.atMostEvery(400).collect { shown += currentTime to it }

        assertEquals(listOf(0L to 1, 1_000L to 2), shown)
    }
}
