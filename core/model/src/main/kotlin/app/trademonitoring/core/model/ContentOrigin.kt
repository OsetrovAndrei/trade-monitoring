package app.trademonitoring.core.model

import kotlinx.serialization.Serializable

/**
 * Content origin tags. Servers filter content with [ContentPreferences.allows], using these tags.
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
