package com.core.selfmastery.feature.fitness

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.WorkoutRepository
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-session workout tracker: build the exercise list, run through sets with a
 * rest countdown between them, save the session to history on finish.
 */
class WorkoutViewModel(container: AppContainer) : ViewModel() {
    private val repo: WorkoutRepository = container.workoutRepository

    fun save(name: String, durationMin: Int, summary: String, totalSets: Int) =
        viewModelScope.launch {
            repo.save(
                WorkoutSession(
                    date = TimeUtils.todayIso(),
                    name = name,
                    durationMin = durationMin,
                    totalSets = totalSets,
                    exerciseSummary = summary,
                )
            )
        }

    companion object {
        val Factory = VM.factory { WorkoutViewModel(it) }
    }
}

private data class SelectedExercise(val exercise: Exercise, val sets: Int, val reps: Int)

@Composable
fun WorkoutScreen(initialPlanId: String = "", onNavigate: (String) -> Unit) {
    val vm: WorkoutViewModel = viewModel(factory = WorkoutViewModel.Factory)
    val voice = LocalCoreVoice.current

    var selectedIds by rememberSaveable { mutableStateOf("") } // comma-separated exercise ids
    val selected: List<String> = selectedIds.split(",").filter { it.isNotBlank() }
    var phase by rememberSaveable { mutableStateOf("BUILD") } // BUILD | RUN | DONE
    var currentExerciseIndex by rememberSaveable { mutableStateOf(0) }
    var currentSet by rememberSaveable { mutableStateOf(1) }
    var restLeft by rememberSaveable { mutableStateOf(0) }
    var elapsedSec by rememberSaveable { mutableStateOf(0) }
    var setSec by rememberSaveable { mutableStateOf(0) }
    var repCount by rememberSaveable { mutableStateOf(0) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var lastRest by rememberSaveable { mutableStateOf(60) }
    var loadedPlanName by rememberSaveable { mutableStateOf("") }
    var builderCategory by rememberSaveable { mutableStateOf<String?>(null) }
    val sfx = (LocalContext.current.applicationContext as CoreApp).container.sfx

    LaunchedEffect(initialPlanId) {
        if (initialPlanId.isBlank() || selectedIds.isNotBlank()) return@LaunchedEffect
        val plan = Plans.ALL.firstOrNull { it.id == initialPlanId } ?: return@LaunchedEffect
        selectedIds = plan.exerciseIds.joinToString(",")
        loadedPlanName = plan.name
    }

    // Session clock: one ticker while a workout runs.
    LaunchedEffect(phase) {
        while (phase == "RUN") {
            delay(1000)
            if (paused) continue
            elapsedSec++
            if (restLeft > 0) {
                restLeft--
                if (restLeft == 0) sfx.beep()
            } else {
                setSec++
            }
        }
    }

    val chosen = selected.mapNotNull { id -> ExerciseLibrary.ALL.firstOrNull { it.id == id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = when (phase) {
                    "RUN" -> "Session in progress"
                    "DONE" -> "Session complete"
                    else -> "Build your workout"
                },
                subtitle = when (phase) {
                    "RUN" -> "%d:%02d elapsed%s".format(
                        elapsedSec / 60,
                        elapsedSec % 60,
                        if (paused) " • paused" else "",
                    )
                    "DONE" -> "Logged to history."
                    else -> "Pick exercises; the timer keeps you honest."
                },
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.FITNESS) },
            )
        }

        when (phase) {
            "BUILD" -> {
                if (loadedPlanName.isNotBlank()) {
                    item {
                        CoreCard {
                            Text("Loaded: $loadedPlanName", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Review the movements, then start when you are ready.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionHeader("Quick plans") }
                items(Plans.ALL.size) { index ->
                    val plan = Plans.ALL[index]
                    OutlinedButton(
                        onClick = { selectedIds = plan.exerciseIds.joinToString(",") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                    ) {
                        Text("${plan.name} (${plan.exerciseIds.size} exercises)")
                    }
                }

                item {
                    com.core.selfmastery.feature.music.ContextMusicSection(
                        title = "Workout music",
                        categoryName = "Gym",
                    )
                }

                item { SectionHeader("Exercises") }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PillChip(
                            text = "All",
                            selected = builderCategory == null,
                            onClick = { builderCategory = null },
                        )
                        Categories.ALL.forEach { category ->
                            PillChip(
                                text = category,
                                selected = builderCategory == category,
                                onClick = {
                                    builderCategory = if (builderCategory == category) null else category
                                },
                            )
                        }
                    }
                }
                val builderExercises = ExerciseLibrary.ALL.filter {
                    builderCategory == null || it.category == builderCategory
                }
                items(builderExercises.size, key = { builderExercises[it].id }) { index ->
                    val exercise = builderExercises[index]
                    val isSelected = selected.contains(exercise.id)
                    Surface(
                        onClick = {
                            selectedIds = if (isSelected) {
                                selected.filterNot { it == exercise.id }.joinToString(",")
                            } else {
                                (selected + exercise.id).joinToString(",")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${exercise.defaultSets} sets × ${exercise.defaultReps} reps • rest ${exercise.restSec}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (selected.isNotEmpty()) {
                                currentExerciseIndex = 0
                                currentSet = 1
                                elapsedSec = 0
                                setSec = 0
                                repCount = 0
                                paused = false
                                phase = "RUN"
                            }
                        },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) { Text("Start workout (${selected.size} exercises)") }
                    Spacer(Modifier.height(20.dp))
                }
            }

            "RUN" -> {
                if (currentExerciseIndex < chosen.size) {
                    val exercise = chosen[currentExerciseIndex]
                    item {
                        CoreCard(Modifier.padding(top = 8.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Exercise ${currentExerciseIndex + 1} of ${chosen.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(exercise.name, style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "Set $currentSet of ${exercise.defaultSets} • target ${exercise.defaultReps} reps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                ExerciseDemo(
                                    exercise = exercise,
                                    playing = restLeft == 0 && !paused,
                                    accent = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                if (restLeft > 0) {
                                    Text(
                                        "Rest: ${restLeft}s",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    TextButton(onClick = {
                                        restLeft = 0
                                        setSec = 0
                                        repCount = 0
                                    }) { Text("Skip rest") }
                                } else {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SetStat("SET TIME", "%d:%02d".format(setSec / 60, setSec % 60), Modifier.weight(1f))
                                        SetStat("REPS", "$repCount / ${exercise.defaultReps}", Modifier.weight(1f))
                                        SetStat("SET", "$currentSet / ${exercise.defaultSets}", Modifier.weight(1f))
                                    }
                                    LinearProgressIndicator(
                                        progress = { (repCount.toFloat() / exercise.defaultReps.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .height(7.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    )
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedButton(
                                            onClick = { if (repCount > 0) repCount-- },
                                            modifier = Modifier.weight(0.32f),
                                        ) {
                                            Icon(Icons.Outlined.Remove, contentDescription = "Remove rep")
                                        }
                                        Button(
                                            onClick = {
                                                repCount++
                                                sfx.tap()
                                            },
                                            modifier = Modifier.weight(1f).height(52.dp),
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Count rep")
                                        }
                                        OutlinedButton(
                                            onClick = { repCount++ },
                                            modifier = Modifier.weight(0.32f),
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = "Add rep")
                                        }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            if (paused) "Timer paused" else "Timer running",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(onClick = { paused = !paused }) {
                                            Icon(
                                                if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                                contentDescription = null,
                                                modifier = Modifier.height(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (paused) "Resume" else "Pause")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    exercise.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = {
                                    voice?.speakCue(
                                        "${exercise.name}. ${exercise.defaultSets} sets of " +
                                            "${exercise.defaultReps} reps. ${exercise.instructions}"
                                    )
                                }) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.height(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hear the form cue")
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        sfx.success()
                                        if (currentSet < exercise.defaultSets) {
                                            currentSet++
                                            lastRest = exercise.restSec
                                            restLeft = exercise.restSec
                                            repCount = 0
                                            setSec = 0
                                        } else if (currentExerciseIndex < chosen.size - 1) {
                                            currentExerciseIndex++
                                            currentSet = 1
                                            restLeft = exercise.restSec
                                            lastRest = exercise.restSec
                                            repCount = 0
                                            setSec = 0
                                        } else {
                                            vm.save(
                                                name = "Custom session",
                                                durationMin = (elapsedSec / 60).coerceAtLeast(1),
                                                summary = chosen.joinToString("; ") { "${it.name}: ${it.defaultSets}×${it.defaultReps}" },
                                                totalSets = chosen.sumOf { it.defaultSets },
                                            )
                                            paused = false
                                            phase = "DONE"
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                ) {
                                    Text(
                                        if (currentSet < exercise.defaultSets) "Set done — rest"
                                        else if (currentExerciseIndex < chosen.size - 1) "Exercise done — next"
                                        else "Finish workout"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "DONE" -> {
                item {
                    CoreCard(Modifier.padding(top = 8.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "%d:%02d of work logged".format(elapsedSec / 60, elapsedSec % 60),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                "Discipline compounds. See you next session.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.FITNESS) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Back to fitness") }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}


@Composable
private fun SetStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
