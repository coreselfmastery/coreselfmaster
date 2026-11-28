package com.core.selfmastery.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.core.selfmastery.feature.analytics.AnalyticsScreen
import com.core.selfmastery.feature.breathing.BreathingScreen
import com.core.selfmastery.feature.discipline.DisciplineScreen
import com.core.selfmastery.feature.discipline.EmergencyScreen
import com.core.selfmastery.feature.fitness.FitnessScreen
import com.core.selfmastery.feature.fitness.WorkoutScreen
import com.core.selfmastery.feature.home.HomeScreen
import com.core.selfmastery.feature.hydration.HydrationScreen
import com.core.selfmastery.feature.journal.JournalScreen
import com.core.selfmastery.feature.library.LibraryScreen
import com.core.selfmastery.feature.meditation.MeditationScreen
import com.core.selfmastery.feature.music.MusicScreen
import com.core.selfmastery.feature.nutrition.NutritionScreen
import com.core.selfmastery.feature.search.SearchScreen
import com.core.selfmastery.feature.settings.SettingsScreen
import com.core.selfmastery.feature.sleep.SleepScreen
import com.core.selfmastery.feature.tasks.TasksScreen
import com.core.selfmastery.feature.wellness.WellnessScreen

@Composable
fun CsmApp(
    pendingRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }

    val navigate: (String) -> Unit = { route ->
        val topLevel = Destinations.topLevel.contains(route.substringBefore('?'))
        navController.navigate(route) {
            if (topLevel) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // A widget (or any external launch) asked for a specific screen.
    LaunchedEffect(pendingRoute) {
        val route = pendingRoute ?: return@LaunchedEffect
        if (Destinations.knownRoutes.contains(route.substringBefore('?'))) {
            navigate(route)
        }
        onRouteConsumed()
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    TopLevelDestination.entries.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigate(dest.route) },
                            icon = {
                                Icon(
                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(160)) },
        ) {
            composable(Destinations.HOME) {
                HomeScreen(
                    onNavigate = navigate,
                )
            }
            composable(Destinations.DISCIPLINE) {
                DisciplineScreen(onNavigate = navigate)
            }
            composable(Destinations.FITNESS) {
                FitnessScreen(onNavigate = navigate)
            }
            composable(Destinations.WELLNESS) {
                WellnessScreen(onNavigate = navigate)
            }
            composable(Destinations.LIBRARY) {
                LibraryScreen(onNavigate = navigate)
            }
            composable(Destinations.TASKS) {
                TasksScreen(onNavigate = navigate)
            }
            composable(Destinations.JOURNAL) {
                JournalScreen(onNavigate = navigate)
            }
            composable(Destinations.EMERGENCY) {
                EmergencyScreen(onNavigate = navigate)
            }
            composable(
                route = Destinations.BREATHING + "?technique={technique}",
                arguments = listOf(
                    navArgument("technique") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                ),
            ) { entry ->
                BreathingScreen(
                    initialTechniqueId = entry.arguments?.getString("technique").orEmpty(),
                    onNavigate = navigate,
                )
            }
            composable(Destinations.MEDITATION) {
                MeditationScreen(onNavigate = navigate)
            }
            composable(Destinations.HYDRATION) {
                HydrationScreen(onNavigate = navigate)
            }
            composable(Destinations.NUTRITION) {
                NutritionScreen(onNavigate = navigate)
            }
            composable(Destinations.SLEEP) {
                SleepScreen(onNavigate = navigate)
            }
            composable(Destinations.MUSIC) {
                MusicScreen(onNavigate = navigate)
            }
            composable(Destinations.ANALYTICS) {
                AnalyticsScreen(onNavigate = navigate)
            }
            composable(Destinations.SETTINGS) {
                SettingsScreen(onNavigate = navigate)
            }
            composable(Destinations.SEARCH) {
                SearchScreen(onNavigate = navigate)
            }
            composable(Destinations.WORKOUT) {
                WorkoutScreen(onNavigate = navigate)
            }
            composable(Destinations.SOUNDCAPES) {
                com.core.selfmastery.feature.sounds.SoundscapesScreen(onNavigate = navigate)
            }
            composable(Destinations.FREQUENCIES) {
                com.core.selfmastery.feature.sounds.FrequenciesScreen(onNavigate = navigate)
            }
            composable(Destinations.ALARMS) {
                com.core.selfmastery.feature.alarm.AlarmsScreen(onNavigate = navigate)
            }
            composable(Destinations.REMINDERS) {
                com.core.selfmastery.feature.alarm.RemindersScreen(onNavigate = navigate)
            }
            composable(Destinations.FOCUS) {
                com.core.selfmastery.feature.focus.FocusScreen(onNavigate = navigate)
            }
            composable(Destinations.CORE_AI) {
                com.core.selfmastery.feature.ai.AiConsoleScreen(onNavigate = navigate)
            }
        }
    }
}
