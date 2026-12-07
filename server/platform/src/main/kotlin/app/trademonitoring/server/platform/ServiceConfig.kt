package app.trademonitoring.server.platform

/** Service settings from environment variables. Secrets never go into code or the repository. */
data class ServiceConfig(
    val serviceName: String,
    val port: Int,
    val natsUrl: String?,
    val databaseUrl: String?,
    val redisUrl: String?,
    val version: String,
) {
    companion object {
        fun fromEnv(serviceName: String, defaultPort: Int, env: Map<String, String> = System.getenv()) = ServiceConfig(
            serviceName = serviceName,
            port = env["PORT"]?.toIntOrNull() ?: defaultPort,
            natsUrl = env["NATS_URL"],
            databaseUrl = env["DATABASE_URL"],
            redisUrl = env["REDIS_URL"],
            version = env["APP_VERSION"] ?: "dev",
        )
    }

    /** NATS if NATS_URL is set; otherwise an in-memory bus (running a single service locally). */
    fun createEventBus(): EventBus = natsUrl?.let { NatsEventBus(it, serviceName) } ?: InMemoryEventBus()
}
