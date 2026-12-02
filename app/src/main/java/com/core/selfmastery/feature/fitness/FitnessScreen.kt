package com.core.selfmastery.feature.fitness

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.WorkoutRepository
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class FitnessViewModel(container: AppContainer) : ViewModel() {
    private val repo: WorkoutRepository = container.workoutRepository

    val history: StateFlow<List<WorkoutSession>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        val Factory = VM.factory { FitnessViewModel(it) }
    }
}

private data class TrainingMode(
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun FitnessScreen(onNavigate: (String) -> Unit) {
    val vm: FitnessViewModel = viewModel(factory = FitnessViewModel.Factory)
    val history by vm.history.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var difficultyFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val toast = com.core.selfmastery.core.design.components.rememberCoreToast()
    // Items before the library header: header, build card, trainer card,
    // plans header, one item per plan, modes header, modes row.
    val libraryIndex = 6 + Plans.ALL.size
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    val visibleExercises = ExerciseLibrary.search(query)
        .filter { categoryFilter == null || it.category == categoryFilter }
        .filter { difficultyFilter == null || it.difficulty == difficultyFilter }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Fitness",
                subtitle = "The body keeps the score.",
            )
        }

        item {
            com.core.selfmastery.core.design.components.CoreClickableCard(
                onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.WORKOUT) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.core.selfmastery.core.design.components.IconBadge(
                        Icons.Outlined.PlayArrow,
                        size = 44.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Build & start workout", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pick movements, set reps and rest — a guided session with a set-by-set timer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            com.core.selfmastery.core.design.components.CoreClickableCard(
                onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.TRAINER) },
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.core.selfmastery.core.design.components.IconBadge(
                        Icons.Outlined.Timer,
                        size = 44.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Trainer: counter & timers", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap-to-count reps with voice, interval rounds for HIIT and holds, and a lap stopwatch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            // v1.1 VISION REP COUNTER: CORE watches through the camera and
            // counts + calls every rep out loud. On-device pose detection.
            com.core.selfmastery.core.design.components.CoreClickableCard(
                onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.VISION_COUNT) },
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.core.selfmastery.core.design.components.IconBadge(
                        Icons.Outlined.Videocam,
                        size = 44.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Vision rep counter", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Point the phone at yourself — CORE sees each rep, counts it and says it " +
                                "out loud. Nothing is recorded or uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { SectionHeader("Guided plans") }
        items(Plans.ALL, key = { it.id }) { plan ->
            val exercises = Plans.exercisesOf(plan)
            if (exercises.isEmpty()) return@items
            com.core.selfmastery.core.design.components.CoreClickableCard(
                onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.workout(plan.id)) },
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(plan.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${plan.focus} • ${plan.level} • ~${plan.minutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            exercises.joinToString(", ") { it.name },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "Open →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item { SectionHeader("Training modes") }
        item {
            val modes = listOf(
                TrainingMode("Gym & strength", "Weights, bars, bodyweight strength", Categories.STRENGTH, Icons.Outlined.FitnessCenter),
                TrainingMode("Calisthenics", "Push, pull and skill work with your bodyweight", Categories.CALISTHENICS, Icons.Outlined.SportsGymnastics),
                TrainingMode("Yoga", "Flow, balance and breath", Categories.YOGA, Icons.Outlined.SelfImprovement),
                TrainingMode("Stretching", "Mobility and recovery", Categories.STRETCHING, Icons.Outlined.AccessibilityNew),
                TrainingMode("Combat", "Strikes, footwork and fight conditioning", Categories.COMBAT, Icons.Outlined.SportsMartialArts),
                TrainingMode("HIIT", "Short, hard intervals that burn", Categories.HIIT, Icons.Outlined.LocalFireDepartment),
                TrainingMode("Cardio", "Heart rate and conditioning", Categories.CARDIO, Icons.AutoMirrored.Outlined.DirectionsRun),
                TrainingMode("Core", "Abs, obliques and stability", Categories.CORE, Icons.Outlined.Bolt),
                TrainingMode("Recovery", "Gentle reset days", Categories.RECOVERY, Icons.Outlined.Bedtime),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(modes.size) { index ->
                    val mode = modes[index]
                    Surface(
                        onClick = {
                            val selecting = categoryFilter != mode.category
                            categoryFilter = if (selecting) mode.category else null
                            if (selecting) {
                                val count = ExerciseLibrary.ALL.count { it.category == mode.category }
                                toast("$count ${mode.title} movements")
                                scope.launch { listState.animateScrollToItem(libraryIndex) }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = if (categoryFilter == mode.category) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier.width(172.dp),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                mode.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(mode.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                mode.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${ExerciseLibrary.ALL.count { it.category == mode.category }} movements",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Exercise library • ${ExerciseLibrary.ALL.size} movements") }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, muscle or equipment") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillChip(
                    text = "All",
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                )
                Categories.ALL.forEach { category ->
                    PillChip(
                        text = category,
                        selected = categoryFilter == category,
                        onClick = { categoryFilter = if (categoryFilter == category) null else category },
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillChip(
                    text = "Any level",
                    selected = difficultyFilter == null,
                    onClick = { difficultyFilter = null },
                )
                Difficulty.ALL.forEach { level ->
                    PillChip(
                        text = level,
                        selected = difficultyFilter == level,
                        onClick = { difficultyFilter = if (difficultyFilter == level) null else level },
                    )
                }
            }
        }

        if (visibleExercises.isEmpty()) {
            item {
                CoreCard {
                    EmptyState(
                        Icons.Outlined.Search,
                        "Nothing matches",
                        "Try a different search or clear the filters.",
                    )
                }
            }
        } else {
            items(visibleExercises, key = { it.id }) { exercise ->
                val expanded = expandedId == exercise.id
                Surface(
                    onClick = { expandedId = if (expanded) null else exercise.id },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${exercise.category} • ${exercise.muscles}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                exercise.difficulty,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (exercise.difficulty == Difficulty.ADVANCED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                            Icon(
                                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                            )
                        }
                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Equipment: ${exercise.equipment}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Default: ${exercise.defaultSets} sets × ${exercise.defaultReps} reps, rest ${exercise.restSec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Spacer(Modifier.height(8.dp))
                            ExerciseDemo(
                                exercise = exercise,
                                modifier = Modifier.padding(vertical = 2.dp),
                                playing = true,
                                accent = MaterialTheme.colorScheme.primary,
                            )
                            Text(exercise.instructions, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text(
                                "${exercise.defaultSets}×${exercise.defaultReps} • ${exercise.equipment}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Training history") }
        if (history.isEmpty()) {
            item {
                CoreCard {
                    EmptyState(
                        Icons.Outlined.History,
                        "No sessions yet",
                        "Your first session is the hardest. Do it anyway.",
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { session ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(session.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${session.date} • ${session.durationMin} min • ${session.totalSets} sets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            session.exerciseSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Train sensibly: warm up first, progress gradually, and stop on sharp pain. This library offers " +
                    "general instruction, not medical or coaching advice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
