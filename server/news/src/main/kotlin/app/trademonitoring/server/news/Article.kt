package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import kotlin.time.Duration

/** One story as a source reports it, before tagging. [publishedAtMs] is null when the source gives no usable date. */
data class Article(
    val title: String,
    val summary: String?,
    val url: String,
    val publishedAtMs: Long?,
    /** Tickers or company codes the source itself attached, e.g. `AAPL`. */
    val assets: Set<String> = emptySet(),
)

/** A place news comes from. [fetch] throws when the source cannot be read; the collector retries it later. */
interface NewsSource {
    /** Shown to the user and used by the `sources` filter. */
    val name: String

    /** ISO 639-1 language of the texts. */
    val language: String
    val origin: ContentOrigin

    /** How often to ask. */
    val interval: Duration

    suspend fun fetch(): List<Article>
}
