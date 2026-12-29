package app.trademonitoring.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import app.trademonitoring.core.designsystem.glass.GlassMode
import app.trademonitoring.core.designsystem.glass.LocalGlassMode
import app.trademonitoring.core.designsystem.glass.glassModeFor

internal val LocalTmTokens = staticCompositionLocalOf<ThemeTokens> { error("Wrap the UI in TmTheme") }
internal val LocalTmTypography = staticCompositionLocalOf<TmTypography> { error("Wrap the UI in TmTheme") }

/**
 * The theme. Screens read it as `TmTheme.colors`, `TmTheme.typography` and `TmTheme.glass`, never literals.
 * It also configures Material 3, so stock components pick up the same colors and fonts.
 *
 * @param themeId one of [TmThemes]; an unknown id gives Aurora.
 * @param lessEffects forces the translucent-fill glass instead of the see-through one (the "Less effects" setting).
 */
@Composable
fun TmTheme(
    themeId: String = TmThemes.AURORA,
    lessEffects: Boolean = false,
    content: @Composable () -> Unit,
) {
    val tokens = remember(themeId) { TmThemes.tokens(themeId) }
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val typography = remember(language) { tmTypography(cyrillicFallback = needsCyrillicFallback(language)) }
    val glassMode = remember(lessEffects) { glassModeFor(android.os.Build.VERSION.SDK_INT, lessEffects) }
    CompositionLocalProvider(
        LocalTmTokens provides tokens,
        LocalTmTypography provides typography,
        LocalGlassMode provides glassMode,
    ) {
        MaterialTheme(
            colorScheme = remember(tokens) { materialColors(tokens) },
            typography = remember(typography) { materialTypography(typography) },
            content = content,
        )
    }
}

/** Access to the current theme. */
object TmTheme {
    val colors: TmColors
        @Composable @ReadOnlyComposable get() = LocalTmTokens.current.colors

    val glass: GlassTokens
        @Composable @ReadOnlyComposable get() = LocalTmTokens.current.glass

    val typography: TmTypography
        @Composable @ReadOnlyComposable get() = LocalTmTypography.current

    /** How glass surfaces are drawn now: see-through or the translucent fill. */
    val glassMode: GlassMode
        @Composable @ReadOnlyComposable get() = LocalGlassMode.current
}

private fun materialColors(t: ThemeTokens) = darkColorScheme(
    primary = t.colors.accent.base,
    onPrimary = t.colors.text.onAccent,
    primaryContainer = t.colors.accent.container,
    onPrimaryContainer = t.colors.accent.text,
    secondary = t.colors.accent.base,
    onSecondary = t.colors.text.onAccent,
    background = t.colors.background,
    onBackground = t.colors.text.primary,
    surface = t.colors.background,
    onSurface = t.colors.text.primary,
    onSurfaceVariant = t.colors.text.secondary,
    outline = t.colors.surface.inputBorder,
    outlineVariant = t.colors.surface.divider,
    error = t.colors.market.down,
    scrim = t.colors.surface.scrim,
)

private fun materialTypography(t: TmTypography) = Typography(
    headlineSmall = t.screenTitle,
    titleLarge = t.sheetTitle,
    titleMedium = t.panelTitle,
    titleSmall = t.label,
    bodyLarge = t.newsTitle,
    bodyMedium = t.body,
    bodySmall = t.caption,
    labelLarge = t.label,
    labelMedium = t.captionStrong,
    labelSmall = t.micro,
)
