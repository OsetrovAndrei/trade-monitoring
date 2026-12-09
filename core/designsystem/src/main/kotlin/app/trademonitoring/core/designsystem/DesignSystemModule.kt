package app.trademonitoring.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import app.trademonitoring.core.designsystem.glass.TmBackground
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.navigation.ThemeWrapper
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import app.trademonitoring.core.designsystem.demo.ComponentGallery
import app.trademonitoring.core.navigation.DebugDemo
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Optional
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The "Less effects" setting. The settings store (1.3/2.4) binds it; until then glass follows the API level. */
fun interface LessEffectsSetting {
    fun enabled(): Flow<Boolean>
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DesignSystemBindingsModule {
    @BindsOptionalOf
    abstract fun lessEffects(): LessEffectsSetting

    companion object {
        /** The component gallery in the debug menu. */
        @Provides
        @IntoSet
        fun componentGalleryDemo(): DebugDemo =
            DebugDemo(id = "designsystem.gallery", titleRes = R.string.ds_demo_title) { ComponentGallery() }

        /** Aurora (the selected theme and the background) as the shell's theme wrapper. */
        @Provides
        fun themeWrapper(lessEffects: Optional<LessEffectsSetting>): ThemeWrapper {
            val setting = lessEffects.map { it.enabled() }.orElse(flowOf(false))
            return object : ThemeWrapper {
                @Composable
                override fun Wrap(themeId: String, content: @Composable () -> Unit) {
                    AuroraWrapper(themeId, setting, content)
                }
            }
        }
    }
}

@Composable
private fun AuroraWrapper(themeId: String, lessEffects: Flow<Boolean>, content: @Composable () -> Unit) {
    val less = lessEffects.collectAsState(initial = false).value
    TmTheme(themeId = themeId, lessEffects = less) {
        TmBackground { content() }
    }
}
