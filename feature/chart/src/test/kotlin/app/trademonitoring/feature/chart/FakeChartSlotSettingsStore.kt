package app.trademonitoring.feature.chart

import app.trademonitoring.core.charts.scale.ChartType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [ChartSlotSettingsStore] in memory, for ViewModel tests. */
class FakeChartSlotSettingsStore : ChartSlotSettingsStore {
    private val all = MutableStateFlow<Map<String, ChartSlotSettings>>(emptyMap())

    override fun settings(slotId: String): Flow<ChartSlotSettings> =
        all.map { it[slotId] ?: ChartSlotSettings() }.distinctUntilChanged()

    override suspend fun setChartType(slotId: String, type: ChartType) = change(slotId) { it.copy(chartType = type) }

    override suspend fun toggleIndicator(slotId: String, indicator: ChartIndicator) = change(slotId) {
        it.copy(indicators = if (indicator in it.indicators) it.indicators - indicator else it.indicators + indicator)
    }

    private fun change(slotId: String, block: (ChartSlotSettings) -> ChartSlotSettings) =
        all.update { it + (slotId to block(it[slotId] ?: ChartSlotSettings())) }
}
