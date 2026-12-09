package app.trademonitoring.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import app.trademonitoring.core.domain.settings.SettingsRepository
import app.trademonitoring.core.navigation.SelectedTheme
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Binds the settings store and, for the app shell (0.1), the selected theme. */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun settingsRepository(@ApplicationContext context: Context): SettingsRepository =
        DataStoreSettingsRepository(context.settingsDataStore)

    @Provides
    @Singleton
    fun selectedTheme(settings: SettingsRepository): SelectedTheme =
        SelectedTheme { settings.settings.map { it.themeId } }
}
