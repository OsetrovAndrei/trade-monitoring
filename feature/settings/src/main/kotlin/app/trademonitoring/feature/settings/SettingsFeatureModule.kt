package app.trademonitoring.feature.settings

import androidx.compose.material3.Text
import app.trademonitoring.core.designsystem.LessEffectsSetting
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.SettingsKey
import app.trademonitoring.core.navigation.TopLevelDestination
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What `feature:settings` contributes to the app: its screen, its tab, a demo and the "Less effects" setting. */
@Module
@InstallIn(SingletonComponent::class)
object SettingsFeatureModule {
    @Provides
    @IntoSet
    fun navEntries(): NavEntryContribution = NavEntryContribution { scope ->
        scope.entry<SettingsKey> { SettingsRoute() }
    }

    /** The last tab of the bottom bar; 3 is left for the news. */
    @Provides
    @IntoSet
    fun settingsTab(): TopLevelDestination = TopLevelDestination(
        key = SettingsKey,
        order = 4,
        labelRes = R.string.settings_tab,
        icon = { Text("\u2699\uFE0E") },
    )

    @Provides
    @IntoSet
    fun demo(): DebugDemo = DebugDemo(id = "settings.screen", titleRes = R.string.settings_demo_title) { SettingsRoute() }

    @Provides
    fun lessEffects(settings: SettingsRepository): LessEffectsSetting =
        LessEffectsSetting { settings.settings.map { it.lessEffects }.distinctUntilChanged() }
}
