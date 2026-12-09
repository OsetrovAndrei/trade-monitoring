package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/**
 * A list row (56 dp): optional leading and trailing content, a title and an optional second line.
 * [selected] marks the picked row; [onClick] null makes the row static.
 */
@Composable
fun TmListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.control)
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = TmSize.rowHeight)
            .clip(shape)
            .background(if (selected) colors.surface.selectedRow else Color.Transparent)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = TmSpacing.lg, vertical = TmSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TmSpacing.lg),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = TmTheme.typography.bodyStrong, color = colors.text.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = TmTheme.typography.caption, color = colors.text.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

@Preview
@Composable
private fun ListRowPreview() = PreviewSurface {
    TmCard(contentPadding = PaddingValues(TmSpacing.sm)) {
        TmListRow("BTC/USDT", subtitle = "Binance", trailing = { PriceChange(1.23) }, onClick = {})
        TmDivider()
        TmListRow("AAPLx/USDT", subtitle = "Tokenized stock", trailing = { PriceChange(-0.8) }, selected = true, onClick = {})
    }
}
