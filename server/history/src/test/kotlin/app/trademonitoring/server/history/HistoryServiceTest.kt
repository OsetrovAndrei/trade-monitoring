package app.trademonitoring.server.history

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.BackfillReply
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val BTC = Symbol("BINANCE:BTCUSDT")
private val TF = Timeframe.M1
private fun k(minute: Long) = Candle(BTC, TF, minute * 60_000, 1.0, 2.0, 0.5, 1.5, 3.0, closed = true)
private fun List<Candle>.minutes() = map { it.openTimeMs / 60_000 }

private class FakeStore(initial: List<Candle> = emptyList()) : CandleStore {
    val data = initial.associateBy { it.openTimeMs }.toSortedMap()
    override fun upsert(candles: List<Candle>) { candles.filter { it.closed }.forEach { data[it.openTimeMs] = it } }
    override fun page(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int) =
        data.values.filter { beforeMs == null || it.openTimeMs < beforeMs }.takeLast(limit)
}

/** An exchange that has candles for minutes `[0, historyEnd)`, except the [closed] ones (the market was closed). */
private class FakeExchange(val historyEnd: Long, val oldest: Long = 0, val closed: Set<Long> = emptySet()) : BackfillClient {
    val calls = mutableListOf<Triple<Long?, Long?, Int>>()
    override suspend fun fetch(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): BackfillReply {
        calls += Triple(fromMs, toMs, limit)
        val all = (oldest until historyEnd).filter { it !in closed }.map { k(it) }
            .filter { (fromMs == null || it.openTimeMs >= fromMs) && (toMs == null || it.openTimeMs < toMs) }
        return BackfillReply("r", all.takeLast(limit))
    }
}

class HistoryServiceTest {
    private val now = 100 * 60_000L + 5_000 // minute 100 has just opened, so minute 99 is the last closed one

    @Test
    fun `a full page comes from the store without asking market`() = runTest {
        val exchange = FakeExchange(100)
        val svc = HistoryService(FakeStore((90L..99).map(::k)), exchange) { now }
        val page = svc.page(BTC, TF, null, 5)
        assertEquals(listOf(95L, 96, 97, 98, 99), page.candles.minutes())
        assertEquals(95L * 60_000, page.nextBeforeMs)
        assertEquals(0, exchange.calls.size)
    }

    @Test
    fun `an empty store is filled from market and the next page continues`() = runTest {
        val exchange = FakeExchange(100)
        val store = FakeStore()
        val svc = HistoryService(store, exchange) { now }
        val first = svc.page(BTC, TF, null, 10)
        assertEquals((90L..99).toList(), first.candles.minutes())
        assertEquals(90L * 60_000, first.nextBeforeMs)
        assertEquals(10, store.data.size)
        val second = svc.page(BTC, TF, first.nextBeforeMs, 10)
        assertEquals((80L..89).toList(), second.candles.minutes())
    }

    @Test
    fun `a store that lags behind gets the newest candles`() = runTest {
        val exchange = FakeExchange(100)
        val svc = HistoryService(FakeStore((90L..94).map(::k)), exchange) { now }
        val page = svc.page(BTC, TF, null, 5)
        assertEquals((95L..99).toList(), page.candles.minutes())
        assertEquals(95L * 60_000, exchange.calls.first().first) // from the candle after the newest stored
    }

    @Test
    fun `a hole inside the page is filled from market`() = runTest {
        // The recorder came back at minute 97 after being down since minute 80.
        val exchange = FakeExchange(100)
        val store = FakeStore(((70L..80) + (97L..99)).map(::k))
        val svc = HistoryService(store, exchange) { now }
        val page = svc.page(BTC, TF, null, 10)
        assertEquals((90L..99).toList(), page.candles.minutes())
        assertEquals(Triple(81L * 60_000, 97L * 60_000, 10), exchange.calls.first()) // the newest part of the hole
        // The next page finds the rest of the hole and fills it too.
        assertEquals((80L..89).toList(), svc.page(BTC, TF, page.nextBeforeMs, 10).candles.minutes())
    }

