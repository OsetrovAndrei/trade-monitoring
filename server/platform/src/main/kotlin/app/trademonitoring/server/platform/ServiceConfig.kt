package app.trademonitoring.server.platform

/** Настройки сервиса из переменных окружения. Секреты в код и репозиторий не попадают. */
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

    /** NATS, если задан NATS_URL; иначе шина в памяти (локальный запуск одного сервиса). */
    fun createEventBus(): EventBus = natsUrl?.let { NatsEventBus(it, serviceName) } ?: InMemoryEventBus()
}
