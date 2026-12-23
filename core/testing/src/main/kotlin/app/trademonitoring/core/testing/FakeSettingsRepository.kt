package app.trademonitoring.core.testing

import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.domain.settings.isValidAccessToken
import app.trademonitoring.core.domain.settings.normalizeServerUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = state

    override suspend fun setThemeId(themeId: String) = state.update { it.copy(themeId = themeId) }

    override suspend fun setShowRussianContent(show: Boolean) = state.update { it.copy(showRussianContent = show) }

    override suspend fun setServerUrl(url: String): Boolean {
        val normalized = normalizeServerUrl(url) ?: return false
        state.update { it.copy(serverUrl = normalized) }
        return true
    }

    override suspend fun setAccessToken(token: String) = state.update { it.copy(accessToken = token.trim()) }

    override suspend fun setServerAccess(url: String, token: String): Boolean {
        val normalized = normalizeServerUrl(url) ?: return false
        val trimmed = token.trim()
        if (!isValidAccessToken(trimmed)) return false
        state.update { it.copy(serverUrl = normalized, accessToken = trimmed) }
        return true
    }

    override suspend fun setLessEffects(enabled: Boolean) = state.update { it.copy(lessEffects = enabled) }

    override suspend fun setHidePanesInLowSlots(hide: Boolean) = state.update { it.copy(hidePanesInLowSlots = hide) }
}
