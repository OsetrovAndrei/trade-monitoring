package app.trademonitoring.core.network

import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractFixtures
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ServerMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MarketSocketTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private val eth = Symbol("BYBIT:ETHUSDT")

    private fun decode(text: String) = ContractJson.decodeFromString(ClientMessage.serializer(), text)

    private fun TestScope.socket(
        transport: FakeTransport,
        settings: FakeSettingsRepository = FakeSettingsRepository(AppSettings(serverUrl = "https://tm.example.com", accessToken = "tok")),
    ) = MarketSocket(transport, settings, backgroundScope, Backoff(jitter = 0.0), pingIntervalMs = 10_000)

    @Test
    fun `connects to the websocket path with the token and subscribes after it opens`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.subscribe(listOf(btc), listOf(Timeframe.M1))
        socket.start()
        runCurrent()

        val attempt = transport.attempts.single()
        assertEquals("wss://tm.example.com/market/ws/v1/market", attempt.url)
        assertEquals(mapOf("Authorization" to "Bearer tok"), attempt.headers)
        assertEquals(ConnectionState.CONNECTING, socket.state.value)

        attempt.listener.onOpen()
        runCurrent()
        assertEquals(ConnectionState.CONNECTED, socket.state.value)
        assertEquals(ClientMessage.Subscribe(listOf(btc), listOf(Timeframe.M1)), decode(attempt.sent.single()))
    }

    @Test
    fun `an address or token the transport refuses is a failed connection, not a crash`() = runTest {
        var attempts = 0
        val refusing = object : SocketTransport {
            override fun connect(url: String, headers: Map<String, String>, listener: SocketListener): SocketConnection {
                attempts++
                throw IllegalArgumentException("Unexpected char in header value")
            }
        }
        val socket = MarketSocket(refusing, FakeSettingsRepository(), backgroundScope, Backoff(jitter = 0.0), pingIntervalMs = 10_000)
        socket.start()
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()

        assertEquals(2, attempts)
        assertEquals(ConnectionState.DISCONNECTED, socket.state.value)
    }

    @Test
    fun `later subscriptions and unsubscriptions are sent as they happen`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.start()
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()
        assertTrue(attempt.sent.isEmpty())

        socket.subscribe(listOf(btc, eth))
        socket.subscribe(listOf(btc)) // already subscribed, nothing to send
        socket.unsubscribe(listOf(eth))
        assertEquals(
            listOf(ClientMessage.Subscribe(listOf(btc, eth)), ClientMessage.Unsubscribe(listOf(eth))),
            attempt.sent.map(::decode),
        )
    }

    @Test
    fun `reconnects with backoff and subscribes again`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.subscribe(listOf(btc), listOf(Timeframe.H1))
        socket.start()
        runCurrent()
        transport.attempts[0].listener.onOpen()
        runCurrent()

        transport.attempts[0].listener.onClosed(RuntimeException("reset"))
        runCurrent()
        assertEquals(ConnectionState.DISCONNECTED, socket.state.value)
        assertEquals(1, transport.attempts.size)

        advanceTimeBy(1_001) // first backoff step: 1 s
        runCurrent()
        assertEquals(2, transport.attempts.size)
        transport.attempts[1].listener.onOpen()
        runCurrent()
        assertEquals(ClientMessage.Subscribe(listOf(btc), listOf(Timeframe.H1)), decode(transport.attempts[1].sent.single()))
    }

    @Test
    fun `failed attempts back off longer until one opens`() = runTest {
        val transport = FakeTransport()
        socket(transport).start()
        runCurrent()
        transport.attempts[0].listener.onClosed(RuntimeException("refused"))
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, transport.attempts.size)
        transport.attempts[1].listener.onClosed(RuntimeException("refused"))
        advanceTimeBy(1_500)
        runCurrent()
        assertEquals(2, transport.attempts.size) // second step is 2 s
        advanceTimeBy(600)
        runCurrent()
        assertEquals(3, transport.attempts.size)
    }

    @Test
    fun `a silent connection is closed and reconnected`() = runTest {
        val transport = FakeTransport()
        socket(transport).start()
        runCurrent()
        val first = transport.attempts[0]
        first.listener.onOpen()
        runCurrent()

        advanceTimeBy(10_001) // first ping goes out
        assertEquals(listOf(ClientMessage.Ping), first.sent.map(::decode))
        advanceTimeBy(10_000) // nothing came back for a whole interval
        runCurrent()
        assertTrue(first.closed)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, transport.attempts.size)
    }

    @Test
    fun `a connection that answers stays open`() = runTest {
        val transport = FakeTransport()
        socket(transport).start()
        runCurrent()
        val first = transport.attempts[0]
        first.listener.onOpen()
        runCurrent()
        repeat(3) {
            advanceTimeBy(10_000)
            runCurrent()
            first.listener.onMessage(ContractFixtures.load("ws/pong"))
        }
        assertTrue(!first.closed)
        assertEquals(1, transport.attempts.size)
    }

    @Test
    fun `changing the server address reconnects there`() = runTest {
        val transport = FakeTransport()
        val settings = FakeSettingsRepository(AppSettings(serverUrl = "http://one.test"))
        socket(transport, settings).start()
        runCurrent()
        assertEquals("ws://one.test/market/ws/v1/market", transport.attempts[0].url)

        settings.setServerUrl("https://two.test")
        runCurrent()
        assertTrue(transport.attempts[0].closed)
        assertEquals("wss://two.test/market/ws/v1/market", transport.attempts[1].url)
    }

    @Test
    fun `ticks from the server reach collectors`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.start()
        runCurrent()
        transport.attempts[0].listener.onOpen()
        runCurrent()

        val tick = async { socket.ticks.first() }
        runCurrent()
        transport.attempts[0].listener.onMessage(ContractFixtures.load("ws/tick"))
        assertEquals("BINANCE:BTCUSDT", tick.await().symbol.value)
    }

    private fun candleMessage(symbol: Symbol, timeframe: Timeframe, openTimeMs: Long) = ContractJson.encodeToString(
        ServerMessage.serializer(),
        ServerMessage.CandleUpdate(Candle(symbol, timeframe, openTimeMs, 1.0, 2.0, 0.5, 1.5, 3.0, closed = false)),
    )

    @Test
    fun `subscriptions are counted, so a symbol stays subscribed while anyone holds it`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.start()
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()

        socket.subscribe(listOf(btc), listOf(Timeframe.M1))
        socket.subscribe(listOf(btc), listOf(Timeframe.M1))
        socket.unsubscribe(listOf(btc), listOf(Timeframe.M1)) // one hold left: nothing to send
        socket.unsubscribe(listOf(btc), listOf(Timeframe.M1))
        socket.unsubscribe(listOf(btc)) // nobody holds it any more: ignored
        assertEquals(
            listOf(
                ClientMessage.Subscribe(listOf(btc), listOf(Timeframe.M1)),
                ClientMessage.Unsubscribe(listOf(btc), listOf(Timeframe.M1)),
            ),
            attempt.sent.map(::decode),
        )
    }

    @Test
    fun `collecting candle updates connects, subscribes and gets only that series`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        val received = mutableListOf<Candle>()
        val job = launch { socket.candleUpdates(btc, Timeframe.M1).collect { received += it } }
        runCurrent()

        val attempt = transport.attempts.single() // collecting started the connection, no start() needed
        attempt.listener.onOpen()
        runCurrent()
        assertEquals(ClientMessage.Subscribe(listOf(btc), listOf(Timeframe.M1)), decode(attempt.sent.single()))

        attempt.listener.onMessage(candleMessage(btc, Timeframe.M1, 60_000))
        attempt.listener.onMessage(candleMessage(btc, Timeframe.H1, 0)) // other timeframe
        attempt.listener.onMessage(candleMessage(eth, Timeframe.M1, 60_000)) // other symbol
        attempt.listener.onMessage(ContractFixtures.load("ws/tick"))
        runCurrent()
        assertEquals(listOf(60_000L), received.map { it.openTimeMs })

        job.cancel()
        runCurrent()
        assertEquals(ClientMessage.Unsubscribe(listOf(btc), listOf(Timeframe.M1)), decode(attempt.sent.last()))
        assertTrue(attempt.closed) // the last collector left, so the connection stops
        assertEquals(ConnectionState.DISCONNECTED, socket.state.value)
    }

    @Test
    fun `two collectors of one symbol share the subscription`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        val first = launch { socket.candleUpdates(btc, Timeframe.M1).collect {} }
        val second = launch { socket.candleUpdates(btc, Timeframe.M1).collect {} }
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()
        assertEquals(1, attempt.sent.size) // one Subscribe on (re)connect for both

        first.cancel()
        runCurrent()
        assertEquals(1, attempt.sent.size) // the other one still holds btc and 1m
        assertFalse(attempt.closed)

        second.cancel()
        runCurrent()
        assertEquals(ClientMessage.Unsubscribe(listOf(btc), listOf(Timeframe.M1)), decode(attempt.sent.last()))
        assertTrue(attempt.closed)
    }

    @Test
    fun `a connection started by start keeps running after the last collector leaves`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.start()
        val job = launch { socket.tickUpdates(listOf(btc)).collect {} }
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()

        job.cancel()
        runCurrent()
        assertFalse(attempt.closed)
        assertEquals(ConnectionState.CONNECTED, socket.state.value)

        socket.stop()
        runCurrent()
        assertTrue(attempt.closed)
    }

    @Test
    fun `stop leaves the connection to the collectors that still need it`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        socket.start()
        val job = launch { socket.tickUpdates(listOf(btc)).collect {} }
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()

        socket.stop()
        runCurrent()
        assertFalse(attempt.closed)
        job.cancel()
        runCurrent()
        assertTrue(attempt.closed)
    }

    @Test
    fun `tick updates are filtered by symbol`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        val ticks = async { socket.tickUpdates(listOf(btc)).first() }
        runCurrent()
        transport.attempts.single().listener.onOpen()
        runCurrent()
        transport.attempts.single().listener.onMessage(ContractFixtures.load("ws/tick"))
        assertEquals(btc, ticks.await().symbol)
    }

    /** The server sends the forming candle on subscribe only, and a second collector of a series subscribes nothing. */
    @Test
    fun `a second collector of a series starts with its forming candle`() = runTest {
        val transport = FakeTransport()
        val socket = socket(transport)
        val first = backgroundScope.launch { socket.candleUpdates(btc, Timeframe.H1).collect {} }
        runCurrent()
        val attempt = transport.attempts.single()
        attempt.listener.onOpen()
        runCurrent()
        attempt.listener.onMessage(candleMessage(btc, Timeframe.H1, 3_600_000))

        val received = mutableListOf<Candle>()
        val second = backgroundScope.launch { socket.candleUpdates(btc, Timeframe.H1).collect { received += it } }
        runCurrent()
        assertEquals(listOf(3_600_000L), received.map { it.openTimeMs })

        // Nobody holds the series any more: what is remembered would be old by the next subscription.
        val keepsConnection = backgroundScope.launch { socket.tickUpdates(listOf(eth)).collect {} }
        first.cancel()
        second.cancel()
        runCurrent()
        val later = mutableListOf<Candle>()
        backgroundScope.launch { socket.candleUpdates(btc, Timeframe.H1).collect { later += it } }
        runCurrent()
        assertTrue(later.isEmpty())
        keepsConnection.cancel()
    }
}
