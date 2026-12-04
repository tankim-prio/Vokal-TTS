package io.github.tankimprio.voicestudio.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")

/** Creates and holds the app's shared objects (manual dependency injection). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext.userPreferencesDataStore)
    }

    val languageController: AppLanguageController by lazy { AppLanguageController() }
}
