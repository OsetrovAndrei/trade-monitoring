package app.trademonitoring.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.domain.settings.isValidAccessToken
import app.trademonitoring.core.domain.settings.normalizeServerUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Settings in Preferences DataStore. A missing key reads as the [AppSettings] default, so a fresh install
 * (and the Russian-content toggle in particular) starts with the defaults without any migration step.
 *
 * The access token is stored as plain text in the app's private storage. That is enough for a personal app;
 * revisit with Keystore-backed encryption before any store release.
 */
class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data
        .map { prefs ->
            val defaults = AppSettings()
            AppSettings(
                themeId = prefs[THEME_ID] ?: defaults.themeId,
                showRussianContent = prefs[SHOW_RUSSIAN_CONTENT] ?: defaults.showRussianContent,
                serverUrl = prefs[SERVER_URL] ?: defaults.serverUrl,
                accessToken = prefs[ACCESS_TOKEN] ?: defaults.accessToken,
                lessEffects = prefs[LESS_EFFECTS] ?: defaults.lessEffects,
                hidePanesInLowSlots = prefs[HIDE_PANES_IN_LOW_SLOTS] ?: defaults.hidePanesInLowSlots,
            )
        }
        .distinctUntilChanged()

    override suspend fun setThemeId(themeId: String) {
        store.edit { it[THEME_ID] = themeId }
    }

    override suspend fun setShowRussianContent(show: Boolean) {
        store.edit { it[SHOW_RUSSIAN_CONTENT] = show }
    }

    override suspend fun setServerUrl(url: String): Boolean {
        val normalized = normalizeServerUrl(url) ?: return false
        store.edit { it[SERVER_URL] = normalized }
        return true
    }

    override suspend fun setAccessToken(token: String) {
        store.edit { it[ACCESS_TOKEN] = token.trim() }
    }

    override suspend fun setServerAccess(url: String, token: String): Boolean {
        val normalized = normalizeServerUrl(url) ?: return false
        val trimmed = token.trim()
        if (!isValidAccessToken(trimmed)) return false
        store.edit {
            it[SERVER_URL] = normalized
            it[ACCESS_TOKEN] = trimmed
        }
        return true
    }

    override suspend fun setLessEffects(enabled: Boolean) {
        store.edit { it[LESS_EFFECTS] = enabled }
    }

    override suspend fun setHidePanesInLowSlots(hide: Boolean) {
        store.edit { it[HIDE_PANES_IN_LOW_SLOTS] = hide }
    }

    private companion object {
        val THEME_ID = stringPreferencesKey("theme_id")
        val SHOW_RUSSIAN_CONTENT = booleanPreferencesKey("show_russian_content")
        val SERVER_URL = stringPreferencesKey("server_url")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val LESS_EFFECTS = booleanPreferencesKey("less_effects")
        val HIDE_PANES_IN_LOW_SLOTS = booleanPreferencesKey("hide_panes_in_low_slots")
    }
}
