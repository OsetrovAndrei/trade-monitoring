package app.trademonitoring.server.market

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.Tick
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamStatus
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("TickIngestor")

/** Что слушать на одной бирже. */
class ExchangeFeed(val adapter: ExchangeAdapter, val tickers: List<String>)

@Serializable
data class ExchangeStatusResponse(val exchange: String, val tickers: Int, val streams: List<StreamStatus>)

/**
 * Перекладывает сделки из адаптеров бирж в шину: тема `md.<биржа>.<тикер>.trade`, тело — [Tick] в JSON.
 * Дальше их читают WebSocket-шлюз этого сервиса и, позже, агрегатор свечей и воркеры алертов.
 */
fun CoroutineScope.startIngestion(feeds: List<ExchangeFeed>, bus: EventBus): List<Job> = feeds
    .filter { it.tickers.isNotEmpty() }
    .map { feed ->
        launch {
            log.info("{}: streaming {} tickers", feed.adapter.exchange, feed.tickers.size)
            feed.adapter.trades(feed.tickers).collect { tick -> bus.publish(subjectOf(tick), encode(tick)) }
        }
    }

private fun subjectOf(tick: Tick) = Subjects.trade(tick.symbol.exchange, tick.symbol.ticker)

private fun encode(tick: Tick) = ContractJson.encodeToString(Tick.serializer(), tick).encodeToByteArray()

/** `GET /status/exchanges`: подключены ли биржи, сколько сообщений пришло, когда было последнее. */
fun Application.installExchangeStatus(feeds: List<ExchangeFeed>) {
    routing {
        get("/status/exchanges") {
            call.respond(feeds.map { ExchangeStatusResponse(it.adapter.exchange, it.tickers.size, it.adapter.status.snapshot()) })
        }
    }
}
