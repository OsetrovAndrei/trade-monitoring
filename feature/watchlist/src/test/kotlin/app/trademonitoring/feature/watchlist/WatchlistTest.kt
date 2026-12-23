package app.trademonitoring.feature.watchlist

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.domain.watchlist.Watchlist
import app.trademonitoring.core.domain.workspace.Layout
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.MarketApi
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.testing.FakeLiveMarket
import app.trademonitoring.core.testing.FakeMarketApi
import app.trademonitoring.core.testing.FakeWatchlistRepository
import app.trademonitoring.core.testing.FakeWorkspaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val BTC = Symbol("BINANCE:BTCUSDT")
private val ETH = Symbol("BINANCE:ETHUSDT")

private fun candle(symbol: Symbol, open: Double, close: Double, hour: Long = 0) =
    Candle(symbol, Timeframe.H1, hour * Timeframe.H1.millis, open, maxOf(open, close), minOf(open, close), close, 1.0, closed = false)

class QuoteTest {
    @Test
    fun `the quote is the last close against the close 24 hours back, as on the chart`() {
        // Hours 0..24: the reference is hour 0 (closing at 100), the last close is 110.
        val day = (0L..24L).map { candle(BTC, 99.0, if (it == 0L) 100.0 else if (it == 24L) 110.0 else 105.0, hour = it) }
        val quote = assertNotNull(quoteFrom(day))
        assertEquals(110.0, quote.price)
        assertEquals(10.0, assertNotNull(quote.changePercent), 1e-9)
        assertEquals(100.0, quote.reference)
    }

    @Test
    fun `history holds closed candles only, so the reference is counted from the forming hour`() {
        // Closed hours 0..24; hour 25 is forming and lives only on the chart, whose reference is then hour 1.
        val history = (0L..24L).map { candle(BTC, 99.0, if (it == 1L) 100.0 else 110.0, hour = it).copy(closed = true) }
        val quote = assertNotNull(quoteFrom(history))
        assertEquals(100.0, quote.reference)
        assertEquals(10.0, assertNotNull(quote.changePercent), 1e-9)
    }

    @Test
    fun `less than a day of candles gives a price without a change`() {
        val quote = assertNotNull(quoteFrom(listOf(candle(BTC, 90.0, 95.0, hour = 0), candle(BTC, 100.0, 99.0, hour = 1))))
        assertEquals(99.0, quote.price)
        assertNull(quote.changePercent)
        assertNull(quote.withPrice(101.0).changePercent)
    }

    @Test
    fun `no candles gives no quote`() {
        assertNull(quoteFrom(emptyList()))
    }

    @Test
    fun `before the first hour closes the price comes from the last minute`() = runTest {
        val api = object : MarketApi by FakeMarketApi() {
            override suspend fun candles(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int?) =
                Result.Success(
                    CandleHistoryResponse(if (timeframe == Timeframe.M1) listOf(candle(symbol, 100.0, 101.0)) else emptyList()),
                )
        }
        val quote = RestQuoteSource(api).quotes(listOf(BTC)).first().quotes.getValue(BTC)
        assertEquals(Quote(101.0, null), quote)
    }

    /** A day of hourly candles: 100 until the last one, which closes at [close]. */
    private fun day(symbol: Symbol, close: Double) =
        (0L..24L).map { candle(symbol, 100.0, if (it == 24L) close else 100.0, hour = it) }

    private inner class CandleApi(val bySymbol: Map<Symbol, Double?>) : MarketApi {
        private val fixtures = FakeMarketApi()
        var calls = 0

        override suspend fun candles(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int?): Result<CandleHistoryResponse> {
            calls++
            val close = bySymbol[symbol] ?: return Result.Failure(java.io.IOException("down"))
            return Result.Success(CandleHistoryResponse(day(symbol, close)))
        }

        override suspend fun searchInstruments(query: String, limit: Int?) = fixtures.searchInstruments(query, limit)
        override suspend fun instruments(symbols: List<Symbol>) = fixtures.instruments(symbols)
        override suspend fun news(symbols: List<Symbol>, sources: List<String>, languages: List<String>, beforeMs: Long?, limit: Int?): Result<NewsFeedResponse> =
            fixtures.news(symbols, sources, languages, beforeMs, limit)
    }

    @Test
    fun `a failed symbol is absent and a later success fills it in`() = runTest {
        val api = CandleApi(mapOf(BTC to 120.0, ETH to null))
        val emitted = RestQuoteSource(api, refreshMs = 1_000).quotes(listOf(BTC, ETH)).take(1).toList()
        assertEquals(setOf(BTC), emitted.single().quotes.keys)
        assertEquals(false, emitted.single().offline)
        assertEquals(20.0, assertNotNull(emitted.single().quotes.getValue(BTC).changePercent), 1e-9)
        assertEquals(100.0, emitted.single().quotes.getValue(BTC).reference)
    }

    @Test
    fun `no answer at all marks the board offline`() = runTest {
        val board = RestQuoteSource(CandleApi(emptyMap())).quotes(listOf(BTC, ETH)).first()
        assertEquals(QuoteBoard(offline = true), board)
    }

