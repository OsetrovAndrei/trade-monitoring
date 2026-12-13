package app.trademonitoring.core.testing

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.ConnectionState
import app.trademonitoring.core.network.LiveMarket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onSubscription

/**
 * [LiveMarket] driven by the test: [send] pushes a candle or a tick to the collectors of its series.
 * [candleCollectors] and [tickCollectors] count the flows being collected right now, e.g. to check that a screen
 * stops listening when it goes away.
 */
class FakeLiveMarket : LiveMarket {
    override val state = MutableStateFlow(ConnectionState.CONNECTED)

    private val candles = MutableSharedFlow<Candle>(extraBufferCapacity = 64)
    private val ticks = MutableSharedFlow<Tick>(extraBufferCapacity = 64)

    var candleCollectors = 0
        private set
    var tickCollectors = 0
        private set

    override fun candleUpdates(symbol: Symbol, timeframe: Timeframe): Flow<Candle> = candles
        .onSubscription { candleCollectors++ }
        .onCompletion { candleCollectors-- }
        .filter { it.symbol == symbol && it.timeframe == timeframe }

    override fun tickUpdates(symbols: Collection<Symbol>): Flow<Tick> {
        val wanted = symbols.toSet()
        return ticks
            .onSubscription { tickCollectors++ }
            .onCompletion { tickCollectors-- }
            .filter { it.symbol in wanted }
    }

    /** Delivers [candle] to the collectors of its series; returns false when the buffer is full. */
    fun send(candle: Candle): Boolean = candles.tryEmit(candle)

    fun send(tick: Tick): Boolean = ticks.tryEmit(tick)
}
