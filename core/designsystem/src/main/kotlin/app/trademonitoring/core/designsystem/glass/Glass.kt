package app.trademonitoring.core.designsystem.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntSize
import app.trademonitoring.core.designsystem.theme.GradientSpec
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** How a glass surface is drawn. */
enum class GlassMode {
    /** The background shows through, more saturated (API 31+). */
    Backdrop,

    /** The opaque-ish fill of `glass.fallback` (API 28-30, or "Less effects"). */
    Fallback,
}

/** The see-through glass is for API 31+. The "Less effects" setting forces the fallback above that. */
fun glassModeFor(sdkInt: Int, lessEffects: Boolean): GlassMode =
    if (sdkInt >= 31 && !lessEffects) GlassMode.Backdrop else GlassMode.Fallback

internal val LocalGlassMode = compositionLocalOf { GlassMode.Fallback }

/**
 * Draws this element as a glass surface of the current theme: gradient fill, border, top and bottom highlights and
 * shadow, plus the background showing through in [GlassMode.Backdrop]. Content is drawn on top and clipped to [shape].
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(TmRadius.card)): Modifier {
    val glass = TmTheme.glass
    val fill = if (TmTheme.glassMode == GlassMode.Backdrop) glass.fill else glass.fallbackFill
    return this.shadow(glass.shadowElevation, shape, clip = false, ambientColor = glass.shadowColor, spotColor = glass.shadowColor)
        .clip(shape)
        .then(if (TmTheme.glassMode == GlassMode.Backdrop) Modifier.backdrop() else Modifier)
        .drawWithCache {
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

/**
 * Shows the part of the [TmBackground] behind this element, with the theme's glass saturation.
 *
 * The backdrop is only smooth glows, on which a blur cannot be seen, so there is no blur pass: a live one (Haze) ran
 * again for every frame the content drew and kept charts at about 37 frames a second on a Redmi 9.
 */
@Composable
private fun Modifier.backdrop(): Modifier {
    val backdrop = LocalBackdrop.current ?: return this
    val colors = TmTheme.colors
    val saturation = TmTheme.glass.saturation
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this.onGloballyPositioned { origin = it.positionInWindow() }
        .drawBehind {
            val area = backdrop.bounds.translate(-origin)
            if (area.isEmpty) return@drawBehind
            drawImage(
                image = backdrop.image(colors, saturation),
                dstOffset = area.topLeft.round(),
                dstSize = area.size.toIntSize(),
            )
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
