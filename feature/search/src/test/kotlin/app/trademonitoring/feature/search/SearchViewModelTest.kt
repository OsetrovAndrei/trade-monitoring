package app.trademonitoring.feature.search

import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.MarketApi
import app.trademonitoring.core.testing.FakeMarketApi
import app.trademonitoring.core.testing.FakeWorkspaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val workspaces = FakeWorkspaceRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class RecordingApi(var failure: Throwable? = null, var items: InstrumentSearchResponse? = null) : MarketApi {
        private val fixtures = FakeMarketApi()
        val queries = mutableListOf<String>()

        override suspend fun searchInstruments(query: String, limit: Int?): Result<InstrumentSearchResponse> {
            queries += query
            failure?.let { return Result.Failure(it) }
            return items?.let { Result.Success(it) } ?: fixtures.searchInstruments(query, limit)
        }

        override suspend fun candles(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int?): Result<CandleHistoryResponse> =
            fixtures.candles(symbol, timeframe, beforeMs, limit)

        override suspend fun instruments(symbols: List<Symbol>): Result<InstrumentSearchResponse> = fixtures.instruments(symbols)

        override suspend fun news(
            symbols: List<Symbol>, sources: List<String>, languages: List<String>, beforeMs: Long?, limit: Int?,
        ): Result<NewsFeedResponse> = fixtures.news(symbols, sources, languages, beforeMs, limit)
    }

    @Test
    fun `a slow older response never overwrites a newer query`() = runTest(dispatcher) {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val api = object : MarketApi by RecordingApi() {
            override suspend fun searchInstruments(query: String, limit: Int?): Result<InstrumentSearchResponse> {
                if (query == "bt") gate.await()
                return Result.Success(InstrumentSearchResponse(emptyList()))
            }
        }
        val vm = SearchViewModel(api, workspaces)
        vm.onQueryChanged("bt")
        advanceTimeBy(400)
        vm.onQueryChanged("btc")
        advanceTimeBy(100)
        gate.complete(Unit)
        advanceTimeBy(100)
        assertEquals(SearchStatus.Loading, vm.state.value.status)
        advanceUntilIdle()
        assertEquals(SearchStatus.Empty, vm.state.value.status)
    }

    @Test
    fun `editing only whitespace sends no new request`() = runTest(dispatcher) {
        val api = RecordingApi()
        val vm = SearchViewModel(api, workspaces)
        vm.onQueryChanged("btc")
        advanceUntilIdle()
        vm.onQueryChanged("btc ")
        advanceUntilIdle()
        assertEquals(listOf("btc"), api.queries)
        assertEquals(SearchStatus.Results, vm.state.value.status)
    }

    @Test
    fun `starts idle`() = runTest(dispatcher) {
        val vm = SearchViewModel(RecordingApi(), workspaces)
        advanceUntilIdle()
        assertEquals(SearchUiState(), vm.state.value)
    }

    @Test
    fun `typing is debounced into one request`() = runTest(dispatcher) {
        val api = RecordingApi()
        val vm = SearchViewModel(api, workspaces)
        vm.onQueryChanged("b")
        advanceTimeBy(100)
        vm.onQueryChanged("bt")
        advanceTimeBy(100)
        vm.onQueryChanged("btc")
        assertEquals(SearchStatus.Loading, vm.state.value.status)
        advanceUntilIdle()
        assertEquals(listOf("btc"), api.queries)
        assertEquals(SearchStatus.Results, vm.state.value.status)
    }

    @Test
    fun `an xStock result shows its underlying stock`() = runTest(dispatcher) {
        val vm = SearchViewModel(RecordingApi(), workspaces)
        vm.onQueryChanged("aapl")
        advanceUntilIdle()
        val items = vm.state.value.items
        val crypto = items.first { it.kind == InstrumentKind.Crypto }
        assertEquals("BTC/USDT", crypto.pair)
        assertEquals("BINANCE", crypto.exchange)
        assertNull(crypto.underlying)
        val xstock = items.first { it.kind == InstrumentKind.XStock }
        assertEquals("AAPL", xstock.underlying)
        assertEquals(Symbol("BYBIT:AAPLXUSDT"), xstock.symbol)
    }

    @Test
    fun `blank query clears results without a request`() = runTest(dispatcher) {
        val api = RecordingApi()
        val vm = SearchViewModel(api, workspaces)
        vm.onQueryChanged("btc")
        advanceUntilIdle()
        vm.onQueryChanged("  ")
        assertEquals(SearchStatus.Idle, vm.state.value.status)
        assertTrue(vm.state.value.items.isEmpty())
        advanceUntilIdle()
        assertEquals(listOf("btc"), api.queries)
    }

    @Test
    fun `no matches gives the empty state`() = runTest(dispatcher) {
        val vm = SearchViewModel(RecordingApi(items = InstrumentSearchResponse(emptyList())), workspaces)
        vm.onQueryChanged("zzzz")
        advanceUntilIdle()
        assertEquals(SearchStatus.Empty, vm.state.value.status)
    }

    @Test
    fun `a failure gives the error state and retry recovers`() = runTest(dispatcher) {
        val api = RecordingApi(failure = java.io.IOException("offline"))
        val vm = SearchViewModel(api, workspaces)
        vm.onQueryChanged("btc")
        advanceUntilIdle()
        assertEquals(SearchStatus.Error, vm.state.value.status)

        api.failure = null
        vm.onRetry()
        assertEquals(SearchStatus.Loading, vm.state.value.status)
        advanceUntilIdle()
        assertEquals(SearchStatus.Results, vm.state.value.status)
        assertEquals(listOf("btc", "btc"), api.queries)
    }

    @Test
    fun `add to slot writes the active slot`() = runTest(dispatcher) {
        val id = workspaces.createWorkspace("Main", Layout.TWO)
        workspaces.setActiveWorkspace(id)
        workspaces.setActiveSlot(1)
        val vm = SearchViewModel(RecordingApi(), workspaces)
        val symbol = Symbol("BINANCE:BTCUSDT")

        vm.onAddToSlot(symbol)
        advanceUntilIdle()

        assertEquals(SearchNotice.AddedToSlot(symbol), vm.state.value.notice)
        val workspace = workspaces.workspaces.let { flow -> flow.first() }.single()
        assertEquals(symbol, workspace.slots[1].symbol)
    }

    @Test
    fun `add to slot without an active slot tells the user`() = runTest(dispatcher) {
        workspaces.ensureWorkspace()
        val vm = SearchViewModel(RecordingApi(), workspaces)
        vm.onAddToSlot(Symbol("BINANCE:BTCUSDT"))
        advanceUntilIdle()
        assertEquals(SearchNotice.NoActiveSlot, vm.state.value.notice)
    }

    @Test
    fun `typing again clears the notice`() = runTest(dispatcher) {
        workspaces.ensureWorkspace()
        val vm = SearchViewModel(RecordingApi(), workspaces)
        vm.onAddToSlot(Symbol("BINANCE:BTCUSDT"))
        advanceUntilIdle()
        vm.onQueryChanged("eth")
        assertNull(vm.state.value.notice)
    }
}

class InstrumentItemMappingTest {
    @Test
    fun `a plain stock keeps no underlying`() {
        val item = app.trademonitoring.contract.Instrument(
            symbol = Symbol("FINNHUB:AAPL"), name = "Apple", type = app.trademonitoring.contract.InstrumentType.STOCK,
            baseAsset = "AAPL", quoteAsset = "USD", origin = app.trademonitoring.core.model.ContentOrigin.US,
            underlying = Symbol("FINNHUB:AAPL"),
        ).toItem()
        assertEquals(InstrumentKind.Stock, item.kind)
        assertNull(item.underlying)
    }
}
