package app.trademonitoring.feature.workspace

import app.cash.turbine.test
import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeWorkspaceRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModelTest {
    private val btc = Symbol("BINANCE:BTCUSDT")

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun freshInstallCreatesTheDefaultWorkspace() = runTest {
        val repository = FakeWorkspaceRepository()
        val viewModel = WorkspaceViewModel(repository)
        viewModel.state.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertEquals(Layout.ONE, state.layout)
            assertEquals(1, state.slots.size)
        }
    }

    @Test
    fun selectingALayoutResizesTheSlotsAndClosesTheSheet() = runTest {
        val viewModel = WorkspaceViewModel(FakeWorkspaceRepository())
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.OpenLayoutSheet)
            awaitWhere { it.layoutSheetOpen }
            viewModel.onEvent(WorkspaceEvent.SelectLayout(Layout.SIX))
            val state = awaitWhere { it.layout == Layout.SIX }
            assertEquals(6, state.slots.size)
            assertEquals(false, state.layoutSheetOpen)
        }
    }

    @Test
    fun pickingAnInstrumentWritesTheSlotThatAskedForIt() = runTest {
        val repository = FakeWorkspaceRepository()
        val viewModel = WorkspaceViewModel(repository)
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.SelectLayout(Layout.FOUR))
            awaitWhere { it.layout == Layout.FOUR }
            viewModel.onEvent(WorkspaceEvent.PickInstrument(2))
            val picking = awaitWhere { it.pickerSlot == 2 && it.activeSlot == 2 }
            assertEquals(2, picking.activeSlot)
            viewModel.onEvent(WorkspaceEvent.InstrumentPicked(btc))
            val state = awaitWhere { it.slots.getOrNull(2)?.symbol == btc }
            assertNull(state.pickerSlot)
            assertNull(state.slots[0].symbol)
        }
        assertEquals(btc, repository.activeWorkspace.first()?.slots?.get(2)?.symbol)
    }

    @Test
    fun dismissingThePickerChangesNothing() = runTest {
        val repository = FakeWorkspaceRepository()
        val viewModel = WorkspaceViewModel(repository)
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.PickInstrument(0))
            awaitWhere { it.pickerSlot == 0 }
            viewModel.onEvent(WorkspaceEvent.DismissPicker)
            val state = awaitWhere { it.pickerSlot == null }
            assertNull(state.slots[0].symbol)
        }
    }

    @Test
    fun timeframeChangeIsSavedForThatSlot() = runTest {
        val repository = FakeWorkspaceRepository()
        val viewModel = WorkspaceViewModel(repository)
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.ChangeTimeframe(0, Timeframe.D1))
            awaitWhere { it.slots.firstOrNull()?.timeframe == Timeframe.D1 }
        }
    }

    @Test
    fun fullscreenToggleAndClose() = runTest {
        val viewModel = WorkspaceViewModel(FakeWorkspaceRepository())
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.ToggleFullscreen(0))
            awaitWhere { it.fullscreenSlot == 0 }
            viewModel.onEvent(WorkspaceEvent.CloseFullscreen)
            awaitWhere { it.fullscreenSlot == null }
        }
    }

    @Test
    fun fullscreenSlotThatDisappearsWithTheLayoutReturnsToTheGrid() = runTest {
        val viewModel = WorkspaceViewModel(FakeWorkspaceRepository())
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.SelectLayout(Layout.FOUR))
            awaitWhere { it.layout == Layout.FOUR }
            viewModel.onEvent(WorkspaceEvent.ToggleFullscreen(3))
            awaitWhere { it.fullscreenSlot == 3 }
            viewModel.onEvent(WorkspaceEvent.SelectLayout(Layout.ONE))
            val state = awaitWhere { it.layout == Layout.ONE }
            assertNull(state.fullscreenSlot)
            viewModel.onEvent(WorkspaceEvent.SelectLayout(Layout.FOUR))
            // The old index must not come back with the bigger layout.
            assertNull(awaitWhere { it.layout == Layout.FOUR }.fullscreenSlot)
        }
    }

    @Test
    fun activatingASlotMakesItActive() = runTest {
        val viewModel = WorkspaceViewModel(FakeWorkspaceRepository())
        viewModel.state.test {
            awaitWhere { !it.isLoading }
            viewModel.onEvent(WorkspaceEvent.ActivateSlot(0))
            val state = awaitWhere { it.activeSlot == 0 }
            assertEquals(0, state.activeSlot)
        }
    }
}

private suspend fun <T> app.cash.turbine.ReceiveTurbine<T>.awaitWhere(predicate: (T) -> Boolean): T {
    while (true) {
        val item = awaitItem()
        if (predicate(item)) return item
    }
}
