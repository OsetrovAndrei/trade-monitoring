package app.trademonitoring.server.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DatabaseTest {
    @Test
    fun `database config comes from the service config`() {
        val env = mapOf("DATABASE_URL" to "jdbc:postgresql://h/db", "DATABASE_USER" to "u", "DATABASE_PASSWORD" to "p")
        val cfg = ServiceConfig.fromEnv("core-api", 8082, env).databaseConfig("core")
        assertEquals(DatabaseConfig("jdbc:postgresql://h/db", "u", "p", "core"), cfg)
        assertNull(ServiceConfig.fromEnv("core-api", 8082, emptyMap()).databaseConfig("core"))
    }

    @Test
    fun `migrations run in the service schema and are idempotent`() {
        val config = TestDatabase.newConfig("dbtest")
        createDataSource(config).use { ds ->
            assertEquals(1, migrate(ds, config.schema, "db/migration/dbtest"))
            assertEquals(0, migrate(ds, config.schema, "db/migration/dbtest"))
            ds.connection.use { c ->
                c.createStatement().executeUpdate("INSERT INTO item VALUES (1, 'a')") // no schema prefix: search_path is pinned
                val tables = c.metaData.getTables(null, config.schema, "item", null)
                assertEquals(true, tables.next())
            }
        }
    }

    @Test
    fun `timescaledb extension is available`() {
        val config = TestDatabase.newConfig("tsdb")
        createDataSource(config).use { ds ->
            ds.connection.use { c ->
                val rs = c.createStatement().executeQuery("SELECT count(*) FROM pg_available_extensions WHERE name = 'timescaledb'")
                rs.next()
                assertEquals(1, rs.getInt(1))
            }
        }
    }
}
