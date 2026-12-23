package app.trademonitoring.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.glass.glass
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme

/**
 * The top bar: an optional navigation slot (a back button), the title and actions. It is transparent, so the
 * background shows through; it adds the status bar inset itself.
 */
@Composable
fun TmTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = TmSize.rowHeight)
            .padding(horizontal = TmSize.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TmSpacing.md),
    ) {
        navigation?.invoke()
        Text(
            title,
            Modifier.weight(1f),
            style = TmTheme.typography.screenTitle,
            color = TmTheme.colors.text.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

/** One destination of [TmBottomBar]. The icon is a slot, so the design system needs no icon library. */
class TmNavItem(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val icon: @Composable () -> Unit,
)

/** The floating bottom navigation bar: glass, 68 dp high, 16 dp above the edge (plus the navigation bar inset). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TmBottomBar(items: List<TmNavItem>, modifier: Modifier = Modifier) {
    // The keyboard needs the room, and a screen with a field can then pad by its height alone.
    if (WindowInsets.isImeVisible) return
    val colors = TmTheme.colors
    Row(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = TmSize.screenPadding)
            .padding(bottom = TmSize.bottomNavFloat)
            .fillMaxWidth()
            .height(TmSize.bottomNavHeight)
            .glass(RoundedCornerShape(TmRadius.navBar)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val tint = if (item.selected) colors.accent.text else colors.text.tertiary
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = TmSize.minTouchTarget)
                    .semantics { selected = item.selected }
                    .clickable(role = Role.Tab, onClick = item.onClick),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // A text or icon glyph takes the colour of the label.
                CompositionLocalProvider(LocalContentColor provides tint) { Box { item.icon() } }
                Text(item.label, style = TmTheme.typography.micro, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Preview
@Composable
private fun BarsPreview() = PreviewSurface {
    Column {
        TmTopBar("Aurora")
        val dot: @Composable () -> Unit = { Box(Modifier.width(20.dp).height(20.dp).background(TmTheme.colors.text.tertiary)) }
        TmBottomBar(
            listOf(
                TmNavItem("Charts", selected = true, onClick = {}, icon = dot),
                TmNavItem("Search", selected = false, onClick = {}, icon = dot),
                TmNavItem("News", selected = false, onClick = {}, icon = dot),
            ),
        )
    }
}
