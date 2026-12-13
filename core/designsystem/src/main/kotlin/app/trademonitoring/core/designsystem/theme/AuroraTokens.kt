package app.trademonitoring.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** `rgba(r, g, b, a)` from the token file. */
private fun rgba(r: Int, g: Int, b: Int, a: Float): Color = Color(r, g, b, (a * 255).roundToInt())

private val White = Color(0xFFFFFFFF)
private fun white(alpha: Float): Color = White.copy(alpha = alpha)
private fun black(alpha: Float): Color = Color(0xFF000000).copy(alpha = alpha)

/**
 * Aurora, variant A: liquid glass, dark. The values are `themes.aurora` of `docs/design/aurora-tokens.json`;
 * a unit test compares them with that file. This and the other theme files are the only place with color literals.
 */
val AuroraTokens: ThemeTokens = ThemeTokens(
    id = TmThemes.AURORA,
    colors = TmColors(
        background = Color(0xFF04060B),
        glows = listOf(
            GlowSpot(Color(0xFF2EE2C4), alpha = 0.26f, centerX = 0.0f, centerY = 0.0f, radius = 0.9f),
            GlowSpot(Color(0xFF3D7BFF), alpha = 0.28f, centerX = 1.0f, centerY = 0.4f, radius = 0.9f),
            GlowSpot(Color(0xFFFF785A), alpha = 0.18f, centerX = 0.5f, centerY = 1.0f, radius = 0.8f),
        ),
        text = TextColors(
            primary = Color(0xFFE8EEF7),
            secondary = rgba(232, 238, 247, 0.62f),
            tertiary = rgba(232, 238, 247, 0.50f),
            onAccent = Color(0xFF04060B),
        ),
        accent = AccentColors(
            base = Color(0xFF5EE6C8),
            text = Color(0xFF8FF0D9),
            container = rgba(94, 230, 200, 0.12f),
            containerStrong = rgba(94, 230, 200, 0.14f),
            switchOn = Color(0xFF2FBF9F),
            focusRing = Color(0xFF5EE6C8),
        ),
        market = MarketColors(
            up = Color(0xFF3DDC97),
            down = Color(0xFFFF5D73),
            neutral = Color(0xFF8B97A8),
            upFill = rgba(61, 220, 151, 0.22f),
            downFill = rgba(255, 93, 115, 0.22f),
        ),
        chart = ChartColors(
            line = Color(0xFF5EE6C8),
            areaTop = rgba(94, 230, 200, 0.35f),
            areaBottom = rgba(94, 230, 200, 0f),
            grid = white(0.06f),
            ma = Color(0xFFFFB547),
            ema = Color(0xFF6AA8FF),
            rsi = Color(0xFFC9A7FF),
            rsiBand = rgba(201, 167, 255, 0.06f),
            macd = Color(0xFF6AA8FF),
            macdSignal = Color(0xFFFFB547),
            level = white(0.16f),
        ),
        surface = SurfaceColors(
            hover = white(0.08f),
            selected = white(0.14f),
            selectedRow = white(0.09f),
            subtle = white(0.06f),
            card = white(0.045f),
            cardBorder = white(0.06f),
            inset = black(0.28f),
            input = black(0.30f),
            inputBorder = white(0.10f),
            divider = white(0.08f),
            switchOff = white(0.18f),
            switchKnob = Color(0xFFFFFFFF),
            scrim = rgba(2, 4, 8, 0.50f),
            sheet = rgba(16, 20, 30, 0.78f),
            dialog = rgba(16, 20, 30, 0.72f),
            grabber = white(0.30f),
        ),
    ),
    glass = GlassTokens(
        fill = GradientSpec(
            angleDeg = 160f,
            stops = listOf(
                GradientStop(0.0f, white(0.10f)),
                GradientStop(0.45f, white(0.025f)),
                GradientStop(1.0f, white(0.05f)),
            ),
        ),
        fallbackFill = GradientSpec(
            angleDeg = 160f,
            stops = listOf(
                GradientStop(0.0f, rgba(40, 48, 64, 0.92f)),
                GradientStop(1.0f, rgba(18, 22, 32, 0.94f)),
            ),
        ),
        border = white(0.13f),
        borderWidth = 1.dp,
        highlightTop = white(0.22f),
        highlightBottom = white(0.05f),
        shadowColor = black(0.45f),
        shadowElevation = 16.dp,
        blurRadius = 24.dp,
        saturation = 1.7f,
    ),
)
