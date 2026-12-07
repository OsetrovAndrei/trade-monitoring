package app.trademonitoring.server.exchange

import kotlinx.serialization.json.Json

/** JSON для ответов бирж: лишние поля игнорируем, биржи добавляют их без предупреждения. */
val ExchangeJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
}
