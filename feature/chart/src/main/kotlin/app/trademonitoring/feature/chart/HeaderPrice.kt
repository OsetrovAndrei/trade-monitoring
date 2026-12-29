package app.trademonitoring.feature.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.transform

/** Digits that change more often than this cannot be read, while the candles move with every batch of trades. */
internal const val HEADER_EVERY_MS = 400L

/** The numbers of the slot header. They change together, so the change always belongs to the price next to it. */
@Immutable
internal data class HeaderPrice(val last: Double?, val changePercent: Double?)

/** The header numbers of [state], refreshed at most once per [HEADER_EVERY_MS]. Another series shows its own at once. */
@Composable
internal fun rememberHeaderPrice(state: ChartSlotUiState): HeaderPrice {
    val latest by rememberUpdatedState(HeaderPrice(state.lastPrice, state.changePercent))
    // The first price is part of the key, so it does not wait either.
    val series = Triple(state.symbol, state.timeframe, state.lastPrice == null)
    var shown by remember(series) { mutableStateOf(latest) }
    LaunchedEffect(series) { snapshotFlow { latest }.atMostEvery(HEADER_EVERY_MS).collect { shown = it } }
    return shown
}

/** Passes a value on at once, then waits [periodMs] and takes the newest one, so the last value is never lost. */
internal fun <T> Flow<T>.atMostEvery(periodMs: Long): Flow<T> = conflate().transform {
    emit(it)
    delay(periodMs)
}
