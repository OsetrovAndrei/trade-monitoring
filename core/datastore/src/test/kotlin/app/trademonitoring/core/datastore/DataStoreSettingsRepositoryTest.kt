package app.trademonitoring.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.trademonitoring.core.domain.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After
    fun tearDown() = scope.cancel()

    private fun repo(file: File = File(tmp.root, "settings.preferences_pb")) =
        DataStoreSettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })

    @Test
    fun `a fresh store reads the defaults with russian content off`() = runBlocking<Unit> {
        val settings = repo().settings.first()
        assertEquals(AppSettings(), settings)
        assertFalse(settings.showRussianContent)
    }

    @Test
    fun `values are saved and read back`() = runBlocking<Unit> {
        val repo = repo()
        repo.setThemeId("focus")
        repo.setShowRussianContent(true)
        assertTrue(repo.setServerUrl("tm.example.com/"))
        repo.setAccessToken("  secret ")
        repo.setLessEffects(true)
        repo.setHidePanesInLowSlots(false)

        assertEquals(
            AppSettings(
                themeId = "focus",
                showRussianContent = true,
                serverUrl = "http://tm.example.com",
                accessToken = "secret",
                lessEffects = true,
                hidePanesInLowSlots = false,
            ),
            repo.settings.first(),
        )
    }

    @Test
    fun `address and token are saved together, or neither`() = runBlocking<Unit> {
        val repo = repo()
        assertFalse(repo.setServerAccess("http://ok", "bad token"))
        assertEquals(AppSettings(), repo.settings.first())
        assertTrue(repo.setServerAccess("ok:8080", " t0k "))
        assertEquals("http://ok:8080", repo.settings.first().serverUrl)
        assertEquals("t0k", repo.settings.first().accessToken)
    }

    @Test
    fun `an invalid server address is refused and the old one is kept`() = runBlocking<Unit> {
        val repo = repo()
        assertFalse(repo.setServerUrl("ftp://nope"))
        assertEquals(AppSettings.DEFAULT_SERVER_URL, repo.settings.first().serverUrl)
    }
}
