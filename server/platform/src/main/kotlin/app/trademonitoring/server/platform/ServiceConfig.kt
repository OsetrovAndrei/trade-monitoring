package app.trademonitoring.server.platform

/** Service settings from environment variables. Secrets never go into code or the repository. */
data class ServiceConfig(
    val serviceName: String,
    val port: Int,
    val natsUrl: String?,
    val databaseUrl: String?,
    val redisUrl: String?,
    val version: String,
    val databaseUser: String? = null,
    val databasePassword: String? = null,
) {
    companion object {
        fun fromEnv(serviceName: String, defaultPort: Int, env: Map<String, String> = System.getenv()) = ServiceConfig(
            serviceName = serviceName,
            port = env["PORT"]?.toIntOrNull() ?: defaultPort,
            natsUrl = env["NATS_URL"],
            databaseUrl = env["DATABASE_URL"],
            redisUrl = env["REDIS_URL"],
            version = env["APP_VERSION"] ?: "dev",
            databaseUser = env["DATABASE_USER"],
            databasePassword = env["DATABASE_PASSWORD"],
        )
    }

    /** NATS if NATS_URL is set; otherwise an in-memory bus (running a single service locally). */
    fun createEventBus(): EventBus = natsUrl?.let { NatsEventBus(it, serviceName) } ?: InMemoryEventBus()
}

/** The database of this service, or null when `DATABASE_URL` is not set (e.g. running a single service locally without one). */
fun ServiceConfig.databaseConfig(schema: String, maxPoolSize: Int = 5): DatabaseConfig? =
    databaseUrl?.let { DatabaseConfig(it, databaseUser, databasePassword, schema, maxPoolSize) }
