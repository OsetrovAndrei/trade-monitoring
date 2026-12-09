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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.util.concurrent.atomic.AtomicBoolean

enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * The app's one WebSocket to the market service (contract v1).
 *
 * - The address and access token come from the settings store; changing either reconnects.
 * - Subscriptions are remembered here: after a reconnect everything is subscribed again, so callers subscribe
 *   once and never think about the connection. Timeframes apply to every subscribed symbol (contract v1).
 * - A dropped connection is retried with [Backoff]; the delay restarts once a connection opened.
 * - A ping goes out every [pingIntervalMs]. A connection that sent nothing back for a whole interval is closed
 *   and reconnected, so a half-open socket does not stay "connected" forever.
 *
 * Call [start] when the UI is visible and [stop] when it is not (the connection and the retries stop with it).
 */
class MarketSocket(
    private val transport: SocketTransport,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val backoff: Backoff = Backoff(),
    private val pingIntervalMs: Long = 25_000,
) {
    private val lock = Any()
    private val symbols = linkedSetOf<Symbol>()
    private val timeframes = linkedSetOf<Timeframe>()
    private var connection: SocketConnection? = null

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state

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
            if (job?.isActive == true) return
            job = scope.launch {
                settings.settings
                    .map { it.serverUrl to it.accessToken }
                    .distinctUntilChanged()
                    .collectLatest { (serverUrl, token) -> connectLoop(serverUrl, token) }
            }
        }
    }

    fun stop() {
        val running = synchronized(lock) { job.also { job = null } }
        running?.cancel()
        _state.value = ConnectionState.DISCONNECTED
    }

    fun subscribe(symbols: Collection<Symbol>, timeframes: Collection<Timeframe> = emptyList()) {
        val added = synchronized(lock) {
            val newSymbols = symbols.filter { this.symbols.add(it) }
            val newTimeframes = timeframes.filter { this.timeframes.add(it) }
            newSymbols to newTimeframes
        }
        if (added.first.isNotEmpty() || added.second.isNotEmpty()) {
            send(ClientMessage.Subscribe(added.first, added.second))
        }
    }

    fun unsubscribe(symbols: Collection<Symbol>, timeframes: Collection<Timeframe> = emptyList()) {
        val removed = synchronized(lock) {
            val oldSymbols = symbols.filter { this.symbols.remove(it) }
            val oldTimeframes = timeframes.filter { this.timeframes.remove(it) }
            oldSymbols to oldTimeframes
        }
        if (removed.first.isNotEmpty() || removed.second.isNotEmpty()) {
            send(ClientMessage.Unsubscribe(removed.first, removed.second))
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
        try {
            while (isActive) {
                _state.value = ConnectionState.CONNECTING
                val opened = runConnection(url, headers)
                if (opened) attempt = 0
                _state.value = ConnectionState.DISCONNECTED
                delay(backoff.delayMs(attempt++))
            }
        } finally {
            synchronized(lock) { connection = null }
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
                if (message != null) messages.tryEmit(message)
            }

            override fun onClosed(cause: Throwable?) {
                closed.complete(Unit)
            }
        }

        val conn = transport.connect(url, headers, listener)
        try {
            val ready = awaitFirst(opened, closed)
            if (!ready) return@coroutineScope false

            synchronized(lock) { connection = conn }
            _state.value = ConnectionState.CONNECTED
            resubscribe()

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
            conn.close()
        }
    }

    private suspend fun awaitFirst(opened: CompletableDeferred<Unit>, closed: CompletableDeferred<Unit>): Boolean =
        coroutineScope {
            val winner = CompletableDeferred<Boolean>()
            val a = launch { opened.await(); winner.complete(true) }
            val b = launch { closed.await(); winner.complete(false) }
            winner.await().also { a.cancel(); b.cancel() }
        }

    private fun resubscribe() {
        val (s, t) = synchronized(lock) { symbols.toList() to timeframes.toList() }
        if (s.isNotEmpty() || t.isNotEmpty()) send(ClientMessage.Subscribe(s, t))
    }
}
