package app.trademonitoring.core.network

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.ServerMessage
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.domain.settings.toWebSocketBase
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Live market data for features: collect a flow to receive its updates. Collectors share one connection and one
 * subscription per symbol and timeframe, and the connection runs only while something collects, so a screen that
 * collects with `WhileSubscribed` disconnects when it is not visible.
 */
interface LiveMarket {
    val state: StateFlow<ConnectionState>

    /**
     * Updates of one candle series (the forming candle about once a second, then its closed version). The current
     * forming candle comes first, when there is one.
     */
    fun candleUpdates(symbol: Symbol, timeframe: Timeframe): Flow<Candle>

    /** Price ticks of [symbols]. */
    fun tickUpdates(symbols: Collection<Symbol>): Flow<Tick>
}

/**
 * The app's one WebSocket to the market service (contract v1).
 *
 * - The address and access token come from the settings store; changing either reconnects.
 * - Subscriptions are remembered here: after a reconnect everything is subscribed again, so callers subscribe
 *   once and never think about the connection. Timeframes apply to every subscribed symbol (contract v1).
 * - Subscriptions are counted: a symbol or timeframe is subscribed on the server while at least one caller holds it,
 *   so two features that show the same symbol never unsubscribe each other. Each [subscribe] needs its own [unsubscribe].
 * - A dropped connection is retried with [Backoff]; the delay restarts once a connection opened.
 * - A ping goes out every [pingIntervalMs]. A connection that sent nothing back for a whole interval is closed
 *   and reconnected, so a half-open socket does not stay "connected" forever.
 *
 * The connection runs while [start] is in effect or while any flow of [LiveMarket] is collected; [stop] ends what
 * [start] began (the connection and the retries stop with it once nothing collects either).
 */
