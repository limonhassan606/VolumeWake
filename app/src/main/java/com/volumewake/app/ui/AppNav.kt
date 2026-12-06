package com.volumewake.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.volumewake.app.R
import com.volumewake.app.ui.screens.AboutScreen
import com.volumewake.app.ui.screens.AppearanceScreen
import com.volumewake.app.ui.screens.BackupMethodsScreen
import com.volumewake.app.ui.screens.HomeScreen
import com.volumewake.app.ui.screens.MoreScreen
import com.volumewake.app.ui.screens.SetupGuideScreen
import com.volumewake.app.ui.screens.TriggersScreen
import com.volumewake.app.ui.screens.TroubleshootingScreen
import com.volumewake.app.ui.viewmodel.SettingsViewModel
import com.volumewake.app.ui.viewmodel.StatusViewModel

private object Routes {
    const val HOME = "home"
    const val TRIGGERS = "triggers"
    const val BACKUP = "backup"
    const val APPEARANCE = "appearance"
    const val MORE = "more"
    const val SETUP = "setup"
    const val TROUBLE = "trouble"
    const val ABOUT = "about"
    const val SETUP_PAGE_ARG = "page"
    const val SETUP_PATTERN = "setup?page={page}"
}

private data class TopLevel(val route: String, val labelRes: Int, val icon: ImageVector)

private val TOP_LEVEL = listOf(
    TopLevel(Routes.HOME, R.string.nav_home, Icons.Rounded.Home),
    TopLevel(Routes.TRIGGERS, R.string.nav_triggers, Icons.Rounded.PowerSettingsNew),
    TopLevel(Routes.BACKUP, R.string.nav_backup, Icons.Rounded.Sensors),
    TopLevel(Routes.APPEARANCE, R.string.nav_appearance, Icons.Rounded.Palette),
    TopLevel(Routes.MORE, R.string.nav_more, Icons.Rounded.MoreHoriz),
)

/** App shell: bottom navigation for the five main screens + detail screens (setup, troubleshooting, about). */
@Composable
fun AppNav(startRoute: String? = null) {
    val navController = rememberNavController()
    val settingsVm: SettingsViewModel = viewModel()
    val statusVm: StatusViewModel = viewModel()

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = TOP_LEVEL.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    TOP_LEVEL.forEach { item ->
                        val label = stringResource(item.labelRes)
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { navController.navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = label) },
                            label = { Text(label) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startRoute ?: Routes.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 24 } },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(140)) },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    settingsVm = settingsVm,
                    statusVm = statusVm,
                    onOpenSetup = { navController.navigate("setup?page=0") },
                    onOpenTest = { navController.navigate("setup?page=7") },
                    onOpenTriggers = { navController.navigateTopLevel(Routes.TRIGGERS) },
                )
            }
            composable(Routes.TRIGGERS) { TriggersScreen(settingsVm, statusVm) }
            composable(Routes.BACKUP) { BackupMethodsScreen(settingsVm) }
            composable(Routes.APPEARANCE) { AppearanceScreen(settingsVm) }
            composable(Routes.MORE) {
                MoreScreen(
                    settingsVm = settingsVm,
                    statusVm = statusVm,
                    onOpenSetup = { navController.navigate("setup?page=0") },
                    onOpenTrouble = { navController.navigate(Routes.TROUBLE) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                )
            }
            composable(
                route = Routes.SETUP_PATTERN,
                arguments = listOf(
                    navArgument(Routes.SETUP_PAGE_ARG) {
                        type = NavType.IntType
                        defaultValue = 0
                    },
                ),
            ) { entry ->
                SetupGuideScreen(
                    settingsVm = settingsVm,
                    statusVm = statusVm,
                    initialPage = entry.arguments?.getInt(Routes.SETUP_PAGE_ARG) ?: 0,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.TROUBLE) {
                TroubleshootingScreen(
                    settingsVm = settingsVm,
                    statusVm = statusVm,
                    onBack = { navController.popBackStack() },
                    onOpenSetup = { navController.navigate("setup?page=0") },
                )
            }
            composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
