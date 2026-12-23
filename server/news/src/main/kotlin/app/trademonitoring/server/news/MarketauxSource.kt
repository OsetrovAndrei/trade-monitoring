package app.trademonitoring.server.news

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.ContentOrigin
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import java.time.OffsetDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Stock news from Marketaux, on when `MARKETAUX_API_KEY` is set. The free plan allows 25 requests a day with
 * 3 articles each, so it is asked once an hour.
 */
class MarketauxSource(
    private val apiKey: String,
    private val http: HttpClient,
    private val baseUrl: String = "https://api.marketaux.com",
) : NewsSource {
    override val name = "Marketaux"
    override val language = "en"
    override val origin = ContentOrigin.GLOBAL
    override val interval: Duration = 1.hours

    @Serializable
    private class Reply(val data: List<Item> = emptyList())

    @Serializable
    private class Item(
        val title: String,
        val description: String? = null,
        val url: String,
        @SerialName("published_at") val publishedAt: String? = null,
        val entities: List<Entity> = emptyList(),
    )

    @Serializable
    private class Entity(val symbol: String? = null)

    override suspend fun fetch(): List<Article> {
        val body = http.prepareGet("$baseUrl/v1/news/all") {
            parameter("api_token", apiKey)
            parameter("symbols", STOCKS.keys.joinToString(","))
            parameter("filter_entities", true)
            parameter("language", language)
        }.execute { response ->
            check(response.status.isSuccess()) { "Marketaux answered ${response.status}" }
            response.boundedBytes().decodeToString()
        }
        return ContractJson.decodeFromString<Reply>(body).data.mapNotNull { item ->
            val url = canonicalUrl(item.url) ?: return@mapNotNull null
            Article(
                title = plainText(item.title).takeIf { it.isNotEmpty() } ?: return@mapNotNull null,
                summary = item.description?.let(::plainText)?.takeIf { it.isNotEmpty() }?.let(::shorten),
                url = url,
                publishedAtMs = item.publishedAt?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() },
                assets = item.entities.mapNotNull { it.symbol }.filter { it in STOCKS }.toSet(),
            )
        }
    }
}
