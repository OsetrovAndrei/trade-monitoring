package app.trademonitoring.server.exchange.binance

import app.trademonitoring.core.model.Timeframe
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BinanceCandlesTest {
    private val minute = 60_000L
    private fun row(open: Long) = """[$open,"10.0","12.0","9.5","11.0","3.5",${open + minute - 1},"38.5",10,"1.0","11.0","0"]"""

    @Test
    fun `maps parameters and returns only closed candles oldest first`() = testApplication {
        var query: Map<String, String> = emptyMap()
        application {
            routing {
                get("/api/v3/klines") {
                    query = call.request.queryParameters.entries().associate { it.key to it.value.first() }
                    // The newest candle (minute 5) is still open at "now" = minute 5 + 10 s.
                    call.respondText("[${row(3 * minute)},${row(4 * minute)},${row(5 * minute)}]", ContentType.Application.Json)
                }
            }
        }
        val adapter = BinanceAdapter(createClient { }, restUrl = "http://localhost", clock = { 5 * minute + 10_000 })

        val candles = adapter.candles("btcusdt", Timeframe.M1, 3 * minute, 6 * minute, 500)

        assertEquals(listOf(3 * minute, 4 * minute), candles.map { it.openTimeMs })
        assertEquals("BINANCE:BTCUSDT", candles.first().symbol.value)
        assertEquals(listOf(10.0, 12.0, 9.5, 11.0, 3.5), candles.first().let { listOf(it.open, it.high, it.low, it.close, it.volume) })
        assertEquals(true, candles.all { it.closed })
        assertEquals(mapOf("symbol" to "BTCUSDT", "interval" to "1m", "startTime" to "${3 * minute}", "endTime" to "${6 * minute - 1}", "limit" to "500"), query)
    }

    @Test
    fun `a range longer than the limit is asked from its newest part`() = testApplication {
        val starts = mutableListOf<String?>()
        application {
            routing {
                get("/api/v3/klines") {
                    starts += call.request.queryParameters["startTime"]
                    call.respondText("[]", ContentType.Application.Json)
                }
            }
        }
        val adapter = BinanceAdapter(createClient { }, restUrl = "http://localhost", clock = { 1_000 * minute })

        adapter.candles("btcusdt", Timeframe.M1, 0, 500 * minute, 100) // a hole
        adapter.candles("btcusdt", Timeframe.M1, 10 * minute, null, 100) // a history that lags behind

        assertEquals(listOf<String?>("${400 * minute}", "${900 * minute}"), starts)
    }

    @Test
    fun `an error response throws`() = testApplication {
        application { routing { get("/api/v3/klines") { call.respondText("""{"code":-1121,"msg":"Invalid symbol."}""", status = HttpStatusCode.BadRequest) } } }
        val adapter = BinanceAdapter(createClient { }, restUrl = "http://localhost")
        assertFailsWith<IllegalStateException> { runTest { adapter.candles("NOPE", Timeframe.M1, null, null, 10) } }
    }
}
