package com.core.selfmastery.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.ui.graphics.vector.ImageVector

object Destinations {
    // Bottom navigation
    const val HOME = "home"
    const val DISCIPLINE = "discipline"
    const val FITNESS = "fitness"
    const val WELLNESS = "wellness"
    const val LIBRARY = "library"
    const val LIFE = "life"

    /** Pseudo-route: pop the back stack (falls back to Home). Never a real screen. */
    const val BACK = "__back__"
    const val TRAINER = "trainer"

    // Secondary destinations
    const val TASKS = "tasks"
    const val JOURNAL = "journal"
    const val EMERGENCY = "emergency"
    const val BREATHING = "breathing" // ?technique={id}
    const val MEDITATION = "meditation"
    const val HYDRATION = "hydration"
    const val NUTRITION = "nutrition"
    const val SLEEP = "sleep"
    const val MUSIC = "music"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val WORKOUT = "workout"
    const val SOUNDCAPES = "soundscapes"
    const val FREQUENCIES = "frequencies"
    const val ALARMS = "alarms"
    const val REMINDERS = "reminders"
    const val FOCUS = "focus"
    const val CORE_AI = "core_ai"
    const val GALLERY = "gallery"
    const val PERMISSIONS = "permissions"
    const val JAPA = "japa"

    // v1.1 wave 3: camera capture (in-app, fixes the take-photo crash),
    // vision rep counter, goals with make-up-day streaks, map & world.
    const val CAMERA = "camera"
    const val VISION_COUNT = "vision_count"
    const val GOALS = "goals"
    const val MAP = "map"

    // v1.1 wiring fix: these screens existed but were never reachable.
    const val TOOLS = "tools"
    const val BROWSER = "browser"
    const val VAULT = "vault"
    const val CORE_SYSTEMS = "core_systems"

    val topLevel = listOf(HOME, DISCIPLINE, FITNESS, WELLNESS, LIFE, LIBRARY)

    /** Every navigable route — used to validate external (widget) launch requests. */
    val knownRoutes = listOf(
        HOME, DISCIPLINE, FITNESS, WELLNESS, LIBRARY,
        TASKS, JOURNAL, EMERGENCY, BREATHING, MEDITATION, HYDRATION, NUTRITION,
        SLEEP, MUSIC, ANALYTICS, SETTINGS, SEARCH, WORKOUT, SOUNDCAPES,
        FREQUENCIES, ALARMS, REMINDERS, FOCUS, CORE_AI, LIFE, GALLERY, PERMISSIONS, JAPA, TRAINER,
        CAMERA, VISION_COUNT, GOALS, MAP,
        TOOLS, BROWSER, VAULT, CORE_SYSTEMS,
    )

    fun breathing(techniqueId: String? = null): String =
        if (techniqueId == null) BREATHING else "$BREATHING?technique=$techniqueId"

    fun workout(planId: String? = null): String =
        if (planId.isNullOrBlank()) WORKOUT else "$WORKOUT?plan=$planId"
}

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(Destinations.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    DISCIPLINE(Destinations.DISCIPLINE, "Discipline", Icons.Rounded.LocalFireDepartment, Icons.Outlined.LocalFireDepartment),
    FITNESS(Destinations.FITNESS, "Fitness", Icons.Rounded.FitnessCenter, Icons.Outlined.FitnessCenter),
    WELLNESS(Destinations.WELLNESS, "Wellness", Icons.Rounded.Spa, Icons.Outlined.Spa),
    LIFE(Destinations.LIFE, "Life", Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder),
    LIBRARY(Destinations.LIBRARY, "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
}
