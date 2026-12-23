package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** An RSS 2.0 feed. */
class RssSource(
    override val name: String,
    private val url: String,
    private val http: HttpClient,
    override val language: String,
    override val origin: ContentOrigin,
    override val interval: Duration = 5.minutes,
) : NewsSource {
    override suspend fun fetch(): List<Article> {
        return http.prepareGet(url) { header(HttpHeaders.UserAgent, USER_AGENT) }.execute { response ->
            check(response.status.isSuccess()) { "$name answered ${response.status}" }
            parseRss(response.boundedBytes())
        }
    }

    private companion object {
        const val USER_AGENT = "TradeMonitoring/1.0 (RSS reader)"
    }
}

/** The body, refused as soon as it passes [MAX_FEED_BYTES], so a huge answer is never held in memory. */
internal suspend fun HttpResponse.boundedBytes(): ByteArray {
    val bytes = bodyAsChannel().readRemaining(MAX_FEED_BYTES + 1L).readByteArray()
    require(bytes.size <= MAX_FEED_BYTES) { "answer is too large" }
    return bytes
}

private const val MAX_FEED_BYTES = 5 * 1024 * 1024
private const val MAX_SUMMARY = 400

/** Items of an RSS 2.0 document. Items without a title or an http(s) link are skipped. A DOCTYPE is refused. */
fun parseRss(bytes: ByteArray): List<Article> {
    val factory = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        isExpandEntityReferences = false
    }
    val document = factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    val items = document.getElementsByTagName("item")
    return (0 until items.length).mapNotNull { i ->
        val item = items.item(i) as Element
        val title = item.text("title")?.let(::plainText)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val link = item.text("link")?.let(::canonicalUrl) ?: return@mapNotNull null
        Article(
            title = title,
            summary = item.text("description")?.let(::plainText)?.takeIf { it.isNotEmpty() }?.let(::shorten),
            url = link,
            publishedAtMs = item.text("pubDate")?.let(::parseDate),
        )
    }
}

private fun Element.text(tag: String): String? {
    val children = childNodes
    return (0 until children.length).map { children.item(it) }
        .firstOrNull { it is Element && it.tagName == tag }
        ?.textContent?.trim()
}

/** RFC 822 (`Tue, 22 Dec 2026 23:02:28 +0000`, what RSS asks for) or ISO 8601. */
internal fun parseDate(raw: String): Long? =
    runCatching { ZonedDateTime.parse(raw.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(raw.trim()).toInstant().toEpochMilli() }
        .getOrNull()

private val TAGS = Regex("<[^>]*>")
private val SPACES = Regex("[\\s\\u00A0]+")
private val CONTROLS = Regex("\\p{Cc}")
private val NUMERIC_ENTITY = Regex("&#(x?)([0-9a-fA-F]+);")
private val NAMED_ENTITIES = mapOf(
    "&nbsp;" to " ", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&apos;" to "'",
    "&mdash;" to "—", "&ndash;" to "–", "&hellip;" to "…", "&rsquo;" to "’", "&lsquo;" to "‘",
    "&ldquo;" to "“", "&rdquo;" to "”", "&laquo;" to "«", "&raquo;" to "»", "&amp;" to "&",
)

/** Descriptions come as HTML: drop the tags, then decode the entities that are left. */
internal fun plainText(html: String): String {
    var text = TAGS.replace(html, " ")
    text = NUMERIC_ENTITY.replace(text) { m ->
        val code = m.groupValues[2].toIntOrNull(if (m.groupValues[1].isEmpty()) 10 else 16)
        if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else m.value
    }
    NAMED_ENTITIES.forEach { (entity, value) -> text = text.replace(entity, value) }
    // PostgreSQL refuses a NUL, and no other control character belongs in a headline.
    return CONTROLS.replace(SPACES.replace(text, " "), "").trim()
}

internal fun shorten(text: String): String =
    if (text.length <= MAX_SUMMARY) text else text.take(MAX_SUMMARY).substringBeforeLast(' ') + "…"

private val TRACKING = Regex("^(utm_.*|fbclid|gclid|\\.tsrc)$")

/** The link without tracking parameters and fragment, so the same story is recognised; null if it is not http(s). */
internal fun canonicalUrl(raw: String): String? {
    val url = raw.trim().substringBefore('#')
    if (!url.startsWith("https://") && !url.startsWith("http://")) return null
    val query = url.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !TRACKING.matches(it.substringBefore('=')) }
    return url.substringBefore('?') + if (query.isEmpty()) "" else query.joinToString("&", prefix = "?")
}
