package io.github.tankimprio.voicestudio

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.ui.VokalApp
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme
import io.github.tankimprio.voicestudio.ui.theme.isDark

/**
 * Single activity. AppCompatActivity is used so the in-app language switch
 * (AndroidX per-app locales) works on Android 8 and newer.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // No artificial delay: dismissed as soon as the first frame is ready.
        super.onCreate(savedInstanceState)

        val container = (application as VokalApplication).container

        setContent {
            val themePreference by container.userPreferencesRepository.themePreference
                .collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)
            val darkTheme = themePreference.isDark()

            // Match status/navigation bar icons to the chosen theme.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        LIGHT_SCRIM,
                        DARK_SCRIM,
                    ) { darkTheme },
                )
                onDispose {}
            }

            VokalTheme(darkTheme = darkTheme) {
                VokalApp(container = container)
            }
        }
    }

    private companion object {
        val LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
