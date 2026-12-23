package app.trademonitoring.core.domain.settings

import kotlinx.coroutines.flow.Flow

/** The settings store. Implemented by `core:datastore`, faked in `core:testing`. */
interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeId(themeId: String)

    suspend fun setShowRussianContent(show: Boolean)

    /** Stores the normalized address, see [normalizeServerUrl]. Returns false and keeps the old one if it is invalid. */
    suspend fun setServerUrl(url: String): Boolean

    suspend fun setAccessToken(token: String)

    /**
     * Stores the address and the token in one write, so nobody sees the new address with the old token. Returns false
     * and keeps both if the address or the token is invalid, see [normalizeServerUrl] and [isValidAccessToken].
     */
    suspend fun setServerAccess(url: String, token: String): Boolean

    suspend fun setLessEffects(enabled: Boolean)

    suspend fun setHidePanesInLowSlots(hide: Boolean)
}
