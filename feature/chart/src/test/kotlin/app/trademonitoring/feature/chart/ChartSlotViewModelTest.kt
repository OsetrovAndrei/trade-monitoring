package app.trademonitoring.feature.chart

import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeSettingsRepository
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

    private val settings = FakeChartSlotSettingsStore()
    private val appSettings = FakeSettingsRepository()

    private fun TestScope.viewModel() =
        ChartSlotViewModel(repo, emptySet(), SingleAppDispatchers(StandardTestDispatcher(testScheduler)), settings, appSettings)

    @Test
    fun `chart type and indicators outlive the ViewModel, per slot`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.show(BTC, Timeframe.M1, SLOT)
        vm.onEvent(ChartSlotEvent.SetChartType(ChartType.Area))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.RSI))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.EMA))
        vm.onEvent(ChartSlotEvent.ToggleIndicator(ChartIndicator.RSI))
        advanceUntilIdle()

        // Another tab clears the workspace's ViewModels; the slot's new one starts with its settings.
        val restored = viewModel()
        restored.show(BTC, Timeframe.M1, SLOT)
        val job = launch { restored.state.collect {} }
        advanceUntilIdle()
        assertEquals(ChartType.Area, restored.state.value.chartType)
        assertEquals(setOf(ChartIndicator.EMA), restored.state.value.indicators)

        // Another slot keeps its own.
        val other = viewModel()
        other.show(BTC, Timeframe.M1, "1:1")
        val otherJob = launch { other.state.collect {} }
        advanceUntilIdle()
        assertEquals(ChartType.Candles, other.state.value.chartType)
        assertEquals(emptySet(), other.state.value.indicators)
        job.cancel()
        otherJob.cancel()
    }

    @Test
    fun `the slot follows the setting that hides panes in low slots`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.show(BTC, Timeframe.M1, SLOT)
        val job = launch { vm.state.collect {} }
        advanceUntilIdle()
        assertEquals(true, vm.state.value.hidePanesInLowSlots)

        appSettings.setHidePanesInLowSlots(false)
        advanceUntilIdle()
        assertEquals(false, vm.state.value.hidePanesInLowSlots)
        job.cancel()
    }

    @Test
    fun `the series flows only while the UI collects`() = runTest(dispatcher) {
        repo.cache.value = candles(1L..3L)
        val vm = viewModel()
        vm.show(BTC, Timeframe.M1, SLOT)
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
        vm.show(BTC, Timeframe.M1, SLOT)
        advanceUntilIdle()
        vm.show(null, Timeframe.M1, SLOT)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.symbol)
        assertEquals(0, vm.state.value.candles.size)
        job.cancel()
    }

    private companion object {
        const val SLOT = "1:0"
    }
}
