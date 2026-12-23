package app.trademonitoring.feature.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.common.PriceFormatter
import app.trademonitoring.core.designsystem.components.PriceChange
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmChip
import app.trademonitoring.core.designsystem.components.TmDivider
import app.trademonitoring.core.designsystem.components.TmListRow
import app.trademonitoring.core.designsystem.components.TmTopBar
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.model.Symbol
import java.util.Locale

/** Stateless watchlist screen: the list tabs, the symbols with price and 24 h change, and the actions. */
@Composable
fun WatchlistScreen(
    state: WatchlistUiState,
    canAddSymbol: Boolean,
    onSelectList: (Long) -> Unit,
    onCreateList: (String) -> Unit,
    onDeleteList: (Long) -> Unit,
    onAddSymbol: () -> Unit,
    onRemoveSymbol: (Symbol) -> Unit,
    onAddToSlot: (Symbol) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        TmTopBar(stringResource(R.string.watchlist_title))
        Column(Modifier.padding(horizontal = TmSize.screenPadding), verticalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                items(state.lists, key = { it.id }) { tab ->
                    TmChip(listTitle(tab.name), selected = tab.id == state.selectedId, onClick = { onSelectList(tab.id) })
                }
                item { TmChip(stringResource(R.string.watchlist_new_list), selected = false, onClick = { creating = !creating }) }
            }
            if (creating) {
                NewListField(onCreate = { name -> onCreateList(name); creating = false })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
                if (canAddSymbol) {
                    TmButton(stringResource(R.string.watchlist_add_symbol), onClick = onAddSymbol)
                }
                val selected = state.selectedId
                if (selected != null) {
                    TmButton(stringResource(R.string.watchlist_delete_list), onClick = { onDeleteList(selected) }, style = TmButtonStyle.Secondary)
                }
            }
            if (state.offline) {
                Text(stringResource(R.string.watchlist_offline), style = TmTheme.typography.caption, color = TmTheme.colors.text.tertiary)
            }
            val notice = state.notice
            if (notice != null) {
                Text(noticeText(notice), style = TmTheme.typography.caption, color = TmTheme.colors.accent.text)
            }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                !state.loaded -> Unit
                state.lists.isEmpty() -> Hint(stringResource(R.string.watchlist_no_lists))
                state.rows.isEmpty() -> Hint(stringResource(R.string.watchlist_empty))
                else -> Rows(state.rows, onAddToSlot, onRemoveSymbol)
            }
        }
    }
}

/** The list made on the first "Add" is stored under its name in that language; it is shown in the current one. */
@Composable
private fun listTitle(name: String): String =
    if (name in DEFAULT_LIST_NAMES) stringResource(R.string.watchlist_default_name) else name

/** `watchlist_default_name` of every language. */
private val DEFAULT_LIST_NAMES = setOf("Основной", "Main", "Основний")

@Composable
private fun Rows(rows: List<QuoteRow>, onAddToSlot: (Symbol) -> Unit, onRemove: (Symbol) -> Unit) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = TmSize.screenPadding)) {
        items(rows, key = { it.symbol.value }) { row ->
            TmListRow(
                title = row.symbol.ticker,
                subtitle = row.symbol.exchange,
                onClick = { onAddToSlot(row.symbol) },
                trailing = {
                    val quote = row.quote
                    if (quote == null) {
                        Text(stringResource(R.string.watchlist_no_price), style = TmTheme.typography.price, color = TmTheme.colors.text.tertiary)
                    } else {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(PriceFormatter.format(quote.price, locale), style = TmTheme.typography.price, color = TmTheme.colors.text.primary)
                            quote.changePercent?.let { PriceChange(it) }
                        }
                    }
                    TmButton(stringResource(R.string.watchlist_remove), onClick = { onRemove(row.symbol) }, style = TmButtonStyle.Text)
                },
            )
            TmDivider()
        }
    }
}

@Composable
private fun NewListField(onCreate: (String) -> Unit) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.input)
    var name by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
        BasicTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier
                .weight(1f)
                .background(colors.surface.input, shape)
                .border(1.dp, colors.surface.inputBorder, shape)
                .padding(horizontal = TmSpacing.xl, vertical = TmSpacing.lg),
            singleLine = true,
            textStyle = TmTheme.typography.body.copy(color = colors.text.primary),
            cursorBrush = SolidColor(colors.accent.base),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text(stringResource(R.string.watchlist_name_placeholder), style = TmTheme.typography.body, color = colors.text.tertiary)
                    inner()
                }
            },
        )
        TmButton(stringResource(R.string.watchlist_create), onClick = { onCreate(name) }, enabled = name.isNotBlank())
    }
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxSize().padding(TmSpacing.xl), contentAlignment = Alignment.Center) {
        Text(text, style = TmTheme.typography.body, color = TmTheme.colors.text.secondary)
    }
}

@Composable
private fun noticeText(notice: WatchlistNotice): String = when (notice) {
    is WatchlistNotice.AddedToSlot -> stringResource(R.string.watchlist_added_to_slot, notice.symbol.ticker)
    WatchlistNotice.NoActiveSlot -> stringResource(R.string.watchlist_no_active_slot)
}
