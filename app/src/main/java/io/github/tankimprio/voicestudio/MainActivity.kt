package io.github.tankimprio.voicestudio

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.data.AppSettings
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.ui.VokalApp
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme
import io.github.tankimprio.voicestudio.ui.theme.isDark
import kotlinx.coroutines.launch

/**
 * Single activity. AppCompatActivity is used so the in-app language switch
 * (AndroidX per-app locales) works on Android 8 and newer.
 */
class MainActivity : AppCompatActivity() {

    @Volatile
    private var settingsLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Keep the splash only until saved settings are read (no artificial delay, no flicker).
        splash.setKeepOnScreenCondition { !settingsLoaded }

        val container = (application as VokalApplication).container

        setContent {
            val settings: AppSettings? by container.userPreferences.settings
                .collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: return@setContent
            settingsLoaded = true

            val darkTheme = current.theme.isDark()
            val scope = rememberCoroutineScope()

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                )
                onDispose {}
            }

            val baseDensity = LocalDensity.current
            val density = if (current.largeText) {
                Density(baseDensity.density, baseDensity.fontScale * LARGE_TEXT_FACTOR)
            } else {
                baseDensity
            }

            CompositionLocalProvider(LocalDensity provides density) {
                VokalTheme(darkTheme = darkTheme) {
                    VokalApp(
                        settings = current,
                        isDark = darkTheme,
                        onToggleTheme = {
                            scope.launch {
                                container.userPreferences.setTheme(
                                    if (darkTheme) ThemePreference.LIGHT else ThemePreference.DARK,
                                )
                            }
                        },
                        onFinishOnboarding = {
                            scope.launch { container.userPreferences.setOnboardingComplete() }
                        },
                    )
                }
            }
        }
    }

    private companion object {
        /** "Larger text" setting: 15 % bigger on top of the phone's own font size. */
        const val LARGE_TEXT_FACTOR = 1.15f
    }
}
