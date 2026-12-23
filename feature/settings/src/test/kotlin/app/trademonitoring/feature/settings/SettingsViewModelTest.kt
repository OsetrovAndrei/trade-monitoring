package app.trademonitoring.feature.settings

import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.network.ProbeResult
import app.trademonitoring.core.network.ServerProbe
import app.trademonitoring.core.testing.FakeSettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val settings = FakeSettingsRepository()

    /** Records the address each check saw and answers when the test says so. */
    private val checkedAddresses = mutableListOf<String>()
    private var answer = CompletableDeferred<ProbeResult>(ProbeResult.Reachable(7))
    private val probe = ServerProbe {
        checkedAddresses += settings.settings.first().serverUrl
        answer.await()
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** A ViewModel whose state is being collected, as the screen does. */
    private fun TestScope.viewModel() = SettingsViewModel(settings, probe).also { vm ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
    }

    @Test
    fun `the state shows the saved settings`() = runTest {
        val vm = viewModel()

        val state = vm.state.value
        assertTrue(state.loaded)
        assertEquals(AppSettings.DEFAULT_SERVER_URL, state.serverUrl)
        assertEquals(ConnectionCheck.NotChecked, state.connection)
    }

    @Test
    fun `switches and the theme are saved at once`() = runTest {
        val vm = viewModel()

        vm.onEvent(SettingsEvent.RussianContentChanged(true))
        vm.onEvent(SettingsEvent.LessEffectsChanged(true))
        vm.onEvent(SettingsEvent.HidePanesInLowSlotsChanged(false))
        vm.onEvent(SettingsEvent.ThemeSelected("aurora"))

        val saved = settings.settings.first()
        assertTrue(saved.showRussianContent)
        assertTrue(saved.lessEffects)
        assertFalse(saved.hidePanesInLowSlots)
        assertTrue(vm.state.value.showRussianContent)
        assertTrue(vm.state.value.lessEffects)
        assertFalse(vm.state.value.hidePanesInLowSlots)
    }

    @Test
    fun `typing saves nothing until the check, which saves first and shows the normalized address`() = runTest {
        val vm = viewModel()

        vm.onEvent(SettingsEvent.ServerUrlChanged("192.168.1.3:8080/"))
        vm.onEvent(SettingsEvent.AccessTokenChanged(" secret "))
        assertEquals(AppSettings.DEFAULT_SERVER_URL, settings.settings.first().serverUrl)
        assertEquals("192.168.1.3:8080/", vm.state.value.serverUrl)

        vm.onEvent(SettingsEvent.SaveAndCheck)

        assertEquals(listOf("http://192.168.1.3:8080"), checkedAddresses)
        assertEquals("http://192.168.1.3:8080", vm.state.value.serverUrl)
        assertEquals("secret", vm.state.value.accessToken)
        assertEquals(ConnectionCheck.Done(ProbeResult.Reachable(7)), vm.state.value.connection)
    }

    @Test
    fun `an invalid address is kept in the field, not saved and not checked`() = runTest {
        val vm = viewModel()

        vm.onEvent(SettingsEvent.ServerUrlChanged("ftp://nope"))
        vm.onEvent(SettingsEvent.SaveAndCheck)

        assertEquals(ConnectionCheck.InvalidAddress, vm.state.value.connection)
        assertEquals("ftp://nope", vm.state.value.serverUrl)
        assertEquals(AppSettings.DEFAULT_SERVER_URL, settings.settings.first().serverUrl)
        assertTrue(checkedAddresses.isEmpty())
    }

    @Test
    fun `a token that cannot go into a header is refused and nothing is saved`() = runTest {
        val vm = viewModel()

        vm.onEvent(SettingsEvent.ServerUrlChanged("http://other"))
        vm.onEvent(SettingsEvent.AccessTokenChanged("токен"))
        vm.onEvent(SettingsEvent.SaveAndCheck)

        assertEquals(ConnectionCheck.InvalidToken, vm.state.value.connection)
        assertEquals(AppSettings(), settings.settings.first())
        assertTrue(checkedAddresses.isEmpty())
    }

    @Test
    fun `editing a field drops a running check`() = runTest {
        answer = CompletableDeferred()
        val vm = viewModel()

        vm.onEvent(SettingsEvent.SaveAndCheck)
        assertEquals(ConnectionCheck.Checking, vm.state.value.connection)

        vm.onEvent(SettingsEvent.ServerUrlChanged("http://other"))
        answer.complete(ProbeResult.Unreachable)

        assertEquals(ConnectionCheck.NotChecked, vm.state.value.connection)
    }

    @Test
    fun `an unknown system language counts as Russian, the default resources`() {
        assertEquals(AppLanguage.Ukrainian, AppLanguage.of("uk"))
        assertEquals(AppLanguage.Russian, AppLanguage.of("de"))
        assertEquals(AppLanguage.Russian, AppLanguage.of(null))
    }
}
