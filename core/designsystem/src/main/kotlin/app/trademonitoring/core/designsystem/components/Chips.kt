package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/** A pill for filters, timeframes and chart types. The touch target is 48 dp even though the pill is smaller. */
@Composable
fun TmChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.round)
    val fill = if (selected) colors.accent.containerStrong else colors.surface.subtle
    val border = if (selected) colors.accent.base else colors.surface.cardBorder
    val content = if (selected) colors.accent.text else colors.text.secondary
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .clip(shape)
                .background(fill)
                .border(1.dp, border, shape)
                .semantics { this.selected = selected }
                .clickable(role = Role.Tab, onClick = onClick)
                .padding(horizontal = TmSpacing.lg, vertical = TmSpacing.sm),
        ) {
            Text(text, style = TmTheme.typography.label, color = content)
        }
    }
}

/** A small static label, such as a market or a "xStock" mark. */
@Composable
fun TmTag(text: String, modifier: Modifier = Modifier) {
    val colors = TmTheme.colors
    Box(
        modifier
            .clip(RoundedCornerShape(TmRadius.tag))
            .background(colors.accent.container)
            .padding(horizontal = TmSpacing.sm, vertical = TmSpacing.xxs),
    ) {
        Text(text, style = TmTheme.typography.micro, color = colors.accent.text)
    }
}

@Preview
@Composable
private fun ChipsPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        TmChip("1m", selected = false, onClick = {})
        TmChip("1h", selected = true, onClick = {})
        TmChip("1d", selected = false, onClick = {})
        TmTag("xStock")
    }
}