    @Test
    fun `no symbols emits an empty map once without polling`() = runTest {
        val api = CandleApi(emptyMap())
        val emitted = RestQuoteSource(api).quotes(emptyList()).toList()
        assertEquals(listOf(QuoteBoard()), emitted)
        assertEquals(0, api.calls)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LiveQuoteSourceTest {
    private val live = FakeLiveMarket()
    private val base = QuoteSource { MutableStateFlow(QuoteBoard(mapOf(BTC to Quote(100.0, 10.0)))) }

    @Test
    fun `without ticks the REST quotes pass through`() = runTest {
        val result = LiveQuoteSource(base, live, throttleMs = 100).quotes(listOf(BTC)).first()
        assertEquals(Quote(100.0, 10.0), result.quotes.getValue(BTC))
    }

    @Test
    fun `a tick moves the price against the same reference`() = runTest(UnconfinedTestDispatcher()) {
        val seen = mutableListOf<Quote?>()
        val job = backgroundScope.launch { LiveQuoteSource(base, live, throttleMs = 100).quotes(listOf(BTC)).collect { seen += it.quotes[BTC] } }
        live.send(Tick(BTC, 99.0, 1.0, 0))
        live.send(Tick(ETH, 5.0, 1.0, 0))
        testScheduler.advanceTimeBy(150)
        job.cancel()
        val last = assertNotNull(seen.last())
        // The reference was 100 / 1.10 = 90.909..., so 99 is +8.9% over 24 h.
        assertEquals(99.0, last.price)
        assertEquals((99.0 - 100.0 / 1.1) / (100.0 / 1.1) * 100, assertNotNull(last.changePercent), 1e-9)
        assertEquals(0, live.tickCollectors)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LiveQuoteWithoutHistoryTest {
    @Test
    fun `a tick gives a price to a symbol without history`() = runTest(UnconfinedTestDispatcher()) {
        val live = FakeLiveMarket()
        val seen = mutableListOf<Quote?>()
        val source = LiveQuoteSource({ MutableStateFlow(QuoteBoard()) }, live, throttleMs = 100)
        val job = backgroundScope.launch { source.quotes(listOf(ETH)).collect { seen += it.quotes[ETH] } }
        live.send(Tick(ETH, 5.0, 1.0, 0))
        testScheduler.advanceTimeBy(150)
        job.cancel()
        assertEquals(Quote(5.0, null), seen.last())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val lists = FakeWatchlistRepository()
    private val workspaces = FakeWorkspaceRepository()
    private val prices = MutableStateFlow(mapOf(BTC to Quote(100.0, 1.5)))
    private val requested = mutableListOf<List<Symbol>>()
    private val source = QuoteSource { symbols -> requested += symbols; prices.map { QuoteBoard(it.filterKeys(symbols::contains)) } }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm() = WatchlistViewModel(lists, workspaces, source, picker = null)

    @Test
    fun `before the database answers the state is not loaded, then empty`() = runTest(dispatcher) {
        val vm = vm()
        assertEquals(false, vm.state.value.loaded)
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(true, vm.state.value.loaded)
        assertEquals(emptyList(), vm.state.value.lists)
    }

    @Test
    fun `adding a symbol with no list creates the default one and shows the price`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.state.collect {} }
        vm.onAddSymbol(BTC, defaultName = "Main")
        val state = vm.state.value
        assertEquals(listOf("Main"), state.lists.map { it.name })
        assertEquals(listOf(QuoteRow(BTC, Quote(100.0, 1.5))), state.rows)
    }

    @Test
    fun `a symbol without a price yet has no quote`() = runTest(dispatcher) {
        val id = lists.createWatchlist("Crypto")
        lists.addSymbol(id, ETH)
        val vm = vm()
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(listOf(QuoteRow(ETH, null)), vm.state.value.rows)
    }

    @Test
    fun `selecting a list shows its symbols and only its symbols are priced`() = runTest(dispatcher) {
        val a = lists.createWatchlist("A")
        val b = lists.createWatchlist("B")
        lists.addSymbol(a, BTC)
        lists.addSymbol(b, ETH)
        val vm = vm()
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(a, vm.state.value.selectedId)
        vm.onSelectList(b)
        assertEquals(b, vm.state.value.selectedId)
        assertEquals(listOf(ETH), vm.state.value.rows.map { it.symbol })
        assertEquals(listOf(listOf(BTC), listOf(ETH)), requested.filter { it.isNotEmpty() })
    }

    @Test
    fun `removing a symbol and deleting a list`() = runTest(dispatcher) {
        val a = lists.createWatchlist("A")
        val b = lists.createWatchlist("B")
        lists.addSymbol(a, BTC)
        lists.addSymbol(a, ETH)
        val vm = vm()
        backgroundScope.launch { vm.state.collect {} }
        vm.onRemoveSymbol(BTC)
        assertEquals(listOf(ETH), vm.state.value.rows.map { it.symbol })
        vm.onDeleteList(a)
        assertEquals(listOf(b), vm.state.value.lists.map { it.id })
        assertEquals(b, vm.state.value.selectedId)
    }

    @Test
    fun `a blank list name creates nothing`() = runTest(dispatcher) {
        val vm = vm()
        vm.onCreateList("   ")
        assertEquals(emptyList<Watchlist>(), lists.watchlists.first())
        vm.onCreateList(" Tech ")
        assertEquals(listOf("Tech"), lists.watchlists.first().map { it.name })
    }

    @Test
    fun `add to slot writes the active slot or says there is none`() = runTest(dispatcher) {
        val workspaceId = workspaces.createWorkspace("Main", Layout.TWO)
        workspaces.setActiveWorkspace(workspaceId)
        val vm = vm()
        backgroundScope.launch { vm.state.collect {} }

        vm.onAddToSlot(BTC)
        assertEquals(WatchlistNotice.NoActiveSlot, vm.state.value.notice)

        workspaces.setActiveSlot(1)
        vm.onAddToSlot(BTC)
        assertEquals(WatchlistNotice.AddedToSlot(BTC), vm.state.value.notice)
        assertEquals(BTC, workspaces.workspaces.first().single().slots[1].symbol)
    }
}
