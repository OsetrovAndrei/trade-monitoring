package app.trademonitoring.core.network

import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/**
 * The REST client for API v1, everything through the one base URL from the settings store.
 * Every request carries the access token, and instrument and news requests carry `showRussianContent`.
 * Failures come back as [Result.Failure]: [ApiException] for an HTTP error, otherwise the I/O error.
 */
interface MarketApi {
    /** One page of candle history, oldest first, ending before [beforeMs] (the newest page when null). */
    suspend fun candles(
        symbol: Symbol,
        timeframe: Timeframe,
        beforeMs: Long? = null,
        limit: Int? = null,
    ): Result<CandleHistoryResponse>

    suspend fun searchInstruments(query: String, limit: Int? = null): Result<InstrumentSearchResponse>

    suspend fun instruments(symbols: List<Symbol>): Result<InstrumentSearchResponse>

    suspend fun news(
        symbols: List<Symbol> = emptyList(),
        sources: List<String> = emptyList(),
        languages: List<String> = emptyList(),
        beforeMs: Long? = null,
        limit: Int? = null,
    ): Result<NewsFeedResponse>
}
