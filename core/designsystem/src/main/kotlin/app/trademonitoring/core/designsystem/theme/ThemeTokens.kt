package app.trademonitoring.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * Everything a theme decides. One object per theme, so a second theme replaces the whole set.
 * The roles follow `docs/design/aurora-tokens.json`; screens read them through [TmTheme] and never use a literal.
 */
@Immutable
data class ThemeTokens(
    val id: String,
    val colors: TmColors,
    val glass: GlassTokens,
)

@Immutable
data class TmColors(
    val background: Color,
    val glows: List<GlowSpot>,
    val text: TextColors,
    val accent: AccentColors,
    val market: MarketColors,
    val chart: ChartColors,
    val surface: SurfaceColors,
)

/** A radial glow over the background. The center and the radius are fractions of the screen. */
@Immutable
data class GlowSpot(
    val color: Color,
    val alpha: Float,
    val centerX: Float,
    val centerY: Float,
    /** Fraction of the longer screen side. */
    val radius: Float,
)

@Immutable
data class TextColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val onAccent: Color,
)

@Immutable
data class AccentColors(
    val base: Color,
    val text: Color,
    val container: Color,
    val containerStrong: Color,
    val switchOn: Color,
    val focusRing: Color,
)

/** Up and down are always told apart by sign too (`+1,2%` / `−1,2%`), never by color alone. */
@Immutable
data class MarketColors(
    val up: Color,
    val down: Color,
    val neutral: Color,
    val upFill: Color,
    val downFill: Color,
)

@Immutable
data class ChartColors(
    val line: Color,
    val areaTop: Color,
    val areaBottom: Color,
    val grid: Color,
    /** Indicator lines over the price: the simple and the exponential moving average. */
    val ma: Color,
    val ema: Color,
    /** The RSI line and its 30-70 band. */
    val rsi: Color,
    val rsiBand: Color,
    /** The MACD line and its signal line; the histogram uses the market fills. */
    val macd: Color,
    val macdSignal: Color,
    /** Dashed level lines in indicator panes (RSI 30 and 70, MACD 0). */
    val level: Color,
)

@Immutable
data class SurfaceColors(
    val hover: Color,
    val selected: Color,
    val selectedRow: Color,
    val subtle: Color,
    val card: Color,
    val cardBorder: Color,
    val inset: Color,
    val input: Color,
    val inputBorder: Color,
    val divider: Color,
    val switchOff: Color,
    val switchKnob: Color,
    val scrim: Color,
    val sheet: Color,
    val dialog: Color,
    val grabber: Color,
)

/** A glass surface: gradient fill, border, edge highlights, shadow and, where the platform allows, the backdrop. */
@Immutable
data class GlassTokens(
    val fill: GradientSpec,
    /** Used instead of [fill] when the background does not show through (API 28-30 or "Less effects"). */
    val fallbackFill: GradientSpec,
    val border: Color,
    val borderWidth: Dp,
    val highlightTop: Color,
    val highlightBottom: Color,
    val shadowColor: Color,
    /** Compose cannot offset or blur a shadow like CSS; this is the elevation that looks closest to blur 44, y 18. */
    val shadowElevation: Dp,
    /** The backdrop blur of the design canvas. Not drawn: it cannot be seen on the smooth glows of the background. */
    val blurRadius: Dp,
    val saturation: Float,
)

/** A linear gradient as CSS describes it: [angleDeg] 0 points up, 90 right, 180 down. */
@Immutable
data class GradientSpec(
    val angleDeg: Float,
    val stops: List<GradientStop>,
)

@Immutable
data class GradientStop(val at: Float, val color: Color)
