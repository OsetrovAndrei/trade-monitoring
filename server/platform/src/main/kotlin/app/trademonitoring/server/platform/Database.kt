package app.trademonitoring.server.platform

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import javax.sql.DataSource

/**
 * Connection settings of one service. Every service owns one PostgreSQL [schema] and never reads another's tables
 * (use its API or bus events). The pool pins `search_path` to that schema, so SQL needs no schema prefix.
 */
data class DatabaseConfig(
    val url: String,
    val user: String? = null,
    val password: String? = null,
    val schema: String,
    val maxPoolSize: Int = 5,
)

/** A pooled [DataSource] for [config]. Close it (it is a [HikariDataSource]) on shutdown. */
fun createDataSource(config: DatabaseConfig): HikariDataSource = HikariDataSource(
    HikariConfig().apply {
        jdbcUrl = config.url
        config.user?.let { username = it }
        config.password?.let { password = it }
        maximumPoolSize = config.maxPoolSize
        schema = config.schema
        poolName = "tm-${config.schema}"
    },
)

/**
 * Applies the migrations of one module from the classpath [location] (e.g. `db/migration/history`).
 * Each hosted module keeps its own migrations and its own Flyway history table (`flyway_<historyTable>`),
 * so modules sharing a schema never see each other's versions. Returns how many migrations were applied.
 */
fun migrate(dataSource: DataSource, schema: String, location: String, historyTable: String = schema): Int =
    Flyway.configure()
        .dataSource(dataSource)
        .schemas(schema)
        .defaultSchema(schema)
        .createSchemas(true)
        .table("flyway_$historyTable")
        .locations("classpath:$location")
        .load()
        .migrate()
        .migrationsExecuted
