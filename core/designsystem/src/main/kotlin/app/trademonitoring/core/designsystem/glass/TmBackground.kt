package app.trademonitoring.core.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import app.trademonitoring.core.designsystem.theme.GlowSpot
import app.trademonitoring.core.designsystem.theme.TmColors
import app.trademonitoring.core.designsystem.theme.TmTheme
import kotlin.math.roundToInt

/**
 * The background layer as the glass surfaces above it show it ([TmBackground] provides it): a small picture of the
 * glows with the glass saturation. One picture serves every surface and is painted once per size and theme, so a surface
 * costs one textured rect per frame, whatever its content draws.
 */
internal class Backdrop {
    /** In window coordinates; empty until the background is placed. */
    var bounds: Rect by mutableStateOf(Rect.Zero)

    private var key: Any? = null
    private var painted: ImageBitmap? = null

    /** The picture to stretch over [bounds], which must not be empty. */
    fun image(colors: TmColors, saturation: Float): ImageBitmap {
        val wanted = Triple(bounds.size, colors, saturation)
        painted?.let { if (key == wanted) return it }
        val image = ImageBitmap(
            width = (bounds.width / BACKDROP_SCALE).roundToInt().coerceAtLeast(1),
            height = (bounds.height / BACKDROP_SCALE).roundToInt().coerceAtLeast(1),
        )
        val area = Rect(0f, 0f, image.width.toFloat(), image.height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), area.size) {
            // The filter goes over the whole blend: the glows alone would lose what saturates past the color range.
            val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) }) }
            drawContext.canvas.withSaveLayer(area, paint) {
                drawRect(colors.background)
                drawGlows(colors.glows, area)
            }
        }
        key = wanted
        painted = image
        return image
    }
}

/** The glows are so smooth that a picture this many times smaller than the screen looks the same stretched. */
private const val BACKDROP_SCALE = 8

/** Null outside [TmBackground]. */
internal val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * The screen base: the theme background with its radial glows. Every glass surface above it shows it through.
 * [content] is drawn on top and must not paint its own opaque background.
 */
@Composable
fun TmBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = TmTheme.colors
    val backdrop = remember { Backdrop() }
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Box(modifier) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { backdrop.bounds = Rect(it.positionInWindow(), it.size.toSize()) }
                    .background(colors.background)
                    .drawBehind { drawGlows(colors.glows, Rect(Offset.Zero, size)) },
            )
            content()
        }
    }
}

/** Draws [glows] of a background that takes [area], over the whole of this scope. */
internal fun DrawScope.drawGlows(glows: List<GlowSpot>, area: Rect) {
    val longSide = maxOf(area.width, area.height)
    for (glow in glows) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(glow.color.copy(alpha = glow.alpha), Color.Transparent),
                center = Offset(area.left + area.width * glow.centerX, area.top + area.height * glow.centerY),
                radius = longSide * glow.radius,
            ),
        )
    }
}
