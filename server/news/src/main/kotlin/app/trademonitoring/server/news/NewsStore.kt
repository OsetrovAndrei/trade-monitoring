package app.trademonitoring.server.news

import app.trademonitoring.contract.NewsItem
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import javax.sql.DataSource

/** A tagged item ready to store. [titleKey] recognises the same story republished under another link. */
data class StoredNews(val item: NewsItem, val assets: Set<String>, val titleKey: String)

/** Empty lists mean "no filter". [excludedOrigins] are never returned. */
data class NewsQuery(
    val assets: Set<String> = emptySet(),
    val sources: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val excludedOrigins: Set<ContentOrigin> = setOf(ContentOrigin.RU),
    val beforeMs: Long? = null,
    val limit: Int,
)

/** Implementations block: call them from `Dispatchers.IO`. */
interface NewsStore {
    /** Adds the items that are new (by id, and by title within two days). Returns how many were added. */
    fun add(news: List<StoredNews>): Int

    /**
     * Newest first. Returns up to [NewsQuery.limit] items, plus any others published at the same millisecond as the
     * last one, so that paging by `beforeMs` never skips an item.
     */
    fun page(query: NewsQuery): List<NewsItem>

    fun deleteOlderThan(timeMs: Long): Int
}

internal const val SAME_STORY_WINDOW_MS = 2 * 24 * 60 * 60 * 1_000L

/** [NewsStore] over the `workers.news` table. */
class JdbcNewsStore(private val dataSource: DataSource) : NewsStore {
    override fun add(news: List<StoredNews>): Int = dataSource.connection.use { c ->
        c.prepareStatement(INSERT).use { st ->
            news.count { (item, assets, titleKey) ->
                st.setString(1, item.id)
                st.setString(2, item.title)
                st.setString(3, item.summary)
                st.setString(4, item.url)
                st.setString(5, item.source)
                st.setString(6, item.language)
                st.setTimestamp(7, Timestamp(item.publishedAtMs))
                st.setArray(8, c.textArray(item.symbols.map { it.value }))
                st.setArray(9, c.textArray(assets))
                st.setArray(10, c.textArray(item.countries))
                st.setString(11, item.origin.name)
                st.setString(12, titleKey)
                st.setString(13, titleKey)
                st.setTimestamp(14, Timestamp(item.publishedAtMs - SAME_STORY_WINDOW_MS))
                st.setTimestamp(15, Timestamp(item.publishedAtMs + SAME_STORY_WINDOW_MS))
                st.executeUpdate() > 0
            }
        }
    }

    override fun page(query: NewsQuery): List<NewsItem> = dataSource.connection.use { c ->
        val where = mutableListOf("TRUE")
        val args = mutableListOf<Any>()
        fun filter(sql: String, values: Collection<String>) {
            if (values.isNotEmpty()) {
                where += sql
                args += c.textArray(values)
            }
        }
        filter("assets && ?", query.assets)
        filter("source = ANY(?)", query.sources)
        filter("language = ANY(?)", query.languages)
        filter("NOT origin = ANY(?)", query.excludedOrigins.map { it.name })
        query.beforeMs?.let {
            where += "published_at < ?"
            args += Timestamp(it)
        }
        val condition = where.joinToString(" AND ")
        // The oldest time on the page: everything down to it is returned, ties included.
        val sql = """
            SELECT * FROM news WHERE $condition AND published_at >= COALESCE(
                (SELECT min(published_at) FROM (SELECT published_at FROM news WHERE $condition ORDER BY published_at DESC LIMIT ?) page),
                'infinity')
            ORDER BY published_at DESC, id"""
        c.prepareStatement(sql).use { st ->
            (args + args + query.limit).forEachIndexed { i, value -> st.setObject(i + 1, value) }
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.toItem()) } }
        }
    }

    override fun deleteOlderThan(timeMs: Long): Int = dataSource.connection.use { c ->
        c.prepareStatement("DELETE FROM news WHERE published_at < ?").use { st ->
            st.setTimestamp(1, Timestamp(timeMs))
            st.executeUpdate()
        }
    }

    private fun Connection.textArray(values: Collection<String>) = createArrayOf("text", values.toTypedArray())

    private fun ResultSet.strings(column: String): List<String> = (getArray(column).array as Array<*>).map { it as String }

    private fun ResultSet.toItem() = NewsItem(
        id = getString("id"),
        title = getString("title"),
        summary = getString("summary"),
        url = getString("url"),
        source = getString("source"),
        language = getString("language"),
        publishedAtMs = getTimestamp("published_at").time,
        symbols = strings("symbols").map(::Symbol),
        countries = strings("countries"),
        origin = ContentOrigin.valueOf(getString("origin")),
    )

    private companion object {
        const val INSERT = """
            INSERT INTO news (id, title, summary, url, source, language, published_at, symbols, assets, countries, origin, title_key)
            SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
            WHERE NOT EXISTS (SELECT 1 FROM news WHERE title_key = ? AND published_at BETWEEN ? AND ?)
            ON CONFLICT (id) DO NOTHING"""
    }
}
