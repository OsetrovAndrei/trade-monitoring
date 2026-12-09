package app.trademonitoring.core.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.trademonitoring.core.designsystem.theme.TmTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * The screen base: the theme background with its radial glows. It is the blur source of every glass surface
 * above it, so glass shows the glows blurred. [content] is drawn on top and must not paint its own opaque background.
 */
@Composable
fun TmBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = TmTheme.colors
    val hazeState = rememberHazeState()
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier) {
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
                    .background(colors.background)
                    .drawBehind {
                        val longSide = maxOf(size.width, size.height)
                        colors.glows.forEach { glow ->
                            val center = Offset(size.width * glow.centerX, size.height * glow.centerY)
                            drawRect(
                                Brush.radialGradient(
                                    colors = listOf(glow.color.copy(alpha = glow.alpha), Color.Transparent),
                                    center = center,
                                    radius = longSide * glow.radius,
                                ),
                            )
                        }
                    },
            )
            content()
        }
    }
}
