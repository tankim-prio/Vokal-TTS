package io.github.tankimprio.voicestudio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tankimprio.voicestudio.data.ThemePreference

private val LightColors = lightColorScheme(
    primary = VokalBlue,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightOnSurfaceVariant,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = SuccessGreen,
    error = RecordingRed,
    onError = LightOnPrimary,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSecondaryContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainerHigh = LightSurface,
    outline = LightOutlineStrong,
    outlineVariant = LightOutline,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkOnSurfaceVariant,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkSuccess,
    error = DarkRecording,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSecondaryContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainerHigh = DarkSecondaryContainer,
    outline = DarkOutlineStrong,
    outlineVariant = DarkOutline,
)

/** Colours outside the Material scheme: status meanings and the hero banner. */
@Immutable
data class VokalExtraColors(
    val success: Color,
    val warning: Color,
    val recording: Color,
    val hero: Color,
    val onHero: Color,
    val noteBackground: Color,
    val noteAccent: Color,
)

private val LightExtra = VokalExtraColors(
    success = SuccessGreen,
    warning = WarningAmber,
    recording = RecordingRed,
    hero = VokalNavy,
    onHero = Color.White,
    noteBackground = LightPrimaryContainer,
    noteAccent = VokalBlue,
)

private val DarkExtra = VokalExtraColors(
    success = DarkSuccess,
    warning = DarkWarning,
    recording = DarkRecording,
    hero = DarkHero,
    onHero = Color.White,
    noteBackground = DarkPrimaryContainer,
    noteAccent = DarkPrimary,
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtra }

object VokalTheme {
    val extraColors: VokalExtraColors
        @Composable @ReadOnlyComposable get() = LocalExtraColors.current
}

private val VokalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

private val BaseTypography = Typography()

private val VokalTypography = BaseTypography.copy(
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = BaseTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
)

/** Resolves the saved theme choice into light or dark. */
@Composable
fun ThemePreference.isDark(): Boolean = when (this) {
    ThemePreference.SYSTEM -> isSystemInDarkTheme()
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
}

@Composable
fun VokalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Brand colours on purpose (no wallpaper-based dynamic colour) for a consistent identity.
    CompositionLocalProvider(LocalExtraColors provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = VokalTypography,
            shapes = VokalShapes,
            content = content,
        )
    }
}
