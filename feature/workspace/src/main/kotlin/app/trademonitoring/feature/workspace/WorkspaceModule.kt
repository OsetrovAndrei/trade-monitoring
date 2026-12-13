package app.trademonitoring.feature.workspace

import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.StartDestination
import app.trademonitoring.core.navigation.TopLevelDestination
import app.trademonitoring.core.navigation.WorkspaceKey
import app.trademonitoring.core.ui.InstrumentPicker
import app.trademonitoring.core.ui.SlotContent
import androidx.compose.material3.Text
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.Optional

/** Contributes the grid entry and binds the grid as the first screen of the app. `app` is not edited. */
@Module
@InstallIn(SingletonComponent::class)
object WorkspaceModule {
    @Provides
    @IntoSet
    fun workspaceEntry(slotContent: Optional<SlotContent>, picker: Optional<InstrumentPicker>): NavEntryContribution =
        NavEntryContribution { scope ->
            scope.entry<WorkspaceKey> {
                WorkspaceRoute(slotContent = slotContent.orElse(null), picker = picker.orElse(null))
            }
        }

    @Provides
    fun startDestination(): StartDestination = StartDestination(WorkspaceKey)

    /** The "Charts" tab of the bottom bar, first from the left. */
    @Provides
    @IntoSet
    fun workspaceTab(): TopLevelDestination = TopLevelDestination(
        key = WorkspaceKey,
        order = 0,
        labelRes = R.string.workspace_tab,
        icon = { Text("▦") },
    )
}