class MarketSocket(
    private val transport: SocketTransport,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val backoff: Backoff = Backoff(),
    private val pingIntervalMs: Long = 25_000,
) : LiveMarket {
    private val lock = Any()
    private val symbols = linkedMapOf<Symbol, Int>()
    private val timeframes = linkedMapOf<Timeframe, Int>()
    private var connection: SocketConnection? = null
    private var started = false // by start()
    private var streams = 0 // LiveMarket flows being collected

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val state: StateFlow<ConnectionState> = _state

    /**
     * The forming candle of every subscribed series. The server sends it only on subscribe, so a second collector of
     * the same series (the full-screen chart of a slot) gets it from here.
     */
    private val forming = ConcurrentHashMap<Pair<Symbol, Timeframe>, Candle>()

    private val messages = MutableSharedFlow<ServerMessage>(
        extraBufferCapacity = 512,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Everything the server sends, decoded. Slow collectors lose the oldest messages. */
    val incoming: SharedFlow<ServerMessage> = messages

    val ticks: Flow<Tick> = messages.filterIsInstance<ServerMessage.TickUpdate>().map { it.tick }
    val candles: Flow<Candle> = messages.filterIsInstance<ServerMessage.CandleUpdate>().map { it.candle }

    private var job: Job? = null

    fun start() {
        synchronized(lock) {
            started = true
            launchIfIdle()
        }
    }

    fun stop() {
        val running = synchronized(lock) {
            started = false
            if (streams > 0) null else takeJob()
        }
        running?.cancel()
    }

    override fun candleUpdates(symbol: Symbol, timeframe: Timeframe): Flow<Candle> =
        stream(listOf(symbol), listOf(timeframe), first = { forming[symbol to timeframe]?.let(ServerMessage::CandleUpdate) }) { message ->
            (message as? ServerMessage.CandleUpdate)?.candle?.takeIf { it.symbol == symbol && it.timeframe == timeframe }
        }

    override fun tickUpdates(symbols: Collection<Symbol>): Flow<Tick> {
        val wanted = symbols.toSet()
        return stream(wanted, emptyList()) { message ->
            (message as? ServerMessage.TickUpdate)?.tick?.takeIf { it.symbol in wanted }
        }
    }

    /**
     * Server messages picked by [pick], while collected: holds a subscription to [symbols] and [timeframes] and keeps
     * the connection running. The subscription starts once the collector listens, so no update in between is lost.
     * [first] is what the collector gets before them.
     */
    private fun <T : Any> stream(
        symbols: Collection<Symbol>,
        timeframes: Collection<Timeframe>,
        first: () -> ServerMessage? = { null },
        pick: (ServerMessage) -> T?,
    ): Flow<T> = flow {
        var holding = false
        try {
            messages
                .onSubscription {
                    acquire(symbols, timeframes)
                    holding = true
                    first()?.let { emit(it) }
                }
                .collect { message -> pick(message)?.let { emit(it) } }
        } finally {
            if (holding) release(symbols, timeframes)
        }
    }

    private fun acquire(symbols: Collection<Symbol>, timeframes: Collection<Timeframe>) {
        synchronized(lock) {
            streams++
            launchIfIdle()
        }
        subscribe(symbols, timeframes)
    }

    private fun release(symbols: Collection<Symbol>, timeframes: Collection<Timeframe>) {
        unsubscribe(symbols, timeframes)
        val running = synchronized(lock) {
            streams--
            if (streams > 0 || started) null else takeJob()
        }
        running?.cancel()
    }

    /**
     * Detaches the connection loop for the caller to cancel and reports DISCONNECTED. Call under [lock], so a loop
     * that an [acquire] starts right after never has its CONNECTING overwritten.
     */
    private fun takeJob(): Job? {
        _state.value = ConnectionState.DISCONNECTED
        return job.also { job = null }
    }

    /** Starts the connection loop unless it runs already. Call under [lock]. */
    private fun launchIfIdle() {
        if (job?.isActive == true) return
        job = scope.launch {
            settings.settings
                .map { it.serverUrl to it.accessToken }
                .distinctUntilChanged()
                .collectLatest { (serverUrl, token) -> connectLoop(serverUrl, token) }
        }
    }

    /**
     * Adds one hold on each of [symbols] and [timeframes]; the server hears only about the newly held ones.
     * Counting and sending happen under one lock, so a Subscribe and an Unsubscribe of the same symbol from two
     * threads reach the server in the order the counts changed (the transport only enqueues, so this never blocks).
     */
    fun subscribe(symbols: Collection<Symbol>, timeframes: Collection<Timeframe> = emptyList()) {
        synchronized(lock) {
            val newSymbols = symbols.distinct().filter { this.symbols.hold(it) }
            val newTimeframes = timeframes.distinct().filter { this.timeframes.hold(it) }
            if (newSymbols.isNotEmpty() || newTimeframes.isNotEmpty()) {
                send(ClientMessage.Subscribe(newSymbols, newTimeframes))
            }
        }
    }

    /** Drops one hold on each of [symbols] and [timeframes]; the server hears only about the ones nobody holds now. */
    fun unsubscribe(symbols: Collection<Symbol>, timeframes: Collection<Timeframe> = emptyList()) {
        synchronized(lock) {
            val oldSymbols = symbols.distinct().filter { this.symbols.drop(it) }
            val oldTimeframes = timeframes.distinct().filter { this.timeframes.drop(it) }
            if (oldSymbols.isNotEmpty() || oldTimeframes.isNotEmpty()) {
                forming.keys.removeAll { (symbol, timeframe) -> symbol in oldSymbols || timeframe in oldTimeframes }
                send(ClientMessage.Unsubscribe(oldSymbols, oldTimeframes))
            }
        }
    }

    /** Counts one more hold on [key]; true when it is the first. */
    private fun <K> MutableMap<K, Int>.hold(key: K): Boolean {
        val count = (this[key] ?: 0) + 1
        this[key] = count
        return count == 1
    }

    /** Counts one hold less on [key]; true when that was the last one. */
    private fun <K> MutableMap<K, Int>.drop(key: K): Boolean {
        val count = this[key] ?: return false
        return if (count <= 1) {
            remove(key)
            true
        } else {
            this[key] = count - 1
            false
        }
    }

    private fun send(message: ClientMessage): Boolean {
        val current = synchronized(lock) { connection } ?: return false
        return current.send(ContractJson.encodeToString(ClientMessage.serializer(), message))
    }

    private suspend fun connectLoop(serverUrl: String, token: String) = coroutineScope {
        val url = serverUrl.toWebSocketBase() + ApiPaths.MARKET + ApiPaths.WS_MARKET
        val headers = if (token.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $token")
        var attempt = 0
        // runConnection clears its own connection when it ends; clearing here could drop the connection of a newer loop.
        while (isActive) {
            _state.value = ConnectionState.CONNECTING
            val opened = runConnection(url, headers)
            if (opened) attempt = 0
            _state.value = ConnectionState.DISCONNECTED
            delay(backoff.delayMs(attempt++))
        }
    }

    /** One connection from connect to close. Returns whether it opened at all. */
    private suspend fun runConnection(url: String, headers: Map<String, String>): Boolean = coroutineScope {
        val opened = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val received = AtomicBoolean(true)

        val listener = object : SocketListener {
            override fun onOpen() {
                opened.complete(Unit)
            }

            override fun onMessage(text: String) {
                received.set(true)
                val message = runCatching { ContractJson.decodeFromString(ServerMessage.serializer(), text) }.getOrNull()
                if (message is ServerMessage.CandleUpdate) remember(message.candle)
                if (message != null) messages.tryEmit(message)
            }

            override fun onClosed(cause: Throwable?) {
                closed.complete(Unit)
            }
        }

        val conn = try {
            transport.connect(url, headers, listener)
        } catch (e: IllegalArgumentException) {
            // A saved address or token that cannot go into a request: a failed connection, not a crash.
            return@coroutineScope false
        }
        try {
            val ready = awaitFirst(opened, closed)
            if (!ready) return@coroutineScope false

            synchronized(lock) {
                // Under the lock with the resubscribe, so no subscribe or unsubscribe slips in between.
                connection = conn
                resubscribe()
            }
            _state.value = ConnectionState.CONNECTED

            val pinger = launch {
                while (true) {
                    delay(pingIntervalMs)
                    ensureActive()
                    if (!received.get()) {
                        conn.close()
                        closed.complete(Unit)
                        return@launch
                    }
                    received.set(false)
                    send(ClientMessage.Ping)
                }
            }
            closed.await()
            pinger.cancel()
            true
        } finally {
            synchronized(lock) { if (connection === conn) connection = null }
            forming.clear() // they get old from here; the next connection brings new ones
            conn.close()
        }
    }

    private fun remember(candle: Candle) {
        forming.compute(candle.symbol to candle.timeframe) { _, known ->
            when {
                known != null && candle.openTimeMs < known.openTimeMs -> known // the late close of an earlier candle
                candle.closed -> null
                else -> candle
            }
        }
    }

    private suspend fun awaitFirst(opened: CompletableDeferred<Unit>, closed: CompletableDeferred<Unit>): Boolean =
        coroutineScope {
            val winner = CompletableDeferred<Boolean>()
            val a = launch { opened.await(); winner.complete(true) }
            val b = launch { closed.await(); winner.complete(false) }
            winner.await().also { a.cancel(); b.cancel() }
        }

    /** Subscribes everything held to a new connection. Call under [lock]. */
    private fun resubscribe() {
        val s = symbols.keys.toList()
        val t = timeframes.keys.toList()
        if (s.isNotEmpty() || t.isNotEmpty()) send(ClientMessage.Subscribe(s, t))
    }
}
