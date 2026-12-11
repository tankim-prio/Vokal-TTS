package io.github.tankimprio.voicestudio.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons

/** Every navigable screen. Routes are plain strings to keep navigation dependency-free. */
object Routes {
    const val HOME = "home"
    const val GENERATE = "generate"
    const val GENERATE_PHONE = "generate/phone"
    const val GENERATE_STUDIO = "generate/studio"
    const val GENERATE_KAGGLE_SETUP = "generate/kaggle-setup"
    const val GENERATE_KAGGLE_RUN = "generate/kaggle-run"
    const val ACCOUNTS = "accounts"
    const val CONNECT_KAGGLE = "accounts/kaggle"
    const val CONNECT_KAGGLE_KEY = "accounts/kaggle-key"
    const val CONNECT_HUGGING_FACE = "accounts/huggingface"
    const val CONNECT_COLAB = "accounts/colab"
    const val BANGLA_SETUP = "accounts/bangla-setup"
    const val BANGLA_COLAB = "accounts/bangla-colab"
    const val MY_VOICES = "my_voices"
    const val PROJECTS = "projects"
    const val SETTINGS = "settings"

    const val VOICE_DESIGNER = "voice_designer"
    const val AUDIO_STUDIO = "audio_studio"
    const val HISTORY = "history"
    const val PRONUNCIATION = "pronunciation"
    const val PROJECT_EDITOR = "project_editor/{projectId}"
    const val MODEL_MANAGER = "model_manager"
    const val MODEL_DETAILS = "model_details/{engineId}"
    const val STORAGE = "storage"
    const val PRIVACY = "privacy"
    const val HELP = "help"
    const val REPORT = "report"
    const val DIAGNOSTICS = "diagnostics"

    // Personal voice recording flow (designs 03–10).
    const val VOICE_LANGUAGE = "voice_new/language"
    const val VOICE_PACKAGE = "voice_new/package/{language}"
    /** Language for a voice whose package was already chosen (Start on My Voices). */
    const val VOICE_LANGUAGE_FOR = "voice_new/language-for/{package}"
    const val VOICE_CONSENT = "voice_new/consent/{language}/{package}"
    const val VOICE_MICROPHONE = "voice/{voiceId}/microphone"
    const val VOICE_REFERENCE = "voice/{voiceId}/reference"
    const val VOICE_ROOM = "voice/{voiceId}/room"
    const val VOICE_CREATE = "voice/{voiceId}/create"
    const val VOICE_SESSION = "voice/{voiceId}/session"
    const val VOICE_PROGRESS = "voice/{voiceId}"

    const val ARG_PROJECT_ID = "projectId"
    const val ARG_ENGINE_ID = "engineId"
    const val ARG_LANGUAGE = "language"
    const val ARG_PACKAGE = "package"
    const val ARG_VOICE_ID = "voiceId"

    /** projectId 0 creates a new project. */
    fun projectEditor(projectId: Long) = "project_editor/$projectId"
    fun modelDetails(engineId: String) = "model_details/$engineId"
    fun voicePackage(language: String) = "voice_new/package/$language"
    fun voiceLanguageFor(pkg: String) = "voice_new/language-for/$pkg"
    fun voiceConsent(language: String, pkg: String) = "voice_new/consent/$language/$pkg"
    fun voiceMicrophone(voiceId: Long) = "voice/$voiceId/microphone"
    fun voiceReference(voiceId: Long) = "voice/$voiceId/reference"
    fun voiceRoom(voiceId: Long) = "voice/$voiceId/room"
    fun voiceCreate(voiceId: Long) = "voice/$voiceId/create"
    fun voiceSession(voiceId: Long) = "voice/$voiceId/session"
    fun voiceProgress(voiceId: Long) = "voice/$voiceId"

    /** The bottom-bar section a screen belongs to, for highlighting. */
    fun sectionOf(route: String?): String? = when {
        route == null -> null
        route.startsWith("generate/") -> GENERATE
        route == ACCOUNTS || route.startsWith("accounts/") -> SETTINGS
        isVoiceRoute(route) -> MY_VOICES
        else -> route
    }

    /** Screens that belong to the My Voices section, for bottom-bar highlighting. */
    fun isVoiceRoute(route: String?): Boolean =
        route != null && (route.startsWith("voice_new/") || route.startsWith("voice/"))
}

/** A destination shown in the bottom bar, the side bar or the menu. */
data class NavItem(
    val route: String,
    @param:StringRes val label: Int,
    val icon: ImageVector,
    @param:StringRes val subtitle: Int? = null,
)

/** The five bottom-navigation sections (design: Home, Generate, My Voices, My Projects, Settings). */
val BottomNavItems = listOf(
    NavItem(Routes.HOME, R.string.nav_home, VokalIcons.Home),
    NavItem(Routes.GENERATE, R.string.nav_generate, VokalIcons.Waveform),
    NavItem(Routes.MY_VOICES, R.string.nav_my_voices, VokalIcons.Mic),
    NavItem(Routes.PROJECTS, R.string.nav_projects, VokalIcons.Folder),
    NavItem(Routes.SETTINGS, R.string.nav_settings, VokalIcons.Settings),
)

/** "Workspace" group for the menu and the tablet side bar. */
val WorkspaceItems = listOf(
    NavItem(Routes.HOME, R.string.nav_home, VokalIcons.Home),
    NavItem(Routes.GENERATE, R.string.screen_tts_title, VokalIcons.Waveform, R.string.menu_tts_subtitle),
    NavItem(Routes.VOICE_DESIGNER, R.string.screen_designer_title, VokalIcons.Sparkle, R.string.menu_designer_subtitle),
    NavItem(Routes.MY_VOICES, R.string.nav_my_voices, VokalIcons.Mic, R.string.menu_voices_subtitle),
    NavItem(Routes.AUDIO_STUDIO, R.string.screen_studio_title, VokalIcons.Sliders, R.string.menu_studio_subtitle),
    NavItem(Routes.PROJECTS, R.string.nav_projects, VokalIcons.Folder, R.string.menu_projects_subtitle),
    NavItem(Routes.HISTORY, R.string.screen_history_title, VokalIcons.Clock, R.string.menu_history_subtitle),
    NavItem(Routes.PRONUNCIATION, R.string.screen_pronunciation_title, VokalIcons.Book, R.string.menu_pronunciation_subtitle),
)

/** "Manage" group for the menu, Settings and the tablet side bar. */
val ManageItems = listOf(
    NavItem(Routes.ACCOUNTS, R.string.accounts_title, VokalIcons.Shield, R.string.menu_accounts_subtitle),
    NavItem(Routes.MODEL_MANAGER, R.string.screen_models_title, VokalIcons.Chip, R.string.menu_models_subtitle),
    NavItem(Routes.STORAGE, R.string.screen_storage_title, VokalIcons.Storage, R.string.menu_storage_subtitle),
    NavItem(Routes.PRIVACY, R.string.screen_privacy_title, VokalIcons.Shield, R.string.menu_privacy_subtitle),
    NavItem(Routes.HELP, R.string.screen_help_title, VokalIcons.Help, R.string.menu_help_subtitle),
    NavItem(Routes.REPORT, R.string.screen_report_title, VokalIcons.Flag, R.string.menu_report_subtitle),
    NavItem(Routes.DIAGNOSTICS, R.string.screen_diagnostics_title, VokalIcons.Chip, R.string.menu_diagnostics_subtitle),
)

val TopLevelRoutes = BottomNavItems.map { it.route }.toSet()
