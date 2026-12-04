package io.github.tankimprio.voicestudio.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.tankimprio.voicestudio.R

/** The five bottom-navigation sections (spec section 11). */
enum class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home),
    GENERATE("generate", R.string.nav_generate, Icons.Filled.PlayArrow),
    MY_VOICES("my_voices", R.string.nav_my_voices, Icons.Filled.Face),
    PROJECTS("projects", R.string.nav_projects, Icons.AutoMirrored.Filled.List),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings),
}
