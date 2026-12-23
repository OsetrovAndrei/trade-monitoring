package app.trademonitoring.feature.chart

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.FullscreenChartKey
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.ui.SlotContent
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

private val Context.chartSlotsDataStore: DataStore<Preferences> by preferencesDataStore(name = "chart_slots")

/** Binds the chart slot for the grid, the full-screen chart entry and the slot demo of the debug menu; `app` is not edited. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ChartModule {
    @Binds
    abstract fun slotContent(impl: ChartSlotContent): SlotContent

    companion object {
        @Provides
        @Singleton
        fun settingsStore(@ApplicationContext context: Context): ChartSlotSettingsStore =
            DataStoreChartSlotSettingsStore(context.chartSlotsDataStore)

        @Provides
        @IntoSet
        fun fullscreenEntry(): NavEntryContribution = NavEntryContribution { scope ->
            scope.entry<FullscreenChartKey> { key -> FullscreenChartRoute(key) }
        }

        @Provides
        @IntoSet
        fun slotDemo(): DebugDemo = DebugDemo(
            id = "chart.slot",
            titleRes = R.string.chart_demo_title,
            content = { ChartSlotDemo(Modifier.fillMaxSize().padding(TmSpacing.md)) },
        )
    }
}
