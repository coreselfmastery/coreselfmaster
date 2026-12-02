package com.core.selfmastery.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.core.selfmastery.core.design.components.LocalCoreSnackbarHost
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.feature.analytics.AnalyticsScreen
import com.core.selfmastery.feature.breathing.BreathingScreen
import com.core.selfmastery.feature.discipline.DisciplineScreen
import com.core.selfmastery.feature.discipline.EmergencyScreen
import com.core.selfmastery.feature.fitness.FitnessScreen
import com.core.selfmastery.feature.fitness.WorkoutScreen
import com.core.selfmastery.feature.home.HomeScreen
import com.core.selfmastery.feature.hydration.HydrationScreen
import com.core.selfmastery.feature.journal.JournalScreen
import com.core.selfmastery.feature.life.GalleryScreen
import com.core.selfmastery.feature.life.JapaScreen
import com.core.selfmastery.feature.life.LifeScreen
import com.core.selfmastery.feature.life.PermissionsScreen
import com.core.selfmastery.feature.library.LibraryScreen
import com.core.selfmastery.feature.meditation.MeditationScreen
import com.core.selfmastery.feature.music.MusicScreen
import com.core.selfmastery.feature.nutrition.NutritionScreen
import com.core.selfmastery.feature.search.SearchScreen
import com.core.selfmastery.feature.settings.SettingsScreen
import com.core.selfmastery.feature.sleep.SleepScreen
import com.core.selfmastery.feature.tasks.TasksScreen
import com.core.selfmastery.feature.wellness.WellnessScreen

/**
 * The app shell: a five-destination bottom bar plus the full route graph.
 *
 * Motion policy: screen changes use a short fade with a very small horizontal
 * offset. It reads as "a new page slid in" without the cost of a full shared-axis
 * transform, and it collapses to an instant cut when Reduce motion is on.
 */
@Composable
fun CsmApp(
    pendingRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }
    val motion = LocalCoreMotion.current
    val haptics = rememberCoreHaptics()
    val snackbarHost = remember { SnackbarHostState() }

    val navigate: (String) -> Unit = { route ->
        if (route == Destinations.BACK) {
            // Go back to wherever the person actually came from.
            if (!navController.popBackStack()) {
                navController.navigate(Destinations.HOME) { launchSingleTop = true }
            }
        } else {
            val topLevel = Destinations.topLevel.contains(route.substringBefore('?'))
            navController.navigate(route) {
                if (topLevel) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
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

    val enterMs = motion.ms(220)
    val exitMs = motion.ms(150)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                    ) {
                        TopLevelDestination.entries.forEach { dest ->
                            CoreNavItem(
                                destination = dest,
                                selected = currentRoute == dest.route,
                                onClick = {
                                    haptics.tap()
                                    navigate(dest.route)
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        CompositionLocalProvider(LocalCoreSnackbarHost provides snackbarHost) {
        NavHost(
            navController = navController,
            startDestination = Destinations.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = {
                if (motion.enabled) {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(enterMs)) +
                        slideInHorizontally(animationSpec = androidx.compose.animation.core.tween(enterMs)) { it / 18 }
                } else {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(0))
                }
            },
            exitTransition = {
                fadeOut(animationSpec = androidx.compose.animation.core.tween(exitMs)) +
                    slideOutHorizontally(animationSpec = androidx.compose.animation.core.tween(exitMs)) { -it / 18 }
            },
            popEnterTransition = {
                if (motion.enabled) {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(enterMs)) +
                        slideInHorizontally(animationSpec = androidx.compose.animation.core.tween(enterMs)) { -it / 18 }
                } else {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(0))
                }
            },
            popExitTransition = {
                fadeOut(animationSpec = androidx.compose.animation.core.tween(exitMs)) +
                    slideOutHorizontally(animationSpec = androidx.compose.animation.core.tween(exitMs)) { it / 24 }
            },
        ) {
            composable(Destinations.HOME) {
                HomeScreen(onNavigate = navigate)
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
            composable(Destinations.BREATHING) {
                BreathingScreen(initialTechniqueId = "", onNavigate = navigate)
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
                WorkoutScreen(initialPlanId = "", onNavigate = navigate)
            }
            composable(
                route = Destinations.WORKOUT + "?plan={plan}",
                arguments = listOf(
                    navArgument("plan") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                ),
            ) { entry ->
                WorkoutScreen(
                    initialPlanId = entry.arguments?.getString("plan").orEmpty(),
                    onNavigate = navigate,
                )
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
            composable(Destinations.TRAINER) {
                com.core.selfmastery.feature.fitness.TrainerScreen(onNavigate = navigate)
            }
            composable(Destinations.CORE_AI) {
                com.core.selfmastery.feature.ai.AiConsoleScreen(onNavigate = navigate)
            }
            composable(Destinations.LIFE) {
                LifeScreen(onNavigate = navigate)
            }
            composable(Destinations.GALLERY) { entry ->
                GalleryScreen(
                    onNavigate = navigate,
                    capturedPhotoFlow = entry.savedStateHandle.getStateFlow(KEY_CAPTURED_PHOTO, "").collectAsStateWithLifecycle(),
                    onPhotoResultConsumed = {
                        entry.savedStateHandle[KEY_CAPTURED_PHOTO] = ""
                    },
                )
            }
            composable(Destinations.CAMERA) {
                com.core.selfmastery.feature.life.CameraCaptureScreen(
                    onClose = { path ->
                        if (path != null) {
                            navController.previousBackStackEntry
                                ?.savedStateHandle?.set(KEY_CAPTURED_PHOTO, path)
                        }
                        navigate(com.core.selfmastery.navigation.Destinations.BACK)
                    },
                )
            }
            composable(Destinations.VISION_COUNT) {
                com.core.selfmastery.feature.fitness.VisionRepCounterScreen(
                    onClose = { navigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }
            composable(Destinations.GOALS) {
                com.core.selfmastery.feature.goals.GoalsScreen(
                    onBack = { navigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }
            composable(Destinations.MAP) {
                com.core.selfmastery.feature.map.MapScreen(
                    onBack = { navigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }

            // v1.1 wiring fix: these screens existed as dead code before.
            composable(Destinations.TOOLS) {
                com.core.selfmastery.feature.tools.ToolsScreen(onNavigate = navigate)
            }
            composable(Destinations.BROWSER) {
                com.core.selfmastery.feature.browser.BrowserScreen(onNavigate = navigate)
            }
            composable(Destinations.VAULT) {
                com.core.selfmastery.feature.vault.VaultScreen(onNavigate = navigate)
            }
            composable(Destinations.CORE_SYSTEMS) {
                com.core.selfmastery.feature.settings.CoreSystemsScreen(
                    onBack = { navigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }
            composable(Destinations.PERMISSIONS) {
                PermissionsScreen(onNavigate = navigate)
            }
            composable(Destinations.JAPA) {
                JapaScreen(onNavigate = navigate)
            }
        }
        }
    }
}

/**
 * One bottom-bar destination. The selected icon grows slightly and uses the
 * filled variant; the scale runs on the render thread via graphicsLayer.
 */
@Composable
private fun RowScope.CoreNavItem(
    destination: TopLevelDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val motion = LocalCoreMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 0.94f,
        animationSpec = motion.tweenOf(motion.short),
        label = "navIconScale",
    )
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = destination.label,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            )
        },
        label = {
            Text(
                destination.label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ),
    )
}

/** savedStateHandle key for the photo path returned by the in-app camera. */
private const val KEY_CAPTURED_PHOTO = "captured_photo_path"
