package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.trademonitoring.core.designsystem.glass.TmBackground
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/** The frame every component preview sits in: the Aurora theme over its background. */
@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) {
    TmTheme {
        TmBackground {
            Box(Modifier.padding(TmSpacing.xl)) { content() }
        }
    }
}
