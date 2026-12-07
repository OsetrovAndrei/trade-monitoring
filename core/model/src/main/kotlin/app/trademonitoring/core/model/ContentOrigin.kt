package app.trademonitoring.core.model

import kotlinx.serialization.Serializable

/**
 * Content origin tags. The server-side ContentPolicy uses them to decide what to show the user.
 * Everything Russia-related is tagged [RU] and hidden by default.
 */
@Serializable
enum class ContentOrigin { GLOBAL, US, EU, UA, RU }

@Serializable
data class ContentPreferences(
    val showRussianContent: Boolean = false,
) {
    fun allows(origin: ContentOrigin): Boolean = origin != ContentOrigin.RU || showRussianContent
}
