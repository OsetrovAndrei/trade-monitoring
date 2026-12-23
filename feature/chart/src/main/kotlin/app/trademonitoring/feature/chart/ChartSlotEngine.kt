package app.trademonitoring.feature.chart

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.charts.scale.ChartCandle
import app.trademonitoring.core.charts.scale.ChartType
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.data.CandlePage
import app.trademonitoring.core.data.CandleRepository
import app.trademonitoring.core.domain.market.dayChangePercent
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.ui.ChartMarker
import app.trademonitoring.core.ui.ChartOverlay
import app.trademonitoring.core.ui.mergeMarkers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

/** The series a slot shows. */
data class SlotKey(val symbol: Symbol, val timeframe: Timeframe)

/**
 * The data side of a chart slot, without Android: turns the slot's inputs into [ChartSlotUiState].
 *
 * For a series it loads the cached history, refreshes it from the server, follows the live candles and trades and loads
 * older pages on request; it computes the indicators incrementally and merges the markers of every [ChartOverlay].
 * A new [SlotKey] drops everything of the previous series.
 */
class ChartSlotEngine(
    private val candles: CandleRepository,
    private val overlays: Set<ChartOverlay>,
    private val dispatchers: AppDispatchers,
    /** Older pages loaded on their own while a series has no candle 24 h back, so the 24 h change shows on 1m too. */
    private val dayPages: Int = DAY_PAGES,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun state(
        key: Flow<SlotKey?>,
        chartType: Flow<ChartType>,
        indicators: Flow<Set<ChartIndicator>>,
        olderRequests: Flow<Unit>,
        retries: Flow<Unit>,
    ): Flow<ChartSlotUiState> = key.distinctUntilChanged().flatMapLatest { slot ->
        if (slot == null) {
            combine(chartType, indicators) { type, enabled -> ChartSlotUiState(chartType = type, indicators = enabled) }
        } else {
            val calculator = IndicatorCalculator() // one per series, used by this combine only
            combine(series(slot, olderRequests, retries), chartType, indicators, markers(slot)) { series, type, enabled, markers ->
                val last = series.candles.lastOrNull()
                ChartSlotUiState(
                    symbol = slot.symbol,
                    timeframe = slot.timeframe,
                    chartType = type,
                    indicators = enabled,
                    candles = series.candles,
                    indicatorValues = calculator.compute(series.candles, enabled, series.revision),
                    markers = markers,
                    lastPrice = last?.close,
                    changePercent = changePercent(series.candles, slot.timeframe.millis),
                    loading = series.loading,
                    offline = series.offline,
                    loadingOlder = series.loadingOlder,
                    hasMoreHistory = series.hasMore,
                )
            }.conflate().flowOn(dispatchers.default)
        }
    }

    private fun markers(slot: SlotKey): Flow<List<ChartMarker>> =
        mergeMarkers(overlays, slot.symbol, slot.timeframe)
            .map { list -> list.map { it.copy(timeMs = slot.timeframe.bucketStart(it.timeMs)) } }

    private class SeriesState(
        val candles: List<ChartCandle>,
        /** Grows whenever a candle before the newest one changed or was inserted (see [CandleSeries.revision]). */
        val revision: Int,
        val loading: Boolean,
        val offline: Boolean,
        val loadingOlder: Boolean,
        val hasMore: Boolean,
    )

    private sealed interface SeriesEvent {
        class History(val candles: List<Candle>) : SeriesEvent
        class Live(val candle: Candle) : SeriesEvent
        class Trades(val trades: List<Tick>) : SeriesEvent
        data object Connected : SeriesEvent
        data object Disconnected : SeriesEvent
        data object SourceFailed : SeriesEvent
        data object RefreshRequested : SeriesEvent
        class Refreshed(val ok: Boolean) : SeriesEvent
        data object OlderRequested : SeriesEvent
        class OlderLoaded(val result: Result<CandlePage>) : SeriesEvent
        data object OlderUnblocked : SeriesEvent
    }

    /**
     * One series. Every source only sends events; the loop below is the only code that touches the buffer and the
     * flags, so nothing here needs a lock whichever thread the sources run on.
     *
     * - Trades move the forming candle between the server's candle updates (one a second), in batches of [TRADES_EVERY_MS]
     *   so that a busy pair does not redraw the chart on every trade.
     * - When the connection comes back, or comes up after the first refresh failed, the newest page is refreshed: a quiet
     *   instrument may get no live candle for hours, and would stay offline and incomplete until then.
     * - A connection that stays down for [OFFLINE_AFTER_MS] marks the series offline, since its price stands still.
     * - A live candle that leaves a gap after the newest one (the socket was down meanwhile and the server sends no
     *   snapshot on resubscribe) refreshes the newest page, so the candles closed in between are filled in.
     * - A failed scroll-back blocks further requests for a growing delay, so a chart parked at its oldest candle
     *   while offline does not ask again on every failure. A retry lifts the block.
     * - A failing source (a database error in the cache) marks the series offline and is restarted after a delay,
     *   instead of failing the whole state.
     * - While the series has no candle 24 h back, a few older pages are loaded on their own, so the 24 h change shows
     *   on short timeframes too.
     */
    private fun series(slot: SlotKey, olderRequests: Flow<Unit>, retries: Flow<Unit>): Flow<SeriesState> = channelFlow {
        val events = Channel<SeriesEvent>(Channel.UNLIMITED)
        fun <T> Flow<T>.restarting(): Flow<T> = retryWhen { cause, attempt ->
            if (cause is CancellationException) return@retryWhen false
            events.send(SeriesEvent.SourceFailed)
            delay(backoffMs(attempt))
            true
        }
        launch { candles.observe(slot.symbol, slot.timeframe).restarting().collect { events.send(SeriesEvent.History(it)) } }
        launch { candles.live(slot.symbol, slot.timeframe).restarting().collect { events.send(SeriesEvent.Live(it)) } }
        launch {
            val trades = candles.trades(slot.symbol).restarting().buffer(Channel.UNLIMITED).produceIn(this)
            for (first in trades) { // the first one at once, the ones that follow it together
                val batch = mutableListOf(first)
                while (true) batch += trades.tryReceive().getOrNull() ?: break
                events.send(SeriesEvent.Trades(batch))
                delay(TRADES_EVERY_MS)
            }
        }
        launch {
            var offlineTimer: Job? = null
            candles.connected.collect { connected ->
                offlineTimer?.cancelAndJoin() // so a late Disconnected never follows Connected
                offlineTimer = null
                if (connected) {
                    events.send(SeriesEvent.Connected)
                } else {
                    offlineTimer = launch {
                        delay(OFFLINE_AFTER_MS)
                        events.send(SeriesEvent.Disconnected)
                    }
                }
            }
        }
        launch { olderRequests.collect { events.send(SeriesEvent.OlderRequested) } }
        launch { retries.onStart { emit(Unit) }.collect { events.send(SeriesEvent.RefreshRequested) } }

        val interval = slot.timeframe.millis
        val buffer = CandleSeries(interval)
        var historyLoaded = false
        var sourceFailed = false
        var refreshing = false
        var refreshedOnce = false
        var refreshFailed = false
        var wasConnected = false
        var disconnected = false
        var connectedMeanwhile = false // during a refresh, which may have failed just before
        var loadingOlder = false
        var hasMore = true
        var olderFailures = 0
        var olderBlocked = false
        var autoOlder = 0
        var autoBefore: Long? = null // a page that did not bring the reference is not asked for again

        fun refresh() {
            if (refreshing) return
            refreshing = true
            launch {
                val ok = candles.refresh(slot.symbol, slot.timeframe) is Result.Success
                events.send(SeriesEvent.Refreshed(ok))
            }
        }

        fun retry() {
            refresh()
            if (olderBlocked) {
                olderBlocked = false
                olderFailures = 0
            }
        }

        fun loadOlder(before: Long? = buffer.oldestTimeMs) {
            if (loadingOlder || olderBlocked || !hasMore || before == null) return
            loadingOlder = true
            launch { events.send(SeriesEvent.OlderLoaded(candles.loadOlder(slot.symbol, slot.timeframe, before))) }
        }

        for (event in events) {
            when (event) {
                is SeriesEvent.History -> {
                    buffer.addAll(event.candles)
                    historyLoaded = true
                    sourceFailed = false
                }
                is SeriesEvent.Live -> {
                    val newest = buffer.newestTimeMs
                    buffer.addLive(event.candle)
                    if (newest != null && event.candle.openTimeMs > newest + interval) refresh()
                }
                SeriesEvent.SourceFailed -> sourceFailed = true
                is SeriesEvent.Trades -> event.trades.forEach(buffer::addTrade)
                SeriesEvent.Disconnected -> disconnected = true
                SeriesEvent.Connected -> {
                    disconnected = false
                    connectedMeanwhile = refreshing
                    if (wasConnected || refreshFailed || olderBlocked) retry()
                    wasConnected = true
                }
                SeriesEvent.RefreshRequested -> retry()
                is SeriesEvent.Refreshed -> {
                    refreshing = false
                    refreshedOnce = true
                    refreshFailed = !event.ok
                    if (refreshFailed && connectedMeanwhile) refresh()
                    connectedMeanwhile = false
                }
                SeriesEvent.OlderRequested -> loadOlder()
                is SeriesEvent.OlderLoaded -> {
                    loadingOlder = false
                    when (val result = event.result) {
                        is Result.Success -> {
                            olderFailures = 0
                            buffer.addAll(result.value.candles)
                            // An empty page with "more" would ask for the same page forever.
                            hasMore = result.value.hasMore && result.value.candles.isNotEmpty()
                        }
                        is Result.Failure -> {
                            autoBefore = null
                            olderBlocked = true
                            val delayMs = backoffMs(olderFailures++)
                            launch {
                                delay(delayMs)
                                events.send(SeriesEvent.OlderUnblocked)
                            }
                        }
                    }
                }
                SeriesEvent.OlderUnblocked -> olderBlocked = false
            }
            if (refreshedOnce && !refreshing && autoOlder < dayPages) {
                val before = buffer.missingDayReferenceBeforeMs(interval)
                if (before != null && before != autoBefore) {
                    val wasLoading = loadingOlder
                    loadOlder(before)
                    if (!wasLoading && loadingOlder) {
                        autoOlder++
                        autoBefore = before
                    }
                }
            }
            send(
                SeriesState(
                    candles = buffer.snapshot(),
                    revision = buffer.revision,
                    loading = buffer.isEmpty && (refreshing || !historyLoaded),
                    offline = disconnected || refreshFailed || sourceFailed || olderFailures > 0,
                    loadingOlder = loadingOlder,
                    // While blocked, the chart must not ask again; it asks once the block is lifted.
                    hasMore = hasMore && !olderBlocked,
                ),
            )
        }
    }.conflate()
}

/** 2 s, 4 s, 8 s ... up to a minute. */
private fun backoffMs(attempt: Long): Long = (2_000L shl attempt.coerceAtMost(5).toInt()).coerceAtMost(60_000L)

private fun backoffMs(attempt: Int): Long = backoffMs(attempt.toLong())

/** How often trades reach the chart: often enough to look live, rarely enough for nine charts on an old tablet. */
private const val TRADES_EVERY_MS = 100L

/** Long enough for the first connect and for one quick reconnect, so neither flashes "offline". */
private const val OFFLINE_AFTER_MS = 3_000L

/** One page before the newest one is enough for a day of 1m candles; the rest is slack for holes. */
private const val DAY_PAGES = 3

/** The 24 h change of [candles] by the app's one rule ([dayChangePercent]): null across a hole or under a day. */
internal fun changePercent(candles: List<ChartCandle>, intervalMs: Long): Double? =
    dayChangePercent(candles.size, intervalMs, { candles[it].timeMs }, { candles[it].close })
