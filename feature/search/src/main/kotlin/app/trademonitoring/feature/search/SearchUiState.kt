package app.trademonitoring.feature.search

import androidx.compose.runtime.Immutable
import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.Symbol

/** What the search panel shows. Immutable: the ViewModel emits a new value on every change. */
@Immutable
data class SearchUiState(
    val query: String = "",
    val status: SearchStatus = SearchStatus.Idle,
    val items: List<InstrumentItem> = emptyList(),
    /** A one-shot message for the user (shown until the next input), or null. */
    val notice: SearchNotice? = null,
)

enum class SearchStatus { Idle, Loading, Results, Empty, Error }

/** The outcome of "Add to slot", shown as a short message. */
sealed interface SearchNotice {
    data class AddedToSlot(val symbol: Symbol) : SearchNotice

    /** No slot is selected on the grid, so there is nowhere to put the instrument. */
    data object NoActiveSlot : SearchNotice
}

enum class InstrumentKind { Crypto, Stock, XStock }

/** One search result, already shaped for the list. */
@Immutable
data class InstrumentItem(
    val symbol: Symbol,
    /** `BTC/USDT`. */
    val pair: String,
    /** The venue's own name for the instrument, e.g. `Bitcoin / Tether`. */
    val name: String,
    val exchange: String,
    val kind: InstrumentKind,
    /** The stock behind a tokenized stock (`AAPL` for `FINNHUB:AAPL`), null for everything else. */
    val underlying: String?,
)

internal fun Instrument.toItem(): InstrumentItem = InstrumentItem(
    symbol = symbol,
    pair = "$baseAsset/$quoteAsset",
    name = name,
    exchange = symbol.exchange,
    kind = when (type) {
        InstrumentType.CRYPTO -> InstrumentKind.Crypto
        InstrumentType.STOCK -> InstrumentKind.Stock
        InstrumentType.TOKENIZED_STOCK -> InstrumentKind.XStock
    },
    underlying = if (type == InstrumentType.TOKENIZED_STOCK) underlying?.ticker else null,
)
