package io.github.tankimprio.voicestudio.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.tankimprio.voicestudio.data.AppSettings
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.navigation.MenuSheet
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.navigation.TopLevelRoutes
import io.github.tankimprio.voicestudio.ui.navigation.VokalBottomBar
import io.github.tankimprio.voicestudio.ui.navigation.VokalSideBar
import io.github.tankimprio.voicestudio.ui.navigation.VokalTopBar
import io.github.tankimprio.voicestudio.ui.screens.generate.PronunciationScreen
import io.github.tankimprio.voicestudio.ui.screens.generate.GenerateChoiceScreen
import io.github.tankimprio.voicestudio.ui.screens.generate.KaggleRunScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.AccountsScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.BanglaSetupScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.ColabSetupScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.ConnectColabScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.ConnectHuggingFaceScreen
import io.github.tankimprio.voicestudio.ui.screens.accounts.ConnectKaggleScreen
import io.github.tankimprio.voicestudio.ui.screens.generate.StudioScreen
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
import io.github.tankimprio.voicestudio.ui.screens.record.ChoosePackageScreen
import io.github.tankimprio.voicestudio.ui.screens.record.ConsentScreen
import io.github.tankimprio.voicestudio.ui.screens.record.CreateVoiceScreen
import io.github.tankimprio.voicestudio.ui.screens.record.MicrophoneTestScreen
import io.github.tankimprio.voicestudio.ui.screens.record.RecordingLanguageScreen
import io.github.tankimprio.voicestudio.ui.screens.record.ReferenceScreen
import io.github.tankimprio.voicestudio.ui.screens.record.RoomSoundScreen
import io.github.tankimprio.voicestudio.ui.screens.record.SessionScreen
import io.github.tankimprio.voicestudio.ui.screens.record.VoiceProgressScreen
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

    // Pick up Kaggle work from before the app was closed: each runner looks for a finished result at once.
    val container = appContainer()
    LaunchedEffect(Unit) {
        container.kaggleRunner
        container.banglaSetup
        container.voiceCreation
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
        if (route == Routes.HOME) {
            // Home is the start screen: go back to it instead of restoring an old saved stack,
            // which could leave the previous tab on screen.
            val popped = navController.popBackStack(Routes.HOME, inclusive = false, saveState = true)
            if (!popped) {
                navController.navigate(Routes.HOME) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        } else if (route == Routes.GENERATE) {
            // Generate always starts at the choice between "On this phone" and Studio.
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        } else if (route in TopLevelRoutes) {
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

    /** A fresh Generate screen (for "Make another"), with Back leading to the Generate choice. */
    fun freshFromGenerate(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.GENERATE)
            launchSingleTop = true
        }
    }

    /** Opens [route] in place of the current screen, so Back skips the finished step. */
    fun replace(route: String) {
        val current = navController.currentDestination?.id
        navController.navigate(route) {
            if (current != null) popUpTo(current) { inclusive = true }
            launchSingleTop = true
        }
    }

    /** Leaves the voice setup steps (language, package, consent) once the voice exists. */
    fun finishVoiceSetup(route: String) {
        // The setup started either at "language" or at "language for a chosen package".
        // getBackStackEntry is public and throws when the route is not on the back stack.
        val first = if (runCatching { navController.getBackStackEntry(Routes.VOICE_LANGUAGE_FOR) }.isSuccess) {
            Routes.VOICE_LANGUAGE_FOR
        } else {
            Routes.VOICE_LANGUAGE
        }
        navController.navigate(route) {
            popUpTo(first) { inclusive = true }
            launchSingleTop = true
        }
    }
}

@Composable
private fun VokalNavHost(navController: NavHostController, nav: AppNavigator, modifier: Modifier) {
    NavHost(navController = navController, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) { HomeScreen(onOpen = nav::open) }
        composable(Routes.GENERATE) { GenerateChoiceScreen(onOpen = nav::open) }
        composable(Routes.GENERATE_PHONE) { TextToSpeechScreen(onOpen = nav::open) }
        composable(Routes.GENERATE_STUDIO) { StudioScreen(onOpen = nav::open) }
        composable(Routes.GENERATE_KAGGLE_SETUP) {
            val runner = appContainer().kaggleRunner
            ConnectKaggleScreen(startAtKey = false, onFinished = { continueStudio ->
                if (continueStudio) {
                    runner.startPrepared()
                    nav.replace(Routes.GENERATE_KAGGLE_RUN)
                } else {
                    nav.back()
                }
            })
        }
        composable(Routes.GENERATE_KAGGLE_RUN) {
            KaggleRunScreen(onOpen = nav::open, onAnother = { nav.freshFromGenerate(Routes.GENERATE_STUDIO) })
        }
        composable(Routes.ACCOUNTS) { AccountsScreen(onOpen = nav::open) }
        composable(Routes.CONNECT_KAGGLE) { ConnectKaggleScreen(startAtKey = false, onFinished = { nav.back() }) }
        composable(Routes.CONNECT_KAGGLE_KEY) { ConnectKaggleScreen(startAtKey = true, onFinished = { nav.back() }) }
        composable(Routes.CONNECT_HUGGING_FACE) { ConnectHuggingFaceScreen(onOpen = nav::open, onFinished = nav::back) }
        composable(Routes.CONNECT_COLAB) { ConnectColabScreen(onFinished = nav::back) }
        composable(Routes.BANGLA_SETUP) { BanglaSetupScreen(onOpen = nav::open, onDone = nav::back) }
        composable(Routes.BANGLA_COLAB) { ColabSetupScreen(onOpen = nav::open, onDone = nav::back) }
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
        voiceGraph(nav)
        composable(Routes.STORAGE) { StorageScreen() }
        composable(Routes.PRIVACY) { PrivacyScreen() }
        composable(Routes.HELP) { HelpScreen() }
        composable(Routes.REPORT) { ReportProblemScreen() }
        composable(Routes.DIAGNOSTICS) { DiagnosticsScreen() }
    }
}

