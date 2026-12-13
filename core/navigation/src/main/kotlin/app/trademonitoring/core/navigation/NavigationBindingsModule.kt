package app.trademonitoring.core.navigation

import dagger.Module
import dagger.BindsOptionalOf
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Declares every binding point of the app shell, so the graph compiles with nothing bound. */
@Module
@InstallIn(SingletonComponent::class)
abstract class NavigationBindingsModule {
    @Multibinds
    abstract fun navEntryContributions(): Set<@JvmSuppressWildcards NavEntryContribution>

    @Multibinds
    abstract fun debugDemos(): Set<DebugDemo>

    @Multibinds
    abstract fun topLevelDestinations(): Set<TopLevelDestination>

    @BindsOptionalOf
    abstract fun startDestination(): StartDestination

    @BindsOptionalOf
    abstract fun themeWrapper(): ThemeWrapper

    @BindsOptionalOf
    abstract fun selectedTheme(): SelectedTheme
}
