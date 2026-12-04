package io.github.tankimprio.voicestudio.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.github.tankimprio.voicestudio.data.db.VokalDatabase

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")

/** Creates and holds the app's shared objects (manual dependency injection). Everything is lazy. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val userPreferences: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext.userPreferencesDataStore)
    }

    val languageController: AppLanguageController by lazy { AppLanguageController() }

    val database: VokalDatabase by lazy { VokalDatabase.create(appContext) }

    val deviceInfo: DeviceInfoProvider by lazy { DeviceInfoProvider(appContext) }
}
