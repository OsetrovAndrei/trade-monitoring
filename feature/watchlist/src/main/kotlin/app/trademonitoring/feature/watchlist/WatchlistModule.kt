package app.trademonitoring.feature.watchlist

import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.WatchlistKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** What `feature:watchlist` contributes to the app: its screen and a demo, through Hilt. */
@Module
@InstallIn(SingletonComponent::class)
object WatchlistModule {
    @Provides
    @IntoSet
    fun navEntries(): NavEntryContribution = NavEntryContribution { scope ->
        scope.entry<WatchlistKey> { WatchlistRoute() }
    }

    @Provides
    @IntoSet
    fun demo(): DebugDemo = DebugDemo(id = "watchlist.screen", titleRes = R.string.watchlist_demo_title) { WatchlistRoute() }
}
