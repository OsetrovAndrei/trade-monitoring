package app.trademonitoring.server.platform

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.testcontainers.DockerClientFactory
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.util.UUID

/**
 * A real PostgreSQL + TimescaleDB for integration tests (same image family as docker-compose).
 * One container is shared by the whole test JVM; each call to [newConfig] gives a fresh schema, so tests do not clash.
 * Without Docker the test is skipped (CI has Docker), so `./gradlew build` still works on a machine without it.
 */
object TestDatabase {
    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer(
            DockerImageName.parse("timescale/timescaledb:latest-pg17").asCompatibleSubstituteFor("postgres"),
        ).also { it.start() }
    }

    /** Skips the calling test when Docker is not available. */
    fun assumeDocker() = assumeTrue(DockerClientFactory.instance().isDockerAvailable, "Docker is not available")

    /** A config for a new, empty schema. Call [assumeDocker] first (this does it for you). */
    fun newConfig(schemaPrefix: String = "t"): DatabaseConfig {
        assumeDocker()
        return DatabaseConfig(
            url = container.jdbcUrl,
            user = container.username,
            password = container.password,
            schema = "${schemaPrefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}",
        )
    }
}
