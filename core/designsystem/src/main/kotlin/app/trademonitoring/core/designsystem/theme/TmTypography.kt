package app.trademonitoring.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.trademonitoring.core.designsystem.R

/** Inter for body text; the fonts are variable files, so one resource serves every weight. */
val InterFamily: FontFamily = variableFamily(R.font.inter_variable, listOf(400, 500, 600, 700))

/** Space Grotesk for titles. It has no Cyrillic glyphs, see [needsCyrillicFallback]. */
val SpaceGroteskFamily: FontFamily = variableFamily(R.font.space_grotesk_variable, listOf(500, 600, 700))

private fun variableFamily(resId: Int, weights: List<Int>): FontFamily = FontFamily(
    weights.map { weight ->
        Font(resId, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
    },
)

/**
 * Space Grotesk draws no Cyrillic, and the UI is Russian by default, so titles in these languages use Inter
 * (the token file calls it `displayFallbackForCyrillic`). [languageTag] is the UI language, not the content language.
 */
fun needsCyrillicFallback(languageTag: String): Boolean {
    val language = languageTag.substringBefore('-').substringBefore('_').lowercase()
    return language in CYRILLIC_LANGUAGES
}

private val CYRILLIC_LANGUAGES = setOf("ru", "uk", "be", "bg", "sr", "mk")

/** The scale from `typography.scale`. Prices and symbols use tabular figures, so digits do not jump. */
@Immutable
data class TmTypography(
    val screenTitle: TextStyle,
    val dialogTitle: TextStyle,
    val panelTitle: TextStyle,
    val sheetTitle: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val newsTitle: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val captionStrong: TextStyle,
    val micro: TextStyle,
    val symbol: TextStyle,
    val price: TextStyle,
)

private const val TABULAR = "tnum"

/** Builds the scale. With [cyrillicFallback] the display family is replaced by Inter SemiBold. */
fun tmTypography(cyrillicFallback: Boolean): TmTypography {
    val display = if (cyrillicFallback) InterFamily else SpaceGroteskFamily
    fun display(size: Float, weight: Int, tracking: Float = 0f) = TextStyle(
        fontFamily = display,
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        letterSpacing = tracking.em,
    )
    fun body(size: Float, weight: Int, lineHeight: Float? = null, tabular: Boolean = false) = TextStyle(
        fontFamily = InterFamily,
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        lineHeight = lineHeight?.let { (size * it).sp } ?: TextUnit.Unspecified,
        fontFeatureSettings = if (tabular) TABULAR else null,
    )
    return TmTypography(
        screenTitle = display(19f, 600, tracking = -0.01f),
        dialogTitle = display(17f, 600),
        panelTitle = display(15f, 600),
        sheetTitle = display(18f, 600),
        body = body(14f, 400, lineHeight = 1.4f),
        bodyStrong = body(14f, 600),
        newsTitle = body(14.5f, 400, lineHeight = 1.4f),
        label = body(13f, 600),
        caption = body(12f, 400),
        captionStrong = body(12f, 600),
        micro = body(11f, 600),
        symbol = body(13.5f, 700, tabular = true),
        price = body(13f, 600, tabular = true),
    )
}
