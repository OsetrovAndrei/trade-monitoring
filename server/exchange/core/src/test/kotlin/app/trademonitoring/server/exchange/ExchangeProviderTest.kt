package app.trademonitoring.server.exchange

import io.ktor.client.HttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ExchangeProviderTest {
    private class Fake(override val name: String, override val enabledByDefault: Boolean = false) : ExchangeProvider {
        override fun create(http: HttpClient, env: Map<String, String>) = error("not used")
    }

    private val available = listOf(Fake("binance", true), Fake("bybit", true), Fake("kraken"))

    @Test
    fun `unset EXCHANGES selects the providers enabled by default`() {
        assertEquals(listOf("binance", "bybit"), selectProviders(null, available).map { it.name })
    }

    @Test
    fun `empty EXCHANGES selects none`() {
        assertTrue(selectProviders(emptySet(), available).isEmpty())
    }

    @Test
    fun `named exchanges are selected, including ones off by default`() {
        assertEquals(listOf("kraken"), selectProviders(setOf("kraken"), available).map { it.name })
    }

    @Test
    fun `unknown name fails and lists what is available`() {
        val e = assertFailsWith<IllegalArgumentException> { selectProviders(setOf("binance", "binanse"), available) }
        assertTrue("binanse" in e.message.orEmpty() && "Available: binance, bybit, kraken" in e.message.orEmpty())
    }

    @Test
    fun `a name registered twice fails`() {
        assertFailsWith<IllegalArgumentException> { selectProviders(null, available + Fake("bybit")) }
    }

    @Test
    fun `candles are not supported by default`() {
        val adapter = object : ExchangeAdapter {
            override val exchange = "FAKE"
            override val status = StreamStatusRegistry()
            override fun trades(tickers: Collection<String>) = kotlinx.coroutines.flow.emptyFlow<app.trademonitoring.contract.Tick>()
        }
        kotlinx.coroutines.test.runTest {
            assertFailsWith<CandlesNotSupportedException> { adapter.candles("X", app.trademonitoring.core.model.Timeframe.M1, null, null, 10) }
        }
    }
}
