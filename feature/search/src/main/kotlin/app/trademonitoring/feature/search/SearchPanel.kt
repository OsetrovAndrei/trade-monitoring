package app.trademonitoring.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.designsystem.components.TmButton
import app.trademonitoring.core.designsystem.components.TmButtonStyle
import app.trademonitoring.core.designsystem.components.TmDivider
import app.trademonitoring.core.designsystem.components.TmListRow
import app.trademonitoring.core.designsystem.components.TmTag
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.model.Symbol

/**
 * The search field and the result list, shared by the full screen and the instrument picker sheet.
 * Stateless: [onPick] says what a tap on a row does, [rowAction] adds an optional button at the end of a row.
 */
@Composable
fun SearchPanel(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onPick: (Symbol) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    rowAction: (@Composable (InstrumentItem) -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
        SearchField(state.query, onQueryChange, autoFocus)
        val notice = state.notice
        if (notice != null) {
            Text(
                noticeText(notice),
                Modifier.padding(horizontal = TmSpacing.lg),
                style = TmTheme.typography.caption,
                color = TmTheme.colors.accent.text,
            )
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 160.dp)) {
            when (state.status) {
                SearchStatus.Idle -> Hint(stringResource(R.string.search_hint))
                SearchStatus.Loading -> if (state.items.isEmpty()) Hint(stringResource(R.string.search_loading)) else Results(state.items, onPick, rowAction)
                SearchStatus.Results -> Results(state.items, onPick, rowAction)
                SearchStatus.Empty -> Hint(stringResource(R.string.search_empty, state.query.trim()))
                SearchStatus.Error -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.search_error), style = TmTheme.typography.body, color = TmTheme.colors.text.secondary)
                    TmButton(stringResource(R.string.search_retry), onClick = onRetry, style = TmButtonStyle.Secondary)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, autoFocus: Boolean) {
    val colors = TmTheme.colors
    val shape = RoundedCornerShape(TmRadius.input)
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .background(colors.surface.input, shape)
            .border(1.dp, colors.surface.inputBorder, shape)
            .padding(horizontal = TmSpacing.xl, vertical = TmSpacing.lg),
        singleLine = true,
        textStyle = TmTheme.typography.body.copy(color = colors.text.primary),
        cursorBrush = SolidColor(colors.accent.base),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Search),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(stringResource(R.string.search_placeholder), style = TmTheme.typography.body, color = colors.text.tertiary)
                }
                inner()
            }
        },
    )
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxSize().padding(TmSpacing.xl), contentAlignment = Alignment.Center) {
        Text(text, style = TmTheme.typography.body, color = TmTheme.colors.text.secondary)
    }
}

@Composable
private fun Results(items: List<InstrumentItem>, onPick: (Symbol) -> Unit, rowAction: (@Composable (InstrumentItem) -> Unit)?) {
    LazyColumn(Modifier.fillMaxWidth()) {
        items(items, key = { it.symbol.value }) { item ->
            InstrumentRow(item, onClick = { onPick(item.symbol) }, action = rowAction)
            TmDivider()
        }
    }
}

/** One result: the pair and the venue's name, a mark for the kind and, for an xStock, the stock behind it. */
@Composable
fun InstrumentRow(item: InstrumentItem, onClick: () -> Unit, modifier: Modifier = Modifier, action: (@Composable (InstrumentItem) -> Unit)? = null) {
    TmListRow(
        title = item.pair,
        subtitle = "${item.name} · ${item.exchange}",
        modifier = modifier,
        onClick = onClick,
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                when (item.kind) {
                    InstrumentKind.XStock -> {
                        TmTag(stringResource(R.string.search_kind_xstock))
                        if (item.underlying != null) {
                            Text(
                                stringResource(R.string.search_underlying, item.underlying),
                                style = TmTheme.typography.caption,
                                color = TmTheme.colors.text.secondary,
                            )
                        }
                    }
                    InstrumentKind.Stock -> TmTag(stringResource(R.string.search_kind_stock))
                    InstrumentKind.Crypto -> TmTag(stringResource(R.string.search_kind_crypto))
                }
            }
            action?.invoke(item)
        },
    )
}

@Composable
private fun noticeText(notice: SearchNotice): String = when (notice) {
    is SearchNotice.AddedToSlot -> stringResource(R.string.search_added_to_slot, notice.symbol.ticker)
    SearchNotice.NoActiveSlot -> stringResource(R.string.search_no_active_slot)
}
