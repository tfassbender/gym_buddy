package com.tfassbender.gymbuddy.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tfassbender.gymbuddy.R
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable object PlansRoute
@Serializable object ExercisesRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute

/** The four top-level tabs of the bottom bar (mockup phone-01). */
private enum class TopLevelTab(val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, val icon: ImageVector) {
    PLANS(PlansRoute, PlansRoute::class, R.string.tab_plans, Icons.AutoMirrored.Filled.List),
    EXERCISES(ExercisesRoute, ExercisesRoute::class, R.string.tab_exercises, Icons.Filled.FitnessCenter),
    HISTORY(HistoryRoute, HistoryRoute::class, R.string.tab_history, Icons.Filled.History),
    SETTINGS(SettingsRoute, SettingsRoute::class, R.string.tab_settings, Icons.Filled.Tune),
}

@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                TopLevelTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute(tab.routeClass) == true,
                        onClick = {
                            navController.navigate(tab.route) {
                                // Standard bottom-bar behavior: one back stack per tab, no duplicates.
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(navController, startDestination = PlansRoute, modifier = Modifier.padding(innerPadding)) {
            composable<PlansRoute> { PlaceholderScreen(R.string.tab_plans) }
            composable<ExercisesRoute> { PlaceholderScreen(R.string.tab_exercises) }
            composable<HistoryRoute> { PlaceholderScreen(R.string.tab_history) }
            composable<SettingsRoute> { PlaceholderScreen(R.string.tab_settings) }
        }
    }
}

/** Stands in for the real screens until milestone 2. */
@Composable
private fun PlaceholderScreen(@StringRes title: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
    }
}
