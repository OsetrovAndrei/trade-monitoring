package app.trademonitoring.feature.search

import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.SearchKey
import app.trademonitoring.core.ui.InstrumentPicker
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** Everything `feature:search` contributes to the app: the screen, the picker and a demo, all through Hilt. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {
    @Binds
    abstract fun instrumentPicker(impl: SearchInstrumentPicker): InstrumentPicker

    companion object {
        @Provides
        @IntoSet
        fun navEntries(): NavEntryContribution = NavEntryContribution { scope ->
            scope.entry<SearchKey> { SearchRoute() }
        }

        @Provides
        @IntoSet
        fun demo(): DebugDemo = DebugDemo(id = "search.screen", titleRes = R.string.search_demo_title) { SearchRoute() }
    }
}
