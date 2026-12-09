package app.trademonitoring.contract

import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Error body of every REST endpoint (HTTP 4xx/5xx). */
@Serializable
data class ApiError(val code: String, val message: String)

/**
 * Candles of one symbol and timeframe, oldest first, ending before the request's `beforeMs` (newest page when absent).
 * [nextBeforeMs] is the `beforeMs` of the next older page, or null when there is no more history.
 */
@Serializable
data class CandleHistoryResponse(
    val candles: List<Candle>,
    val nextBeforeMs: Long? = null,
)

@Serializable
enum class InstrumentType {
    @SerialName("crypto") CRYPTO,
    @SerialName("stock") STOCK,

    /** A token that tracks a stock (xStocks); see [Instrument.underlying]. */
    @SerialName("tokenized_stock") TOKENIZED_STOCK,
}

@Serializable
data class Instrument(
    val symbol: Symbol,
    val name: String,
    val type: InstrumentType,
    val baseAsset: String,
    val quoteAsset: String,
    val origin: ContentOrigin,
    /** The stock behind a tokenized stock, e.g. `BYBIT:AAPLXUSDT` -> `FINNHUB:AAPL`. */
    val underlying: Symbol? = null,
)

@Serializable
data class InstrumentSearchResponse(val items: List<Instrument>)

@Serializable
data class NewsItem(
    val id: String,
    val title: String,
    val summary: String? = null,
    val url: String,
    val source: String,
    /** ISO 639-1 language of the text. */
    val language: String,
    val publishedAtMs: Long,
    val symbols: List<Symbol> = emptyList(),
    /** ISO 3166-1 alpha-2 codes of the countries the item is about. */
    val countries: List<String> = emptyList(),
    val origin: ContentOrigin,
)

/** News, newest first. Paging works like [CandleHistoryResponse]. There is no WS push in the MVP. */
@Serializable
data class NewsFeedResponse(
    val items: List<NewsItem>,
    val nextBeforeMs: Long? = null,
)
