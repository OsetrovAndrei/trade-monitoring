package app.trademonitoring.feature.chart

import androidx.lifecycle.SavedStateHandle
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ChartSlotViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakeCandleRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        ChartSlotViewModel(repo, emptySet(), SingleAppDispatchers(StandardTestDispatcher(testScheduler)), saved)

    @Test
    fun `chart type and indicators are kept in the saved state`() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val vm = viewModel(saved)
        vm.onEvent(ChartSlotEvent.SetChartType(ChartType.Area))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.RSI))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.EMA))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.RSI))

        // A new ViewModel over the same saved state (process death) starts with them.
        val restored = viewModel(saved)
        val job = launch { restored.state.collect {} }
        advanceUntilIdle()
        assertEquals(ChartType.Area, restored.state.value.chartType)
        assertEquals(setOf(ChartIndicator.EMA), restored.state.value.indicators)
        job.cancel()
    }

    @Test
    fun `the series flows only while the UI collects`() = runTest(dispatcher) {
        repo.cache.value = candles(1L..3L)
        val vm = viewModel()
        vm.show(BTC, Timeframe.M1)
        val job = launch { vm.state.collect {} }
        advanceUntilIdle()
        assertEquals(3, vm.state.value.candles.size)
        assertEquals(1, repo.liveCollectors)

        job.cancel()
        advanceTimeBy(6_000) // past the 5 s grace for configuration changes
        advanceUntilIdle()
        assertEquals(0, repo.liveCollectors)
    }

    @Test
    fun `showing nothing empties the slot`() = runTest(dispatcher) {
        repo.cache.value = candles(1L..3L)
        val vm = viewModel()
        val job = launch { vm.state.collect {} }
        vm.show(BTC, Timeframe.M1)
        advanceUntilIdle()
        vm.show(null, Timeframe.M1)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.symbol)
        assertEquals(0, vm.state.value.candles.size)
        job.cancel()
    }
}
