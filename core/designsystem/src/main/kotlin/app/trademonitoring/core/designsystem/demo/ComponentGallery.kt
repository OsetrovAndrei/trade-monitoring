package app.trademonitoring.core.designsystem.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.R
import app.trademonitoring.core.designsystem.components.GlassCard
import app.trademonitoring.core.designsystem.components.PriceChange
import app.trademonitoring.core.designsystem.components.TmBottomBar
import app.trademonitoring.core.designsystem.components.TmBottomSheet
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmCard
import app.trademonitoring.core.designsystem.components.TmChip
import app.trademonitoring.core.designsystem.components.TmDivider
import app.trademonitoring.core.designsystem.components.TmListRow
import app.trademonitoring.core.designsystem.components.TmNavItem
import app.trademonitoring.core.designsystem.components.TmSwitch
import app.trademonitoring.core.designsystem.components.TmTag
import app.trademonitoring.core.designsystem.components.TmTopBar
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.designsystem.theme.TmThemes

/**
 * The component gallery of the debug menu. The first section shows the two glass renderings side by side:
 * the see-through glass needs API 31+, so below it both cards use the translucent fill.
 */
@Composable
fun ComponentGallery() {
    var chip by rememberSaveable { mutableStateOf("1h") }
    var switch by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var navIndex by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TmTopBar(stringResource(R.string.ds_demo_title))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TmSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TmSpacing.xl),
        ) {
            Section(R.string.ds_demo_glass) {
                Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.lg)) {
                    GlassExample(R.string.ds_demo_glass_auto, lessEffects = false, Modifier.weight(1f))
                    GlassExample(R.string.ds_demo_glass_less, lessEffects = true, Modifier.weight(1f))
                }
                Text(
                    stringResource(if (android.os.Build.VERSION.SDK_INT >= 31) R.string.ds_demo_blur_on else R.string.ds_demo_blur_off),
                    style = TmTheme.typography.caption,
                    color = TmTheme.colors.text.secondary,
                )
            }
            Section(R.string.ds_demo_buttons) {
                Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                    TmButton(stringResource(R.string.ds_demo_primary), onClick = { sheet = true })
                    TmButton(stringResource(R.string.ds_demo_secondary), onClick = {}, style = TmButtonStyle.Secondary)
                    TmButton(stringResource(R.string.ds_demo_text), onClick = {}, style = TmButtonStyle.Text)
                }
            }
            Section(R.string.ds_demo_chips) {
                Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    listOf("1m", "5m", "1h", "1d").forEach { TmChip(it, selected = chip == it, onClick = { chip = it }) }
                    TmTag("xStock")
                }
            }
            Section(R.string.ds_demo_switch) {
                Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    TmSwitch(checked = switch, onCheckedChange = { switch = it })
                    TmSwitch(checked = switch, onCheckedChange = { switch = it }, small = true)
                }
            }
            Section(R.string.ds_demo_rows) {
                TmCard(contentPadding = PaddingValues(TmSpacing.sm)) {
                    TmListRow("BTC/USDT", subtitle = "Binance", trailing = { PriceChange(1.234) }, onClick = {})
                    TmDivider()
                    TmListRow("AAPLx/USDT", subtitle = "Bybit", trailing = { PriceChange(-0.87) }, selected = true, onClick = {})
                    TmDivider()
                    TmListRow("ETH/USDT", subtitle = "Binance", trailing = { PriceChange(0.0) }, onClick = {})
                }
            }
            Section(R.string.ds_demo_themes) {
                TmCard {
                    TmThemes.all.forEach { theme ->
                        val soon = stringResource(R.string.ds_theme_soon)
                        TmListRow(
                            title = stringResource(theme.titleRes),
                            subtitle = if (theme.available) null else soon,
                            selected = theme.available,
                        )
                    }
                }
            }
        }
        TmBottomBar(
            listOf(R.string.ds_demo_nav_charts, R.string.ds_demo_nav_search, R.string.ds_demo_nav_news).mapIndexed { index, label ->
                TmNavItem(
                    label = stringResource(label),
                    selected = navIndex == index,
                    onClick = { navIndex = index },
                    icon = { NavDot(selected = navIndex == index) },
                )
            },
        )
    }
    if (sheet) {
        TmBottomSheet(onDismiss = { sheet = false }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = TmSpacing.xl, vertical = TmSpacing.lg)) {
                Text(stringResource(R.string.ds_demo_sheet_title), style = TmTheme.typography.sheetTitle, color = TmTheme.colors.text.primary)
                Text(
                    stringResource(R.string.ds_demo_sheet_body),
                    Modifier.padding(vertical = TmSpacing.lg),
                    style = TmTheme.typography.body,
                    color = TmTheme.colors.text.secondary,
                )
                TmButton(stringResource(R.string.ds_demo_close), onClick = { sheet = false }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Section(titleRes: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
        Text(stringResource(titleRes), style = TmTheme.typography.panelTitle, color = TmTheme.colors.text.primary)
        content()
    }
}

/** A glass card under its own theme scope, so [lessEffects] can differ from the app setting. */
@Composable
private fun GlassExample(titleRes: Int, lessEffects: Boolean, modifier: Modifier) {
    TmTheme(lessEffects = lessEffects) {
        GlassCard(modifier) {
            Text(stringResource(titleRes), style = TmTheme.typography.label, color = TmTheme.colors.text.primary)
            Text("BTC/USDT 97 412,50", style = TmTheme.typography.price, color = TmTheme.colors.text.secondary)
        }
    }
}

/** Stands in for an icon: the design system ships none. */
@Composable
private fun NavDot(selected: Boolean) {
    val colors = TmTheme.colors
    Box(
        Modifier
            .size(if (selected) 10.dp else 8.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent.base else colors.text.tertiary),
    )
}
