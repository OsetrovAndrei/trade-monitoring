package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import app.trademonitoring.core.designsystem.theme.TmTheme
import java.util.Locale
import kotlin.math.abs

private const val MINUS = '−'

/**
 * `+1,23%` or `−1,23%` in [locale]'s decimal style, with a real minus sign. A change that rounds to zero has no sign.
 * The sign is part of the text because the color alone must never carry up or down.
 */
fun formatChangePercent(percent: Double, locale: Locale): String {
    val rounded = String.format(locale, "%.2f", abs(percent))
    val isZero = rounded.all { !it.isDigit() || it == '0' }
    return when {
        isZero -> "$rounded%"
        percent > 0 -> "+$rounded%"
        else -> "$MINUS$rounded%"
    }
}

/** A price change in the market colors (up, down, neutral for zero), with the sign in the text. */
@Composable
fun PriceChange(percent: Double, modifier: Modifier = Modifier) {
    val market = TmTheme.colors.market
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val text = formatChangePercent(percent, locale)
    val color = when {
        text.startsWith("+") -> market.up
        text.startsWith(MINUS) -> market.down
        else -> market.neutral
    }
    Text(text, modifier, style = TmTheme.typography.price, color = color)
}

@Preview
@Composable
private fun PriceChangePreview() = PreviewSurface {
    Column {
        PriceChange(1.234)
        PriceChange(-0.5)
        PriceChange(0.0)
    }
}
