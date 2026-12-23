package app.trademonitoring.server.market

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.ExchangeFeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private val log = LoggerFactory.getLogger("OnDemandStreams")

/** Max tickers of one exchange streamed because a client asked, on top of the configured ones. */
const val MAX_ON_DEMAND_PER_EXCHANGE = 100

/**
 * Streams the trades of the symbols clients are subscribed to, when the exchange's configured feed does not have them.
 * Each such ticker gets its own stream, so starting or stopping one does not interrupt the others. It keeps running
 * for [linger] after the last client left (switching slots back and forth is common), then stops.
 *
 * @param onStart called when a ticker starts streaming.
 * @param onStop called when it stops, after its last trade was published.
 */
class OnDemandStreams(
    private val scope: CoroutineScope,
    feeds: List<ExchangeFeed>,
    private val publish: suspend (Tick) -> Unit,
    private val onStart: suspend (ExchangeAdapter, Symbol) -> Unit = { _, _ -> },
    private val onStop: (Symbol) -> Unit = {},
    private val linger: Duration = 10.minutes,
    private val maxPerExchange: Int = MAX_ON_DEMAND_PER_EXCHANGE,
) {
    private class Watched(var clients: Int, var stream: Job? = null, var stopping: Job? = null)

    private val feeds = feeds.associateBy { it.adapter.exchange }
    private val watched = HashMap<Symbol, Watched>()

    /** One client started watching each of [symbols]. */
    @Synchronized
    fun acquire(symbols: Collection<Symbol>) {
        for (symbol in symbols) {
            val feed = feeds[symbol.exchange] ?: continue
            if (!feed.adapter.onDemand || symbol.ticker in feed.tickers) continue
            val entry = watched.getOrPut(symbol) { Watched(0) }
            entry.clients++
            entry.stopping?.cancel()
            entry.stopping = null
            if (entry.stream == null) start(feed.adapter, symbol, entry)
        }
    }

    /** One client stopped watching each of [symbols]. */
    @Synchronized
    fun release(symbols: Collection<Symbol>) {
        for (symbol in symbols) {
            val entry = watched[symbol] ?: continue
            if (--entry.clients > 0) continue
            if (entry.stream == null) {
                watched.remove(symbol)
            } else {
                entry.stopping = scope.launch {
                    delay(linger)
                    stop(symbol)
                }
            }
        }
    }

    private fun start(adapter: ExchangeAdapter, symbol: Symbol, entry: Watched) {
        fun running() = watched.count { it.key.exchange == symbol.exchange && it.value.stream != null }
        if (running() >= maxPerExchange) {
            // Make room by dropping a stream nobody watches any more.
            watched.entries.firstOrNull { it.key.exchange == symbol.exchange && it.value.clients == 0 }?.let { stop(it.key) }
        }
        if (running() >= maxPerExchange) {
            log.warn("{}: already {} streams on demand, {} stays without live data", symbol.exchange, maxPerExchange, symbol.ticker)
            return
        }
        log.info("{}: streaming on demand", symbol)
        entry.stream = scope.launch {
            launch {
                try {
                    onStart(adapter, symbol)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.warn("{}: could not prepare the stream: {}", symbol, e.message)
                }
            }
            adapter.trades(listOf(symbol.ticker)).collect { publish(it) }
        }
    }

    @Synchronized
    private fun stop(symbol: Symbol) {
        val entry = watched[symbol] ?: return
        if (entry.clients > 0) return
        watched.remove(symbol)
        val stream = entry.stream ?: return
        log.info("{}: nobody watches, stream stopped", symbol)
        stream.invokeOnCompletion { onStop(symbol) }
        stream.cancel()
    }
}
