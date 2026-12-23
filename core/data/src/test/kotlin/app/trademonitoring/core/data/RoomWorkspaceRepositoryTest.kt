package app.trademonitoring.core.data

import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class RoomWorkspaceRepositoryTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private val eth = Symbol("BINANCE:ETHUSDT")

    private fun TestScope.repo() =
        RoomWorkspaceRepository(InMemoryWorkspaceDao(), SingleAppDispatchers(StandardTestDispatcher(testScheduler)))

    @Test
    fun `a slot hidden by a smaller layout comes back when the layout grows`() = runTest {
        val repo = repo()
        val id = repo.createWorkspace("Main", Layout.SIX)
        repo.setSlotSymbol(id, 0, btc)
        repo.setSlotSymbol(id, 5, eth)
        repo.setSlotTimeframe(id, 5, Timeframe.M5)

        repo.setLayout(id, Layout.ONE)
        assertEquals(listOf<Symbol?>(btc), repo.workspaces.first().single().slots.map { it.symbol })
        repo.setLayout(id, Layout.TWO)
        repo.setLayout(id, Layout.NINE)

        val slots = repo.workspaces.first().single().slots
        assertEquals(9, slots.size)
        assertEquals(btc, slots[0].symbol)
        assertEquals(eth, slots[5].symbol)
        assertEquals(Timeframe.M5, slots[5].timeframe)
        assertEquals(null, slots[8].symbol)
    }
}
