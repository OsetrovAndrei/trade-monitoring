package app.trademonitoring.core.testing

import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.ContractFixtures
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.resultOf
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.MarketApi
import kotlinx.serialization.KSerializer

/**
 * [MarketApi] that serves the contract v1 JSON fixtures (the same files the server tests use).
 * The first candle page is `rest/candles` (it links to an older page), a request with `beforeMs` gets
 * `rest/candles-last-page`. Set [failure] to make every call fail, e.g. to test the offline path.
 */
class FakeMarketApi : MarketApi {
    var failure: Throwable? = null

    /** Every candle request, in order, for assertions. */
    val candleRequests = mutableListOf<CandleRequest>()

    data class CandleRequest(val symbol: Symbol, val timeframe: Timeframe, val beforeMs: Long?, val limit: Int?)

    override suspend fun candles(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int?): Result<CandleHistoryResponse> {
        candleRequests += CandleRequest(symbol, timeframe, beforeMs, limit)
        val name = if (beforeMs == null) "rest/candles" else "rest/candles-last-page"
        return fixture(name, CandleHistoryResponse.serializer())
    }

    override suspend fun searchInstruments(query: String, limit: Int?): Result<InstrumentSearchResponse> =
        fixture("rest/instruments", InstrumentSearchResponse.serializer())

    override suspend fun instruments(symbols: List<Symbol>): Result<InstrumentSearchResponse> =
        fixture("rest/instruments", InstrumentSearchResponse.serializer())

    override suspend fun news(
        symbols: List<Symbol>,
        sources: List<String>,
        languages: List<String>,
        beforeMs: Long?,
        limit: Int?,
    ): Result<NewsFeedResponse> = fixture("rest/news", NewsFeedResponse.serializer())

    private fun <T> fixture(name: String, serializer: KSerializer<T>): Result<T> {
        failure?.let { return Result.Failure(it) }
        return resultOf { ContractJson.decodeFromString(serializer, ContractFixtures.load(name)) }
    }
}
