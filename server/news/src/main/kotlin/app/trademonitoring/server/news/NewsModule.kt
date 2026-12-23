package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.server.platform.DatabaseConfig
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import app.trademonitoring.server.platform.createDataSource
import app.trademonitoring.server.platform.migrate
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.routing.routing
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory

/** Schema of the workers service. */
const val WORKERS_SCHEMA = "workers"
const val NEWS_MIGRATIONS = "db/migration/news"

/**
 * News inside the workers service: collects RSS feeds (and Marketaux with `MARKETAUX_API_KEY`) into the database and
 * serves them as `GET /v1/news`. Without `DATABASE_URL` the module stays off.
 */
class NewsModule : HostedModule {
    override val name = "news"
    override val host = "workers"

    override fun install(application: Application, context: HostContext) {
        val env = context.env
        val url = env["DATABASE_URL"]
        if (url == null) {
            LoggerFactory.getLogger(NewsModule::class.java).warn("DATABASE_URL is not set: news is off")
            return
        }
        val dataSource = createDataSource(DatabaseConfig(url, env["DATABASE_USER"], env["DATABASE_PASSWORD"], WORKERS_SCHEMA))
        migrate(dataSource, WORKERS_SCHEMA, NEWS_MIGRATIONS, historyTable = "news")
        val store = JdbcNewsStore(dataSource)
        val http = HttpClient(CIO) { install(HttpTimeout) { requestTimeoutMillis = 20_000 } }
        application.routing { newsRoutes(store) }
        application.launch { NewsCollector(newsSources(http, env), store).run() }
        application.monitor.subscribe(ApplicationStopped) {
            http.close()
            dataSource.close()
        }
    }
}

/**
 * The free sources of the MVP. Russian content is filtered by source only: a Russian outlet added here must have
 * `ContentOrigin.RU`, which hides all its items unless the user asks for them.
 */
fun newsSources(http: HttpClient, env: Map<String, String>): List<NewsSource> = buildList {
    add(RssSource("Cointelegraph", "https://cointelegraph.com/rss", http, "en", ContentOrigin.GLOBAL))
    add(RssSource("CoinDesk", "https://www.coindesk.com/arc/outboundfeeds/rss/", http, "en", ContentOrigin.US))
    add(RssSource("Decrypt", "https://decrypt.co/feed", http, "en", ContentOrigin.US))
    // Headlines of the stocks behind the xStocks.
    val tickers = STOCKS.keys.joinToString(",")
    add(RssSource("Yahoo Finance", "https://feeds.finance.yahoo.com/rss/2.0/headline?s=$tickers&region=US&lang=en-US", http, "en", ContentOrigin.US))
    add(RssSource("CNBC", "https://www.cnbc.com/id/15839069/device/rss/rss.html", http, "en", ContentOrigin.US))
    // A Ukrainian outlet; its feed is written in Russian.
    add(RssSource("Incrypted", "https://incrypted.com/feed/", http, "ru", ContentOrigin.UA))
    env["MARKETAUX_API_KEY"]?.takeIf { it.isNotBlank() }?.let { add(MarketauxSource(it, http)) }
}
