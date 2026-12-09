package app.trademonitoring.core.testing

import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.domain.workspace.LinkGroup
import app.trademonitoring.core.model.Symbol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeRepositoriesTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private val eth = Symbol("BYBIT:ETHUSDT")

    @Test
    fun `ensureWorkspace creates one Main workspace once`() = runTest {
        val repo = FakeWorkspaceRepository()
        val id = repo.ensureWorkspace()
        assertEquals(id, repo.ensureWorkspace())
        val workspace = repo.activeWorkspace.first()
        assertEquals("Main", workspace?.name)
        assertEquals(1, workspace?.slots?.size)
    }

    @Test
    fun `Add to slot writes the active slot only`() = runTest {
        val repo = FakeWorkspaceRepository()
        val id = repo.createWorkspace("Grid", Layout.FOUR)
        repo.setActiveWorkspace(id)
        assertFalse(repo.setActiveSlotSymbol(btc)) // no active slot yet

        repo.setActiveSlot(2)
        assertTrue(repo.setActiveSlotSymbol(btc))
        val slots = repo.activeWorkspace.first()!!.slots
        assertEquals(btc, slots[2].symbol)
        assertNull(slots[0].symbol)
    }

    @Test
    fun `shrinking the layout clamps the active slot and keeps link groups`() = runTest {
        val repo = FakeWorkspaceRepository()
        val id = repo.createWorkspace("Grid", Layout.NINE)
        repo.setActiveWorkspace(id)
        repo.setSlotLinkGroup(id, 1, LinkGroup.A)
        repo.setActiveSlot(8)
        repo.setLayout(id, Layout.TWO)
        assertEquals(1, repo.activeSlotIndex.first())
        assertEquals(LinkGroup.A, repo.activeWorkspace.first()!!.slots[1].linkGroup)
    }

    @Test
    fun `deleting the active workspace activates the next one`() = runTest {
        val repo = FakeWorkspaceRepository()
        val first = repo.createWorkspace("One", Layout.ONE)
        val second = repo.createWorkspace("Two", Layout.TWO)
        repo.setActiveWorkspace(second)
        repo.deleteWorkspace(second)
        assertEquals(first, repo.activeWorkspace.first()?.id)
    }

    @Test
    fun `watchlist keeps order and ignores duplicates`() = runTest {
        val repo = FakeWatchlistRepository()
        val id = repo.createWatchlist("Crypto")
        repo.addSymbol(id, btc)
        repo.addSymbol(id, eth)
        repo.addSymbol(id, btc)
        repo.moveSymbol(id, eth, 0)
        assertEquals(listOf(eth, btc), repo.watchlists.first().single().symbols)
        repo.removeSymbol(id, eth)
        assertEquals(listOf(btc), repo.watchlists.first().single().symbols)
    }

    @Test
    fun `fake settings refuse an invalid address`() = runTest {
        val repo = FakeSettingsRepository()
        assertFalse(repo.setServerUrl("ftp://x"))
        assertTrue(repo.setServerUrl("host:9000"))
        assertEquals("http://host:9000", repo.settings.first().serverUrl)
    }
}