/** Personal voice recording: language → package → consent → microphone → reference → sessions. */
private fun NavGraphBuilder.voiceGraph(nav: AppNavigator) {
    val voiceArg = listOf(navArgument(Routes.ARG_VOICE_ID) { type = NavType.LongType })
    fun NavBackStackEntry.voiceId() = arguments?.getLong(Routes.ARG_VOICE_ID) ?: 0L
    fun NavBackStackEntry.language() = RecordingLanguage.fromCode(arguments?.getString(Routes.ARG_LANGUAGE))
    fun NavBackStackEntry.recordingPackage() =
        RecordingPackage.entries.firstOrNull { it.name == arguments?.getString(Routes.ARG_PACKAGE) }

    composable(Routes.VOICE_LANGUAGE) {
        RecordingLanguageScreen(onBack = nav::back, onContinue = { nav.open(Routes.voicePackage(it.code)) })
    }
    composable(
        Routes.VOICE_LANGUAGE_FOR,
        arguments = listOf(navArgument(Routes.ARG_PACKAGE) { type = NavType.StringType }),
    ) { entry ->
        val pkg = entry.recordingPackage()
        if (pkg == null) {
            LaunchedEffect(Unit) { nav.back() }
        } else {
            // The package came from its Start button: language, then straight to consent.
            RecordingLanguageScreen(onBack = nav::back, onContinue = { nav.open(Routes.voiceConsent(it.code, pkg.name)) })
        }
    }
    composable(
        Routes.VOICE_PACKAGE,
        arguments = listOf(navArgument(Routes.ARG_LANGUAGE) { type = NavType.StringType }),
    ) { entry ->
        val language = entry.language()
        if (language == null) {
            LaunchedEffect(Unit) { nav.back() }
        } else {
            ChoosePackageScreen(
                onBack = nav::back,
                onContinue = { nav.open(Routes.voiceConsent(language.code, it.name)) },
            )
        }
    }
    composable(
        Routes.VOICE_CONSENT,
        arguments = listOf(
            navArgument(Routes.ARG_LANGUAGE) { type = NavType.StringType },
            navArgument(Routes.ARG_PACKAGE) { type = NavType.StringType },
        ),
    ) { entry ->
        val language = entry.language()
        val pkg = entry.recordingPackage()
        if (language == null || pkg == null) {
            LaunchedEffect(Unit) { nav.back() }
        } else {
            ConsentScreen(
                language = language,
                pkg = pkg,
                onBack = nav::back,
                onCreated = { id -> nav.finishVoiceSetup(Routes.voiceMicrophone(id)) },
            )
        }
    }
    composable(Routes.VOICE_MICROPHONE, arguments = voiceArg) { entry ->
        val id = entry.voiceId()
        MicrophoneTestScreen(voiceId = id, onBack = nav::back, onContinue = { nav.replace(Routes.voiceReference(id)) })
    }
    composable(Routes.VOICE_REFERENCE, arguments = voiceArg) { entry ->
        val id = entry.voiceId()
        ReferenceScreen(voiceId = id, onBack = nav::back, onContinue = { nav.replace(Routes.voiceRoom(id)) })
    }
    composable(Routes.VOICE_ROOM, arguments = voiceArg) { entry ->
        val id = entry.voiceId()
        RoomSoundScreen(
            voiceId = id,
            onBack = nav::back,
            // A finished voice opened this from its progress page: go back there. Otherwise record sessions.
            onContinue = { complete -> if (complete) nav.back() else nav.replace(Routes.voiceSession(id)) },
        )
    }
    composable(Routes.VOICE_CREATE, arguments = voiceArg) { entry ->
        CreateVoiceScreen(voiceId = entry.voiceId(), onOpen = nav::open, onBack = nav::back)
    }
    composable(Routes.VOICE_SESSION, arguments = voiceArg) { entry ->
        val id = entry.voiceId()
        SessionScreen(
            voiceId = id,
            onExit = { nav.replace(Routes.voiceProgress(id)) },
            onCreate = { nav.replace(Routes.voiceCreate(id)) },
        )
    }
    composable(Routes.VOICE_PROGRESS, arguments = voiceArg) { entry ->
        VoiceProgressScreen(
            voiceId = entry.voiceId(),
            onOpen = nav::open,
            onHome = { nav.open(Routes.HOME) },
            onDeleted = nav::back,
        )
    }
}
