package app.trademonitoring.feature.watchlist

import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.TopLevelDestination
import app.trademonitoring.core.navigation.WatchlistKey
import androidx.compose.material3.Text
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

    /** The "Lists" tab of the bottom bar, next to the charts. */
    @Provides
    @IntoSet
    fun watchlistTab(): TopLevelDestination = TopLevelDestination(
        key = WatchlistKey,
        order = 1,
        labelRes = R.string.watchlist_tab,
        icon = { Text("★") },
    )

    @Provides
    @IntoSet
    fun demo(): DebugDemo = DebugDemo(id = "watchlist.screen", titleRes = R.string.watchlist_demo_title) { WatchlistRoute() }
}
