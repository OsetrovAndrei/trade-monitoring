package app.trademonitoring.server.exchange.replay

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamStatusRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * The test exchange: plays generated or recorded trades through the normal pipeline, so the services and the app
 * run with no network. Trade times start at [clock] when the stream starts (a candle publisher closes candles by
 * wall time, so the past would be dropped as late) and run [timeScale] times faster than the pauses between trades.
 *
 * - Generated: one round of trades per [intervalMs] of wall time, [stepMs] of trade time per round.
 * - Recorded: the trades' own spacing divided by [timeScale], the recording repeats after its last trade.
 */
class ReplayAdapter(
    private val recording: List<RecordedTrade>? = null,
    private val seed: Long = 42,
    private val intervalMs: Long = 250,
    private val stepMs: Long = 1_000,
    private val timeScale: Double = 1.0,
    private val clock: () -> Long = System::currentTimeMillis,
) : ExchangeAdapter {
    override val exchange = "REPLAY"
    override val status = StreamStatusRegistry()

    override fun trades(tickers: Collection<String>): Flow<Tick> = flow {
        val wanted = tickers.toSet()
        if (wanted.isEmpty()) return@flow
        if (recording == null) {
            for (tick in generatedTrades(exchange, tickers.toList(), seed, clock(), stepMs)) {
                emit(tick)
                // One pause per round, not per trade.
                if (tick.symbol.ticker == tickers.last()) delay(intervalMs)
            }
        } else {
            val trades = recording.filter { it.ticker in wanted }
            if (trades.isEmpty()) return@flow
            val loopMs = (trades.last().offsetMs + 1_000).coerceAtLeast(1)
            var base = clock()
            while (true) {
                var previous = 0L
                for (t in trades) {
                    val wait = ((t.offsetMs - previous) / timeScale).toLong()
                    if (wait > 0) delay(wait)
                    previous = t.offsetMs
                    emit(Tick(Symbol.of(exchange, t.ticker), t.price, t.size, base + t.offsetMs))
                }
                base += loopMs
            }
        }
    }
}
