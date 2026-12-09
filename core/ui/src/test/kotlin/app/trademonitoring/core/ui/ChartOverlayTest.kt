package app.trademonitoring.core.ui

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class ChartOverlayTest {
    private val btc = Symbol("BINANCE:BTCUSDT")

    /** Overlays that have not emitted yet count as empty, so the first emissions may be empty lists. */
    private suspend fun ReceiveTurbine<List<ChartMarker>>.awaitNonEmpty(): List<ChartMarker> {
        var item = awaitItem()
        while (item.isEmpty()) item = awaitItem()
        return item
    }

    private class FakeOverlay(override val id: String, val markers: MutableStateFlow<List<ChartMarker>>) : ChartOverlay {
        override fun markers(symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>> = markers
    }

    @Test
    fun `no overlays give one empty list`() = runTest {
        mergeMarkers(emptyList(), btc, Timeframe.H1).test {
            assertEquals(emptyList(), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `markers of all overlays are merged and ordered by time`() = runTest {
        val news = FakeOverlay("news", MutableStateFlow(listOf(ChartMarker("n1", 300), ChartMarker("n2", 100))))
        val alerts = FakeOverlay("alerts", MutableStateFlow(listOf(ChartMarker("a1", 200, MarkerTone.Negative))))
        mergeMarkers(listOf(news, alerts), btc, Timeframe.H1).test {
            assertEquals(listOf("news:n2", "alerts:a1", "news:n1"), awaitNonEmpty().map { it.id })
        }
    }

    @Test
    fun `a change in one overlay emits the merged list again`() = runTest {
        val source = MutableStateFlow(listOf(ChartMarker("n1", 100)))
        val news = FakeOverlay("news", source)
        val alerts = FakeOverlay("alerts", MutableStateFlow(listOf(ChartMarker("a1", 200))))
        mergeMarkers(listOf(news, alerts), btc, Timeframe.H1).test {
            assertEquals(listOf("news:n1", "alerts:a1"), awaitNonEmpty().map { it.id })
            source.value = listOf(ChartMarker("n1", 100), ChartMarker("n2", 150))
            assertEquals(listOf("news:n1", "news:n2", "alerts:a1"), awaitItem().map { it.id })
        }
    }

    @Test
    fun `equal marker ids in different overlays stay distinct`() = runTest {
        val a = FakeOverlay("a", MutableStateFlow(listOf(ChartMarker("1", 100))))
        val b = FakeOverlay("b", MutableStateFlow(listOf(ChartMarker("1", 100))))
        mergeMarkers(listOf(a, b), btc, Timeframe.H1).test {
            assertEquals(setOf("a:1", "b:1"), awaitNonEmpty().map { it.id }.toSet())
        }
    }

    @Test
    fun `a failing overlay does not blank the others`() = runTest {
        val failing = object : ChartOverlay {
            override val id = "bad"
            override fun markers(symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>> = flow { throw IOException("down") }
        }
        val good = FakeOverlay("good", MutableStateFlow(listOf(ChartMarker("g", 1))))
        mergeMarkers(listOf(failing, good), btc, Timeframe.H1).test {
            assertEquals(listOf("good:g"), awaitNonEmpty().map { it.id })
        }
    }

    @Test
    fun `an overlay that has not emitted yet does not hold back the others`() = runTest {
        val silent = object : ChartOverlay {
            override val id = "slow"
            override fun markers(symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>> = flow { awaitCancellation() }
        }
        val good = FakeOverlay("good", MutableStateFlow(listOf(ChartMarker("g", 1))))
        mergeMarkers(listOf(silent, good), btc, Timeframe.H1).test {
            assertEquals(listOf("good:g"), awaitNonEmpty().map { it.id })
        }
    }
}
