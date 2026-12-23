package app.trademonitoring.server.news

import app.trademonitoring.contract.NewsItem
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.server.platform.TestDatabase
import app.trademonitoring.server.platform.createDataSource
import app.trademonitoring.server.platform.migrate
import kotlin.test.Test
import kotlin.test.assertEquals

class NewsStoreTest {
    private fun news(id: String, at: Long, title: String = id, assets: Set<String> = emptySet(), origin: ContentOrigin = ContentOrigin.GLOBAL) = StoredNews(
        NewsItem(id, title, "s", "https://example.com/$id", "Feed", "en", at, assets.map(::symbolOf), listOf("US"), origin),
        assets,
        titleKey(title),
    )

    private fun withStore(block: (JdbcNewsStore) -> Unit) {
        val config = TestDatabase.newConfig("news")
        createDataSource(config).use { ds ->
            migrate(ds, config.schema, NEWS_MIGRATIONS, "news")
            block(JdbcNewsStore(ds))
        }
    }

    private fun JdbcNewsStore.ids(query: NewsQuery) = page(query).map { it.id }

    @Test
    fun `duplicates by link or title are added once`() = withStore { store ->
        assertEquals(1, store.add(listOf(news("a", 1_000, "Same story"))))
        assertEquals(0, store.add(listOf(news("a", 2_000, "Renamed"), news("b", 3_000, "Same story!"))))
    }

    @Test
    fun `pages are filtered, newest first and keep ties together`() = withStore { store ->
        val btc = news("btc", 3_000, assets = setOf("BTC"))
        store.add(listOf(news("old", 1_000), news("tie1", 2_000), news("tie2", 2_000), btc, news("ru", 4_000, origin = ContentOrigin.RU)))

        assertEquals(listOf("btc", "tie1", "tie2"), store.ids(NewsQuery(limit = 2)))
        assertEquals(listOf("old"), store.ids(NewsQuery(beforeMs = 2_000, limit = 2)))
        assertEquals(listOf("ru", "btc"), store.ids(NewsQuery(excludedOrigins = emptySet(), limit = 2)))
        assertEquals(btc.item, store.page(NewsQuery(assets = setOf("BTC"), limit = 5)).single())
        assertEquals(emptyList(), store.ids(NewsQuery(sources = listOf("Other"), limit = 5)))
        assertEquals(emptyList(), store.ids(NewsQuery(languages = listOf("uk"), limit = 5)))
        assertEquals(1, store.deleteOlderThan(2_000))
    }
}
