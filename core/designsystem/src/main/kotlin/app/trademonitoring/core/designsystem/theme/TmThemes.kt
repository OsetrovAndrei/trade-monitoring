package app.trademonitoring.core.designsystem.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import app.trademonitoring.core.designsystem.R

/**
 * The themes the app knows. [AuroraTokens] is the only complete one; `dock` and `focus` have just an accent swatch on
 * the canvas, so they are listed as "soon" and resolve to Aurora until they are designed.
 */
object TmThemes {
    const val AURORA = "aurora"
    const val DOCK = "dock"
    const val FOCUS = "focus"

    /** For the theme setting: every theme with its state. */
    val all: List<ThemeInfo> = listOf(
        ThemeInfo(AURORA, R.string.ds_theme_aurora, AuroraTokens.colors.accent.base, available = true),
        ThemeInfo(DOCK, R.string.ds_theme_dock, Color(0xFFFFB547), available = false),
        ThemeInfo(FOCUS, R.string.ds_theme_focus, Color(0xFFC6F36B), available = false),
    )

    /** Accent colors the user may pick later (a future setting). */
    val accentOptions: List<Color> = listOf(Color(0xFF5EE6C8), Color(0xFF6AA8FF), Color(0xFFFFB547), Color(0xFFFF7A8A))

    /** The tokens of theme [id]; an unknown or not yet designed theme gives Aurora. */
    fun tokens(id: String): ThemeTokens = when (id) {
        AURORA -> AuroraTokens
        else -> AuroraTokens
    }
}

@Immutable
data class ThemeInfo(
    val id: String,
    @StringRes val titleRes: Int,
    val accent: Color,
    val available: Boolean,
)
