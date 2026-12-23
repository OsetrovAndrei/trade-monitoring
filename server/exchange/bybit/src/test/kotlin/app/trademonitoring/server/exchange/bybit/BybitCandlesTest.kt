package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.core.model.Timeframe
import io.ktor.http.ContentType
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BybitCandlesTest {
    private val hour = 3_600_000L
    private fun row(open: Long) = """["$open","10.0","12.0","9.5","11.0","3.5","38.5"]"""

    @Test
    fun `maps parameters and returns only closed candles oldest first`() = testApplication {
        var query: Map<String, String> = emptyMap()
        application {
            routing {
                get("/v5/market/kline") {
                    query = call.request.queryParameters.entries().associate { it.key to it.value.first() }
                    // Bybit answers newest first; hour 5 is still open at "now" = hour 5 + 1 min.
                    call.respondText("""{"retCode":0,"retMsg":"OK","result":{"category":"spot","symbol":"AAPLXUSDT","list":[${row(5 * hour)},${row(4 * hour)},${row(3 * hour)}]}}""", ContentType.Application.Json)
                }
            }
        }
        val adapter = BybitAdapter(createClient { }, restUrl = "http://localhost", clock = { 5 * hour + 60_000 })

        val candles = adapter.candles("aaplxusdt", Timeframe.H1, 3 * hour, 6 * hour, 100)

        assertEquals(listOf(3 * hour, 4 * hour), candles.map { it.openTimeMs })
        assertEquals("BYBIT:AAPLXUSDT", candles.first().symbol.value)
        assertEquals(
            mapOf("category" to "spot", "symbol" to "AAPLXUSDT", "interval" to "60", "start" to "${3 * hour}", "end" to "${6 * hour - 1}", "limit" to "100"),
            query,
        )
    }

    @Test
    fun `a range longer than the limit is asked from its newest part`() = testApplication {
        val starts = mutableListOf<String?>()
        application {
            routing {
                get("/v5/market/kline") {
                    starts += call.request.queryParameters["start"]
                    call.respondText("""{"retCode":0,"retMsg":"OK","result":{"list":[]}}""", ContentType.Application.Json)
                }
            }
        }
        val adapter = BybitAdapter(createClient { }, restUrl = "http://localhost", clock = { 1_000 * hour })

        adapter.candles("aaplxusdt", Timeframe.H1, 0, 500 * hour, 100) // a hole
        adapter.candles("aaplxusdt", Timeframe.H1, 10 * hour, null, 100) // a history that lags behind

        assertEquals(listOf<String?>("${400 * hour}", "${900 * hour}"), starts)
    }

    @Test
    fun `intervals follow Bybit names`() {
        assertEquals(listOf("1", "5", "15", "60", "240", "D"), Timeframe.entries.map { BybitMessages.interval(it) })
    }

    @Test
    fun `a non-zero retCode throws`() = testApplication {
        application { routing { get("/v5/market/kline") { call.respondText("""{"retCode":10001,"retMsg":"Invalid symbol","result":{}}""", ContentType.Application.Json) } } }
        val adapter = BybitAdapter(createClient { }, restUrl = "http://localhost")
        assertFailsWith<IllegalStateException> { runTest { adapter.candles("NOPE", Timeframe.M1, null, null, 10) } }
    }
}
