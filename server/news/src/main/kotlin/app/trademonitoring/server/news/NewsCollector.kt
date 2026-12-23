package app.trademonitoring.server.news

import app.trademonitoring.contract.NewsItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.security.MessageDigest
import kotlin.time.Duration.Companion.days

private val log = LoggerFactory.getLogger("app.trademonitoring.server.news")

/** Reads every source on its own schedule into [store]. A failing source never blocks the others. */
class NewsCollector(
    private val sources: List<NewsSource>,
    private val store: NewsStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun run(): Unit = coroutineScope {
        sources.forEach { source ->
            launch {
                while (true) {
                    collect(source)
                    delay(source.interval)
                }
            }
        }
        launch {
            while (true) {
                guarded("cleanup") { withContext(Dispatchers.IO) { store.deleteOlderThan(clock() - KEEP.inWholeMilliseconds) } }
                delay(1.days)
            }
        }
    }

    /** One read of one source. */
    suspend fun collect(source: NewsSource) = guarded(source.name) {
        val now = clock()
        val news = source.fetch()
            .map { prepare(source, it, now) }
            .filter { it.item.publishedAtMs >= now - KEEP.inWholeMilliseconds }
        val added = withContext(Dispatchers.IO) { store.add(news) }
        if (added > 0) log.info("News: {} new from {}", added, source.name)
    }

    private fun prepare(source: NewsSource, article: Article, now: Long): StoredNews {
        val tags = tag(article, source.origin)
        val item = NewsItem(
            id = newsId(article.url),
            title = article.title,
            summary = article.summary,
            url = article.url,
            source = source.name,
            language = source.language,
            // A missing or future date would pin the item to the top.
            publishedAtMs = minOf(article.publishedAtMs ?: now, now),
            symbols = tags.assets.map(::symbolOf),
            countries = tags.countries,
            origin = tags.origin,
        )
        return StoredNews(item, tags.assets, titleKey(article.title))
    }

    private suspend fun guarded(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Our own checks say what went wrong ("X answered 429"). Other messages (an HTTP client's) can carry
            // the request URL with the API key, so only their type is logged.
            val reason = if (e is IllegalStateException || e is IllegalArgumentException) e.message else e.javaClass.simpleName
            log.warn("News: {} failed: {}", what, reason)
        }
    }

    private companion object {
        val KEEP = 30.days
    }
}

internal fun newsId(url: String): String =
    MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

private val NOT_WORDS = Regex("[^\\p{L}\\p{N}]+")

internal fun titleKey(title: String): String = NOT_WORDS.replace(title.lowercase(), " ").trim()
