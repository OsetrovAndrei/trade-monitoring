package app.trademonitoring.feature.settings

import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.network.ProbeResult

/**
 * The settings screen. [serverUrl] and [accessToken] are what the fields show: the saved values until the user types,
 * and the typed text until it is saved by "Save and check".
 */
data class SettingsUiState(
    val loaded: Boolean = false,
    val themeId: String = AppSettings.DEFAULT_THEME_ID,
    val lessEffects: Boolean = false,
    val hidePanesInLowSlots: Boolean = true,
    val showRussianContent: Boolean = false,
    val serverUrl: String = "",
    val accessToken: String = "",
    val connection: ConnectionCheck = ConnectionCheck.NotChecked,
)

sealed interface ConnectionCheck {
    data object NotChecked : ConnectionCheck
    data object Checking : ConnectionCheck
    data object InvalidAddress : ConnectionCheck
    data object InvalidToken : ConnectionCheck
    data class Done(val result: ProbeResult) : ConnectionCheck
}

sealed interface SettingsEvent {
    data class ThemeSelected(val themeId: String) : SettingsEvent
    data class LessEffectsChanged(val enabled: Boolean) : SettingsEvent
    data class HidePanesInLowSlotsChanged(val hide: Boolean) : SettingsEvent
    data class RussianContentChanged(val show: Boolean) : SettingsEvent
    data class ServerUrlChanged(val text: String) : SettingsEvent
    data class AccessTokenChanged(val text: String) : SettingsEvent
    data object SaveAndCheck : SettingsEvent
}
