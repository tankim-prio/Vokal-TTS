package io.github.tankimprio.voicestudio.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.tankimprio.voicestudio.data.AppContainer
import io.github.tankimprio.voicestudio.ui.navigation.TopLevelDestination
import io.github.tankimprio.voicestudio.ui.screens.GenerateScreen
import io.github.tankimprio.voicestudio.ui.screens.HomeScreen
import io.github.tankimprio.voicestudio.ui.screens.MyVoicesScreen
import io.github.tankimprio.voicestudio.ui.screens.ProjectsScreen
import io.github.tankimprio.voicestudio.ui.settings.SettingsScreen
import io.github.tankimprio.voicestudio.ui.settings.SettingsViewModel

@Composable
fun VokalApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    fun navigateTo(destination: TopLevelDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTo(destination) },
                        // The visible label already names the tab for screen readers.
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                HomeScreen(onOpenSection = ::navigateTo)
            }
            composable(TopLevelDestination.GENERATE.route) { GenerateScreen() }
            composable(TopLevelDestination.MY_VOICES.route) { MyVoicesScreen() }
            composable(TopLevelDestination.PROJECTS.route) { ProjectsScreen() }
            composable(TopLevelDestination.SETTINGS.route) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(container),
                )
                SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
