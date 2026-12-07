package app.trademonitoring.core.model

import kotlinx.serialization.Serializable

/**
 * Метки происхождения контента. По ним ContentPolicy на сервере решает, что показывать пользователю.
 * Всё, что связано с Россией, помечено [RU] и по умолчанию скрыто.
 */
@Serializable
enum class ContentOrigin { GLOBAL, US, EU, UA, RU }

@Serializable
data class ContentPreferences(
    val showRussianContent: Boolean = false,
) {
    fun allows(origin: ContentOrigin): Boolean = origin != ContentOrigin.RU || showRussianContent
}
