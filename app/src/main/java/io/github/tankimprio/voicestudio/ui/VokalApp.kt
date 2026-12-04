package io.github.tankimprio.voicestudio.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.tankimprio.voicestudio.data.AppSettings
import io.github.tankimprio.voicestudio.ui.navigation.MenuSheet
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.navigation.TopLevelRoutes
import io.github.tankimprio.voicestudio.ui.navigation.VokalBottomBar
import io.github.tankimprio.voicestudio.ui.navigation.VokalSideBar
import io.github.tankimprio.voicestudio.ui.navigation.VokalTopBar
import io.github.tankimprio.voicestudio.ui.screens.generate.PronunciationScreen
import io.github.tankimprio.voicestudio.ui.screens.generate.TextToSpeechScreen
import io.github.tankimprio.voicestudio.ui.screens.home.HomeScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.DiagnosticsScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.HelpScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.ModelDetailsScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.ModelManagerScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.PrivacyScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.ReportProblemScreen
import io.github.tankimprio.voicestudio.ui.screens.manage.StorageScreen
import io.github.tankimprio.voicestudio.ui.screens.projects.HistoryScreen
import io.github.tankimprio.voicestudio.ui.screens.projects.ProjectEditorScreen
import io.github.tankimprio.voicestudio.ui.screens.projects.ProjectsScreen
import io.github.tankimprio.voicestudio.ui.screens.settings.SettingsScreen
import io.github.tankimprio.voicestudio.ui.screens.studio.AudioStudioScreen
import io.github.tankimprio.voicestudio.ui.screens.voices.MyVoicesScreen
import io.github.tankimprio.voicestudio.ui.screens.voices.VoiceDesignerScreen
import io.github.tankimprio.voicestudio.ui.screens.welcome.WelcomeScreen

/** Screens wider than this get the persistent side bar instead of the bottom bar. */
private const val WIDE_LAYOUT_MIN_DP = 840

@Composable
fun VokalApp(
    settings: AppSettings,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onFinishOnboarding: () -> Unit,
) {
    if (!settings.onboardingComplete) {
        WelcomeScreen(settings = settings, onGetStarted = onFinishOnboarding)
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val wide = LocalConfiguration.current.screenWidthDp >= WIDE_LAYOUT_MIN_DP
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val navigator = remember(navController) { AppNavigator(navController) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            VokalTopBar(
                showBack = currentRoute != null && currentRoute !in TopLevelRoutes,
                onBack = { navController.navigateUp() },
                isDark = isDark,
                onToggleTheme = onToggleTheme,
                showMenu = !wide,
                onOpenMenu = { menuOpen = true },
            )
        },
        bottomBar = {
            if (!wide) VokalBottomBar(currentRoute = currentRoute, onNavigate = navigator::open)
        },
    ) { innerPadding ->
        Row(modifier = Modifier.padding(innerPadding)) {
            if (wide) {
                VokalSideBar(currentRoute = currentRoute, onNavigate = navigator::open)
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            VokalNavHost(navController, navigator, Modifier.fillMaxSize())
        }
    }

    if (menuOpen) {
        MenuSheet(
            currentRoute = currentRoute,
            onNavigate = { route ->
                menuOpen = false
                navigator.open(route)
            },
            onDismiss = { menuOpen = false },
        )
    }
}

/** Navigation rules: top-level tabs keep their own state; other screens stack normally. */
class AppNavigator(private val navController: NavHostController) {
    fun open(route: String) {
        if (route in TopLevelRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    fun back() {
        navController.navigateUp()
    }
}

@Composable
private fun VokalNavHost(navController: NavHostController, nav: AppNavigator, modifier: Modifier) {
    NavHost(navController = navController, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) { HomeScreen(onOpen = nav::open) }
        composable(Routes.GENERATE) { TextToSpeechScreen(onOpen = nav::open) }
        composable(Routes.MY_VOICES) { MyVoicesScreen(onOpen = nav::open) }
        composable(Routes.PROJECTS) { ProjectsScreen(onOpen = nav::open) }
        composable(Routes.SETTINGS) { SettingsScreen(onOpen = nav::open) }

        composable(Routes.VOICE_DESIGNER) { VoiceDesignerScreen(onOpen = nav::open) }
        composable(Routes.AUDIO_STUDIO) { AudioStudioScreen(onOpen = nav::open) }
        composable(Routes.HISTORY) { HistoryScreen(onOpen = nav::open) }
        composable(Routes.PRONUNCIATION) { PronunciationScreen() }
        composable(
            Routes.PROJECT_EDITOR,
            arguments = listOf(navArgument(Routes.ARG_PROJECT_ID) { type = NavType.LongType }),
        ) { entry ->
            ProjectEditorScreen(
                projectId = entry.arguments?.getLong(Routes.ARG_PROJECT_ID) ?: 0L,
                onOpen = nav::open,
                onClose = nav::back,
            )
        }
        composable(Routes.MODEL_MANAGER) { ModelManagerScreen(onOpen = nav::open) }
        composable(
            Routes.MODEL_DETAILS,
            arguments = listOf(navArgument(Routes.ARG_ENGINE_ID) { type = NavType.StringType }),
        ) { entry ->
            ModelDetailsScreen(engineId = entry.arguments?.getString(Routes.ARG_ENGINE_ID), onBack = nav::back)
        }
        composable(Routes.STORAGE) { StorageScreen() }
        composable(Routes.PRIVACY) { PrivacyScreen() }
        composable(Routes.HELP) { HelpScreen() }
        composable(Routes.REPORT) { ReportProblemScreen() }
        composable(Routes.DIAGNOSTICS) { DiagnosticsScreen() }
    }
}
