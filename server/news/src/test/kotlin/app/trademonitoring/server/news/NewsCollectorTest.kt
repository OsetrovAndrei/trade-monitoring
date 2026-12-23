package app.trademonitoring.server.news

import app.trademonitoring.contract.NewsItem
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

private class RecordingStore : NewsStore {
    val added = mutableListOf<StoredNews>()
    override fun add(news: List<StoredNews>): Int = news.size.also { added += news }
    override fun page(query: NewsQuery): List<NewsItem> = error("not used")
    override fun deleteOlderThan(timeMs: Long) = 0
}

private class FixedSource(private val articles: () -> List<Article>) : NewsSource {
    override val name = "Fixed"
    override val language = "en"
    override val origin = ContentOrigin.GLOBAL
    override val interval = 5.minutes
    override suspend fun fetch() = articles()
}

class NewsCollectorTest {
    private val now = 1_800_000_000_000

    @Test
    fun `articles are tagged, dated and stale ones dropped`() = runTest {
        val store = RecordingStore()
        val source = FixedSource {
            listOf(
                Article("Bitcoin up", null, "https://example.com/1", now + 60_000),
                Article("Old", null, "https://example.com/2", now - 40L * 24 * 3_600_000),
            )
        }
        NewsCollector(listOf(source), store) { now }.collect(source)

        val news = store.added.single()
        assertEquals(now, news.item.publishedAtMs)
        assertEquals(listOf(Symbol("BINANCE:BTCUSDT")), news.item.symbols)
        assertEquals(newsId("https://example.com/1"), news.item.id)
        assertEquals("bitcoin up", news.titleKey)
    }

    @Test
    fun `a failing source is swallowed`() = runTest {
        val store = RecordingStore()
        val source = FixedSource { error("down") }
        NewsCollector(listOf(source), store) { now }.collect(source)

        assertEquals(emptyList(), store.added)
    }
}
