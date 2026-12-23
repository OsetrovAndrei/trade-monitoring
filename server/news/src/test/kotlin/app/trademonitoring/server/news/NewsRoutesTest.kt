package app.trademonitoring.server.news

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.contract.NewsItem
import app.trademonitoring.core.model.ContentOrigin
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class QueryStore(private val items: List<NewsItem>) : NewsStore {
    lateinit var query: NewsQuery
    override fun add(news: List<StoredNews>) = 0
    override fun page(query: NewsQuery) = items.also { this.query = query }
    override fun deleteOlderThan(timeMs: Long) = 0
}

class NewsRoutesTest {
    private fun item(at: Long) = NewsItem("$at", "t", url = "https://example.com", source = "s", language = "en", publishedAtMs = at, origin = ContentOrigin.GLOBAL)

    private fun withRoutes(store: NewsStore, block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application {
            install(ContentNegotiation) { json(ContractJson) }
            routing { newsRoutes(store) }
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.feed(query: String) =
        ContractJson.decodeFromString<NewsFeedResponse>(client.get("/v1/news$query").bodyAsText())

    @Test
    fun `russian content is excluded unless asked for`() {
        val store = QueryStore(listOf(item(2)))
        withRoutes(store) {
            assertNull(feed("").nextBeforeMs)
            assertEquals(setOf(ContentOrigin.RU), store.query.excludedOrigins)
            feed("?showRussianContent=true")
            assertEquals(emptySet(), store.query.excludedOrigins)
        }
    }

    @Test
    fun `filters and paging are passed on`() {
        val store = QueryStore(listOf(item(5), item(4)))
        withRoutes(store) {
            val response = feed("?symbols=BYBIT:AAPLXUSDT,BINANCE:BTCUSDT&sources=Decrypt&languages=RU&beforeMs=9&limit=2")

            assertEquals(4, response.nextBeforeMs)
            assertEquals(NewsQuery(setOf("AAPL", "BTC"), listOf("Decrypt"), listOf("ru"), setOf(ContentOrigin.RU), 9, 2), store.query)
        }
    }

    @Test
    fun `bad parameters answer 400`() = withRoutes(QueryStore(emptyList())) {
        listOf("?symbols=btc", "?limit=0", "?limit=1000", "?beforeMs=x", "?beforeMs=9223372036854775807").forEach {
            assertEquals(HttpStatusCode.BadRequest, client.get("/v1/news$it").status, it)
        }
    }
}
