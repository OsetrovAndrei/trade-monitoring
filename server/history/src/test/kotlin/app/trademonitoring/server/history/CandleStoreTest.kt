package app.trademonitoring.server.history

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.Subjects
import app.trademonitoring.server.platform.TestDatabase
import app.trademonitoring.server.platform.createDataSource
import app.trademonitoring.server.platform.migrate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals

class CandleStoreTest {
    private val btc = Symbol("BINANCE:BTCUSDT")
    private fun candle(i: Int, close: Double = 10.0 + i, closed: Boolean = true, symbol: Symbol = btc) =
        Candle(symbol, Timeframe.M1, i * 60_000L, 10.0, 12.0, 9.0, close, 1.5, closed)

    private fun withStore(block: (JdbcCandleStore) -> Unit) {
        val config = TestDatabase.newConfig("history")
        createDataSource(config).use { ds ->
            migrate(ds, config.schema, MIGRATIONS, "history")
            block(JdbcCandleStore(ds))
        }
    }

    @Test
    fun `pages go newest first by beforeMs and come back oldest first`() = withStore { store ->
        store.upsert((0 until 10).map { candle(it) })
        assertEquals(listOf(7, 8, 9), store.page(btc, Timeframe.M1, null, 3).map { (it.openTimeMs / 60_000).toInt() })
        assertEquals(listOf(4, 5, 6), store.page(btc, Timeframe.M1, 7 * 60_000L, 3).map { (it.openTimeMs / 60_000).toInt() })
        assertEquals(emptyList(), store.page(btc, Timeframe.M1, 0, 3))
        assertEquals(emptyList(), store.page(Symbol("BYBIT:BTCUSDT"), Timeframe.M1, null, 3))
        assertEquals(emptyList(), store.page(btc, Timeframe.H1, null, 3))
    }

    @Test
    fun `a repeated candle is stored once and open candles are ignored`() = withStore { store ->
        store.upsert(listOf(candle(1), candle(2, closed = false)))
        store.upsert(listOf(candle(1, close = 99.0)))
        val all = store.page(btc, Timeframe.M1, null, 10)
        assertEquals(1, all.size)
        assertEquals(99.0, all.single().close)
    }

    @Test
    fun `recorder stores closed candles from the bus`() = withStore { store ->
        val bus = InMemoryEventBus()
        runBlocking {
            val job = startCandleRecorder(bus, store)
            delay(200)
            for (k in listOf(candle(3), candle(4, closed = false))) {
                bus.publish(Subjects.candle("BINANCE", "BTCUSDT", "1m"), ContractJson.encodeToString(Candle.serializer(), k).encodeToByteArray())
            }
            repeat(50) { if (store.page(btc, Timeframe.M1, null, 10).isEmpty()) delay(100) }
            job.cancel()
        }
        assertEquals(listOf(3L * 60_000), store.page(btc, Timeframe.M1, null, 10).map { it.openTimeMs })
    }
}
