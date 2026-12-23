package app.trademonitoring.feature.chart

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.trademonitoring.core.charts.scale.ChartType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What a slot shows on top of its series: its own choice, kept per slot id. */
data class ChartSlotSettings(
    val chartType: ChartType = ChartType.Candles,
    val indicators: Set<ChartIndicator> = emptySet(),
)

/**
 * Keeps each slot's [ChartSlotSettings] across navigation, configuration changes and app restarts. A ViewModel cannot:
 * opening another tab replaces the back stack, which clears the workspace entry's ViewModels and their saved state.
 */
interface ChartSlotSettingsStore {
    fun settings(slotId: String): Flow<ChartSlotSettings>

    suspend fun setChartType(slotId: String, type: ChartType)

    /** Turns [indicator] on when it is off and off when it is on. */
    suspend fun toggleIndicator(slotId: String, indicator: ChartIndicator)
}

/** [ChartSlotSettingsStore] in Preferences DataStore. Unknown names (from a later version) read as absent. */
class DataStoreChartSlotSettingsStore(private val store: DataStore<Preferences>) : ChartSlotSettingsStore {
    override fun settings(slotId: String): Flow<ChartSlotSettings> = store.data
        .map { prefs ->
            ChartSlotSettings(
                chartType = prefs[typeKey(slotId)]?.let { name -> ChartType.entries.firstOrNull { it.name == name } }
                    ?: ChartType.Candles,
                indicators = prefs[indicatorsKey(slotId)].orEmpty()
                    .let { names -> ChartIndicator.entries.filterTo(LinkedHashSet()) { it.name in names } },
            )
        }
        .distinctUntilChanged()

    override suspend fun setChartType(slotId: String, type: ChartType) {
        store.edit { it[typeKey(slotId)] = type.name }
    }

    override suspend fun toggleIndicator(slotId: String, indicator: ChartIndicator) {
        store.edit { prefs ->
            val current = prefs[indicatorsKey(slotId)].orEmpty()
            prefs[indicatorsKey(slotId)] = if (indicator.name in current) current - indicator.name else current + indicator.name
        }
    }

    private fun typeKey(slotId: String) = stringPreferencesKey("slot.$slotId.type")

    private fun indicatorsKey(slotId: String) = stringSetPreferencesKey("slot.$slotId.indicators")
}
