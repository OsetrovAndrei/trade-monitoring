package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

enum class TmButtonStyle {
    /** The one main action of a screen: accent fill. */
    Primary,

    /** A quiet action: subtle fill with a thin border. */
    Secondary,

    /** An action inside text or a toolbar: no fill. */
    Text,
}

@Composable
fun TmButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TmButtonStyle = TmButtonStyle.Primary,
    enabled: Boolean = true,
) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.control)
    val (fill, content) = when (style) {
        TmButtonStyle.Primary -> colors.accent.base to colors.text.onAccent
        TmButtonStyle.Secondary -> colors.surface.subtle to colors.text.primary
        TmButtonStyle.Text -> Color.Transparent to colors.accent.text
    }
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .defaultMinSize(minHeight = TmSize.minTouchTarget)
            .clip(shape)
            .background(fill)
            .let { if (style == TmButtonStyle.Secondary) it.border(1.dp, colors.surface.inputBorder, shape) else it }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = TmSpacing.xl, vertical = TmSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TmTheme.typography.label, color = content)
    }
}

@Preview
@Composable
private fun ButtonsPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.md), verticalAlignment = Alignment.CenterVertically) {
        TmButton("Primary", onClick = {})
        TmButton("Secondary", onClick = {}, style = TmButtonStyle.Secondary)
        TmButton("Text", onClick = {}, style = TmButtonStyle.Text)
        TmButton("Disabled", onClick = {}, enabled = false)
    }
}
