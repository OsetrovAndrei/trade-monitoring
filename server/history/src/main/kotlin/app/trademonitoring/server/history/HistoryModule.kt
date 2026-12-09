package app.trademonitoring.server.history

import app.trademonitoring.server.platform.DatabaseConfig
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import app.trademonitoring.server.platform.createDataSource
import app.trademonitoring.server.platform.migrate
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory

/** Schema of the core-api service. */
const val CORE_SCHEMA = "core"
const val MIGRATIONS = "db/migration/history"

/**
 * Candle history inside core-api: records closed candles from the bus into TimescaleDB and serves them as `GET /v1/candles`.
 * Without `DATABASE_URL` the module stays off, so a single service can still run locally.
 */
class HistoryModule : HostedModule {
    override val name = "history"
    override val host = "core-api"

    override fun install(application: Application, context: HostContext) {
        val log = LoggerFactory.getLogger(HistoryModule::class.java)
        val url = context.env["DATABASE_URL"]
        if (url == null) {
            log.warn("DATABASE_URL is not set: candle history is off")
            return
        }
        val config = DatabaseConfig(url, context.env["DATABASE_USER"], context.env["DATABASE_PASSWORD"], CORE_SCHEMA)
        val dataSource = createDataSource(config)
        migrate(dataSource, CORE_SCHEMA, MIGRATIONS, historyTable = "history")
        val store = JdbcCandleStore(dataSource)
        application.routing { candleRoutes(HistoryService(store, BusBackfillClient(context.bus))) }
        val recorder = application.startCandleRecorder(context.bus, store)
        application.monitor.subscribe(ApplicationStopped) {
            recorder.cancel()
            dataSource.close()
        }
    }
}
