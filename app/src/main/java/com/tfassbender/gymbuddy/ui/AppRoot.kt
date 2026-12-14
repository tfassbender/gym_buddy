package com.tfassbender.gymbuddy.ui

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tfassbender.gymbuddy.GymBuddyApp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.exercises.ExerciseEditScreen
import com.tfassbender.gymbuddy.ui.history.HistoryScreen
import com.tfassbender.gymbuddy.ui.history.SessionDetailScreen
import com.tfassbender.gymbuddy.ui.exercises.ExerciseListScreen
import com.tfassbender.gymbuddy.ui.plans.PlanDetailScreen
import com.tfassbender.gymbuddy.ui.plans.PlanListScreen
import com.tfassbender.gymbuddy.ui.settings.SettingsScreen
import com.tfassbender.gymbuddy.ui.workout.WorkoutEndScreen
import com.tfassbender.gymbuddy.ui.workout.WorkoutScreen
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

@Serializable object PlansRoute
@Serializable object ExercisesRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute
@Serializable data class PlanDetailRoute(val planId: String)
@Serializable object WorkoutRoute
@Serializable data class SessionDetailRoute(val sessionId: String)
@Serializable data class WorkoutEndRoute(val sessionId: String)
/** [exerciseId] null = create a new exercise. */
@Serializable data class ExerciseEditRoute(val exerciseId: String? = null)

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
    val destination = backStackEntry?.destination
    // Full screens without the bottom bar: editing an exercise (own save button) and the workout itself.
    val showBottomBar = listOf(ExerciseEditRoute::class, WorkoutRoute::class, WorkoutEndRoute::class)
        .none { destination?.hasRoute(it) == true }
    OpenRunningWorkout(navController)

    // No insets here: each screen handles the status bar itself (screens with a top bar via their own Scaffold).
    Scaffold(
        bottomBar = { if (showBottomBar) BottomBar(navController, destination) },
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        // No transition animation: the default cross-fade felt sluggish, the next screen just appears.
        NavHost(
            navController,
            startDestination = PlansRoute,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable<PlansRoute> {
                PlanListScreen(
                    onOpen = { navController.navigate(PlanDetailRoute(it)) },
                    onOpenWorkout = { navController.navigate(WorkoutRoute) { launchSingleTop = true } },
                )
            }
            composable<WorkoutRoute> {
                WorkoutScreen(
                    onEnded = { sessionId ->
                        navController.navigate(WorkoutEndRoute(sessionId)) { popUpTo(PlansRoute) }
                    },
                    onGone = { navController.popBackStack(PlansRoute, inclusive = false) },
                )
            }
            composable<WorkoutEndRoute> { entry ->
                WorkoutEndScreen(entry.toRoute<WorkoutEndRoute>().sessionId, onDone = { navController.popBackStack(PlansRoute, inclusive = false) })
            }
            composable<PlanDetailRoute> { entry ->
                PlanDetailScreen(
                    planId = entry.toRoute<PlanDetailRoute>().planId,
                    onBack = { navController.popBackStack() },
                    onCreateExercise = { navController.navigate(ExerciseEditRoute()) },
                    onWorkoutStarted = { navController.navigate(WorkoutRoute) { popUpTo(PlansRoute) } },
                )
            }
            composable<ExercisesRoute> {
                ExerciseListScreen(
                    onOpen = { navController.navigate(ExerciseEditRoute(it)) },
                    onCreate = { navController.navigate(ExerciseEditRoute()) },
                )
            }
            composable<ExerciseEditRoute> { entry ->
                ExerciseEditScreen(entry.toRoute<ExerciseEditRoute>().exerciseId, onDone = { navController.popBackStack() })
            }
            composable<HistoryRoute> { HistoryScreen(onOpen = { navController.navigate(SessionDetailRoute(it)) }) }
            composable<SessionDetailRoute> { entry ->
                SessionDetailScreen(entry.toRoute<SessionDetailRoute>().sessionId, onBack = { navController.popBackStack() })
            }
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}

@Composable
private fun BottomBar(navController: NavHostController, destination: NavDestination?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        TopLevelTab.entries.forEach { tab ->
            NavigationBarItem(
                // hierarchy: a plan detail opened from the plans tab keeps the tab selected.
                selected = destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true ||
                    (tab == TopLevelTab.PLANS && destination?.hasRoute(PlanDetailRoute::class) == true) ||
                    (tab == TopLevelTab.HISTORY && destination?.hasRoute(SessionDetailRoute::class) == true),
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
}

/**
 * Recovery: when the app starts while a workout is running (closed, killed or restarted), it opens
 * the workout right away. Forgotten workouts are ended first (3 h without input).
 */
@Composable
private fun OpenRunningWorkout(navController: NavHostController) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val workouts = (context.applicationContext as GymBuddyApp).container.workoutRepository
        workouts.finishStaleWorkouts()
        if (workouts.running.first() != null) navController.navigate(WorkoutRoute) { launchSingleTop = true }
    }
}
