package app.trademonitoring.server.exchange

import kotlinx.serialization.json.Json

/** JSON for exchange responses: unknown fields are ignored, exchanges add them without notice. */
val ExchangeJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
}
