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

    suspend fun setLessEffects(enabled: Boolean)
}
