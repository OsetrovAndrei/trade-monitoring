package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.Text
import app.trademonitoring.core.designsystem.glass.glass
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/**
 * A glass panel: the background shows through on API 31+, the translucent fill below. Use it for the few surfaces
 * that should stand out.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(TmRadius.card),
    contentPadding: PaddingValues = PaddingValues(TmSpacing.xl),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.glass(shape).padding(contentPadding), content = content)
}

/** A flat card for lists and groups: no backdrop, so many of them stay cheap. */
@Composable
fun TmCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(TmRadius.card),
    contentPadding: PaddingValues = PaddingValues(TmSpacing.xl),
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = TmTheme.colors.surface
    Column(
        modifier.clip(shape).background(surface.card).border(1.dp, surface.cardBorder, shape).padding(contentPadding),
        content = content,
    )
}

@Preview
@Composable
private fun CardsPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(TmSpacing.lg)) {
        GlassCard { Text("GlassCard", style = TmTheme.typography.panelTitle, color = TmTheme.colors.text.primary) }
        TmCard { Text("TmCard", style = TmTheme.typography.panelTitle, color = TmTheme.colors.text.primary) }
    }
}
