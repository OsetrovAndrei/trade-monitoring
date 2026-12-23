package app.trademonitoring.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.domain.settings.isValidAccessToken
import app.trademonitoring.core.domain.settings.normalizeServerUrl
import app.trademonitoring.core.network.ServerProbe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Switches are saved as soon as they change. The server address and the token are typed first and saved together with
 * the connection check, so a half-typed address never reaches the clients that follow the settings.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val probe: ServerProbe,
) : ViewModel() {
    /** What the user typed and has not saved yet; null fields show the saved value. */
    private data class Draft(
        val serverUrl: String? = null,
        val accessToken: String? = null,
        val connection: ConnectionCheck = ConnectionCheck.NotChecked,
    )

    private val draft = MutableStateFlow(Draft())
    private var check: Job? = null

    val state: StateFlow<SettingsUiState> = combine(settings.settings, draft) { saved, typed ->
        SettingsUiState(
            loaded = true,
            themeId = saved.themeId,
            lessEffects = saved.lessEffects,
            hidePanesInLowSlots = saved.hidePanesInLowSlots,
            showRussianContent = saved.showRussianContent,
            serverUrl = typed.serverUrl ?: saved.serverUrl,
            accessToken = typed.accessToken ?: saved.accessToken,
            connection = typed.connection,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.ThemeSelected -> viewModelScope.launch { settings.setThemeId(event.themeId) }
            is SettingsEvent.LessEffectsChanged -> viewModelScope.launch { settings.setLessEffects(event.enabled) }
            is SettingsEvent.HidePanesInLowSlotsChanged ->
                viewModelScope.launch { settings.setHidePanesInLowSlots(event.hide) }
            is SettingsEvent.RussianContentChanged ->
                viewModelScope.launch { settings.setShowRussianContent(event.show) }
            is SettingsEvent.ServerUrlChanged -> edit { it.copy(serverUrl = event.text) }
            is SettingsEvent.AccessTokenChanged -> edit { it.copy(accessToken = event.text) }
            SettingsEvent.SaveAndCheck -> saveAndCheck()
        }
    }

    /** A changed field makes the last check stale, including one that is still running. */
    private fun edit(change: (Draft) -> Draft) {
        check?.cancel()
        draft.update { change(it).copy(connection = ConnectionCheck.NotChecked) }
    }

    private fun saveAndCheck() {
        check?.cancel()
        check = viewModelScope.launch {
            val typed = draft.value
            val saved = settings.settings.first()
            val url = typed.serverUrl ?: saved.serverUrl
            val token = typed.accessToken ?: saved.accessToken
            val error = when {
                normalizeServerUrl(url) == null -> ConnectionCheck.InvalidAddress
                !isValidAccessToken(token.trim()) -> ConnectionCheck.InvalidToken
                else -> null
            }
            if (error != null) {
                draft.update { it.copy(connection = error) }
                return@launch
            }
            if (typed.serverUrl != null || typed.accessToken != null) settings.setServerAccess(url, token)
            // Saved: the fields go back to following the settings, which show the normalized address.
            draft.value = Draft(connection = ConnectionCheck.Checking)
            val result = probe.check()
            draft.update { it.copy(connection = ConnectionCheck.Done(result)) }
        }
    }
}
