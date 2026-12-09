package app.trademonitoring.core.designsystem.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawOutline
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.theme.GradientSpec
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** How a glass surface is drawn. */
enum class GlassMode {
    /** Backdrop blur through Haze (API 31+). */
    Blur,

    /** No blur: the opaque-ish fill of `glass.fallback` (API 28-30, or "Less effects"). */
    Fallback,
}

/** Real blur needs RenderEffect (API 31). The "Less effects" setting forces the fallback above that. */
fun glassModeFor(sdkInt: Int, lessEffects: Boolean): GlassMode =
    if (sdkInt >= 31 && !lessEffects) GlassMode.Blur else GlassMode.Fallback

internal val LocalGlassMode = compositionLocalOf { GlassMode.Fallback }

/**
 * The Haze state of the background layer ([TmBackground] provides it). Glass surfaces blur what it holds; a screen
 * can add more blur sources with `Modifier.hazeSource(LocalHazeState.current)`. Null outside [TmBackground].
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Draws this element as a glass surface of the current theme: gradient fill, border, top and bottom highlights and
 * shadow, plus the backdrop blur in [GlassMode.Blur]. Content is drawn on top and clipped to [shape].
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(TmRadius.card)): Modifier {
    val glass = TmTheme.glass
    val mode = TmTheme.glassMode
    val haze = LocalHazeState.current
    val blurStyle = remember(glass) {
        HazeBlurStyle {
            blurRadius(glass.blurRadius)
            noiseFactor(0f)
            colorEffects(
                listOf(
                    HazeColorEffect.colorFilter(ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(glass.saturation) })),
                ),
            )
        }
    }
    val fill = if (mode == GlassMode.Blur) glass.fill else glass.fallbackFill
    var result = this.shadow(glass.shadowElevation, shape, clip = false, ambientColor = glass.shadowColor, spotColor = glass.shadowColor)
        .clip(shape)
    if (mode == GlassMode.Blur && haze != null) {
        result = result.hazeBlur(input = HazeInput.Sources(haze), style = blurStyle)
    }
    return result.drawWithCache {
        val brush = linearBrush(fill, size)
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val borderPx = glass.borderWidth.toPx()
        val highlightPx = 1.dp.toPx()
        onDrawWithContent {
            drawOutline(outline, brush)
            drawContent()
            clipPath(path) {
                drawRect(glass.highlightTop, topLeft = Offset.Zero, size = Size(size.width, highlightPx))
                drawRect(glass.highlightBottom, topLeft = Offset(0f, size.height - highlightPx), size = Size(size.width, highlightPx))
            }
            drawOutline(outline, glass.border, style = Stroke(width = borderPx))
        }
    }
}

/** A CSS-style linear gradient (`angleDeg`: 0 up, 90 right, 180 down) over a box of [size]. */
internal fun linearBrush(spec: GradientSpec, size: Size): Brush {
    val radians = Math.toRadians(spec.angleDeg.toDouble())
    val dx = sin(radians).toFloat()
    val dy = -cos(radians).toFloat()
    // CSS gradient line length: the projection of the box on the gradient direction.
    val length = abs(size.width * dx) + abs(size.height * dy)
    val center = Offset(size.width / 2f, size.height / 2f)
    return Brush.linearGradient(
        colorStops = spec.stops.map { it.at to it.color }.toTypedArray(),
        start = Offset(center.x - dx * length / 2f, center.y - dy * length / 2f),
        end = Offset(center.x + dx * length / 2f, center.y + dy * length / 2f),
    )
}
