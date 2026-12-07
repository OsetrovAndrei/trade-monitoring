package app.trademonitoring.contract

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val service: String,
    val status: String,
    val version: String,
)
