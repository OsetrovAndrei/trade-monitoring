package app.trademonitoring.feature.chart

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.trademonitoring.core.charts.scale.ChartType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals

class DataStoreChartSlotSettingsStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() = scopes.forEach { it.cancel() }

    /** A store over [file]; a second one over the same file stands for the app after a restart. */
    private fun store(file: File = File(tmp.root, "chart_slots.preferences_pb")): ChartSlotSettingsStore {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
        return DataStoreChartSlotSettingsStore(PreferenceDataStoreFactory.create(scope = scope) { file })
    }

    @Test
    fun `a slot without settings shows candles and no indicators`() = runBlocking<Unit> {
        assertEquals(ChartSlotSettings(), store().settings("1:0").first())
    }

    @Test
    fun `settings are kept per slot and read back after a restart`() = runBlocking<Unit> {
        val file = File(tmp.root, "restart.preferences_pb")
        val first = store(file)
        first.setChartType("1:0", ChartType.Line)
        first.toggleIndicator("1:0", ChartIndicator.RSI)
        first.toggleIndicator("1:0", ChartIndicator.EMA)
        first.toggleIndicator("1:0", ChartIndicator.RSI) // off again
        first.toggleIndicator("1:1", ChartIndicator.MACD)
        // One DataStore per file at a time: the first must be gone (its scope completed) before the second opens.
        scopes.forEach { it.coroutineContext.job.cancelAndJoin() }

        val again = store(file)
        assertEquals(ChartSlotSettings(ChartType.Line, setOf(ChartIndicator.EMA)), again.settings("1:0").first())
        assertEquals(ChartSlotSettings(indicators = setOf(ChartIndicator.MACD)), again.settings("1:1").first())
    }
}