    @Test
    fun `a hole market cannot fill is asked once`() = runTest {
        val exchange = FakeExchange(100, closed = (91L..94).toSet())
        val svc = HistoryService(FakeStore(((85L..90) + (95L..99)).map(::k)), exchange) { now }
        assertEquals(((86L..90) + (95L..99)).toList(), svc.page(BTC, TF, null, 10).candles.minutes())
        val calls = exchange.calls.size
        svc.page(BTC, TF, null, 10)
        assertEquals(calls, exchange.calls.size)
    }

    @Test
    fun `the newest hole is found between neighbours`() {
        val candles = (listOf(1L, 2, 5, 6, 9)).map(::k)
        assertEquals(7L * 60_000 to 9L * 60_000, newestHole(candles, 60_000) { _, _ -> true })
        assertEquals(3L * 60_000 to 5L * 60_000, newestHole(candles, 60_000) { from, _ -> from != 7L * 60_000 })
        assertNull(newestHole((1L..5).map(::k), 60_000) { _, _ -> true })
    }

    @Test
    fun `the end of history is reported once and not asked again`() = runTest {
        val exchange = FakeExchange(100, oldest = 95)
        val svc = HistoryService(FakeStore(), exchange) { now }
        val page = svc.page(BTC, TF, null, 10)
        assertEquals((95L..99).toList(), page.candles.minutes())
        assertEquals(95L * 60_000, page.nextBeforeMs) // a short page is not proof of the end
        assertNull(svc.page(BTC, TF, 95L * 60_000, 10).nextBeforeMs)
        val calls = exchange.calls.size
        assertNull(svc.page(BTC, TF, 95L * 60_000, 10).nextBeforeMs)
        assertEquals(calls, exchange.calls.size)
    }

    @Test
    fun `a page one short because the forming candle was dropped still pages deeper`() = runTest {
        val exchange = object : BackfillClient {
            override suspend fun fetch(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): BackfillReply {
                val all = (0L until 100).map(::k).filter { toMs == null || it.openTimeMs < toMs }
                return BackfillReply("r", all.takeLast(if (toMs == null) limit - 1 else limit))
            }
        }
        val svc = HistoryService(FakeStore(), exchange) { now }
        val first = svc.page(BTC, TF, null, 10)
        assertEquals((91L..99).toList(), first.candles.minutes())
        val second = svc.page(BTC, TF, first.nextBeforeMs, 10)
        assertEquals((81L..90).toList(), second.candles.minutes())
    }

    @Test
    fun `a market that does not answer leaves the stored page and lets the client retry`() = runTest {
        val svc = HistoryService(FakeStore((97L..99).map(::k)), { _, _, _, _, _ -> null }) { now }
        val page = svc.page(BTC, TF, null, 10)
        assertEquals(listOf(97L, 98, 99), page.candles.minutes())
        assertEquals(97L * 60_000, page.nextBeforeMs)
    }

    @Test
    fun `endpoint follows contract v1`() = testApplication {
        val svc = HistoryService(FakeStore((90L..99).map(::k)), FakeExchange(100)) { now }
        application {
            installPlatform(ServiceConfig.fromEnv("core-api", 0, emptyMap()))
            routing { candleRoutes(svc) }
        }
        val ok = client.get("${ApiPaths.CANDLES}?symbol=BINANCE:BTCUSDT&timeframe=1m&limit=3")
        assertEquals(HttpStatusCode.OK, ok.status)
        val body = ContractJson.decodeFromString(CandleHistoryResponse.serializer(), ok.bodyAsText())
        assertEquals(listOf(97L, 98, 99), body.candles.minutes())
        assertEquals(97L * 60_000, body.nextBeforeMs)
        for (bad in listOf("symbol=nope&timeframe=1m", "symbol=BINANCE:BTCUSDT&timeframe=2m", "symbol=BINANCE:BTCUSDT&timeframe=1m&limit=0", "symbol=BINANCE:BTCUSDT&timeframe=1m&beforeMs=x")) {
            assertEquals(HttpStatusCode.BadRequest, client.get("${ApiPaths.CANDLES}?$bad").status, bad)
        }
    }
}
