package app.trademonitoring.core.network

import app.trademonitoring.contract.ClientMessage
import app.trademonitoring.contract.ContractFixtures
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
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
}
