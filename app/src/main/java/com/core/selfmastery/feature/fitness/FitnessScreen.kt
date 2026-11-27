package com.core.selfmastery.feature.fitness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

data class Exercise(
    val id: String,
    val name: String,
    val category: String,
    val muscles: String,
    val equipment: String,
    val difficulty: String, // Beginner / Intermediate / Advanced
    val defaultSets: Int,
    val defaultReps: Int,
    val restSec: Int,
    val instructions: String,
)

object ExerciseLibrary {
    val ALL = listOf(
        Exercise("pushup", "Push-ups", "Strength", "Chest, triceps, shoulders", "None", "Beginner", 3, 12, 60,
            "Hands under shoulders, body rigid from head to heels. Lower with control until chest is a fist from the floor; press up fully. Keep the core braced — no sagging hips."),
        Exercise("incline_pushup", "Incline push-ups", "Strength", "Chest, triceps", "Bench or chair", "Beginner", 3, 10, 60,
            "Hands on an elevated surface. The higher the surface, the easier. Same rigid body line; lower chest to the edge."),
        Exercise("pullup", "Pull-ups", "Strength", "Back, biceps, grip", "Bar", "Advanced", 4, 6, 90,
            "Dead hang, shoulders engaged before pulling. Drive elbows to the floor, chin over the bar, lower with control. Use negatives or bands if needed."),
        Exercise("squat", "Bodyweight squats", "Strength", "Quads, glutes, core", "None", "Beginner", 4, 15, 60,
            "Feet shoulder-width. Sit back and down like reaching for a low stool, knees tracking over toes. Full depth if mobility allows; drive up through the heels."),
        Exercise("lunge", "Lunges", "Strength", "Quads, glutes, balance", "None", "Beginner", 3, 10, 60,
            "Step forward, lower until both knees make ~90 degrees, back knee hovering. Push back to standing. Alternate legs."),
        Exercise("plank", "Plank", "Core", "Abs, shoulders, back", "Mat", "Beginner", 3, 30, 45,
            "Forearms down, body rigid. Squeeze glutes and abs; breathe steadily. Hold for the target seconds without hip sag."),
        Exercise("dead_bug", "Dead bug", "Core", "Deep abs", "Mat", "Beginner", 3, 10, 45,
            "On your back, arms and knees up at 90 degrees. Extend opposite arm and leg slowly while the lower back stays glued to the floor."),
        Exercise("burpee", "Burpees", "Cardio", "Full body", "None", "Intermediate", 3, 10, 75,
            "Squat, kick back to a plank, optional push-up, jump feet in, jump up. Land soft. Pace yourself — form over speed."),
        Exercise("mountain_climber", "Mountain climbers", "Cardio", "Core, shoulders", "None", "Beginner", 3, 20, 45,
            "From a plank, drive knees toward the chest alternately at a controlled tempo. Hips stay low and level."),
        Exercise("jumping_jack", "Jumping jacks", "Cardio", "Full body, warm-up", "None", "Beginner", 3, 30, 30,
            "Jump feet wide while raising the arms overhead; jump back in. Stay light on the feet. Excellent warm-up."),
        Exercise("glute_bridge", "Glute bridge", "Strength", "Glutes, hamstrings", "Mat", "Beginner", 3, 15, 45,
            "On your back, knees bent. Drive hips up by squeezing the glutes until the body is a straight line; hold one second at the top."),
        Exercise("pike_pushup", "Pike push-ups", "Strength", "Shoulders, triceps", "None", "Intermediate", 3, 8, 75,
            "Hips high in a V shape. Bend the elbows to lower the crown of the head toward the floor, then press up. A step toward handstand push-ups."),
        Exercise("dip", "Chair dips", "Strength", "Triceps, chest", "Chair or bench", "Beginner", 3, 10, 60,
            "Hands on the edge behind you, legs forward. Lower until elbows reach ~90 degrees, press back up. Shoulders stay down and back."),
        Exercise("calf_raise", "Calf raises", "Strength", "Calves", "None (a step helps)", "Beginner", 3, 20, 30,
            "Rise to the balls of the feet, pause at the top, lower slowly below the step edge for a full stretch."),
        Exercise("superman", "Superman holds", "Core", "Lower back, glutes", "Mat", "Beginner", 3, 12, 45,
            "Face down, arms forward. Lift arms, chest and legs off the floor; hold two seconds; lower with control."),
        Exercise("wall_sit", "Wall sit", "Strength", "Quads, endurance", "Wall", "Beginner", 3, 40, 45,
            "Back flat against a wall, thighs parallel to the floor, knees at 90 degrees. Hold. Breathe."),
        Exercise("high_plank_reach", "Plank shoulder taps", "Core", "Abs, shoulders, stability", "None", "Intermediate", 3, 16, 45,
            "From a high plank, tap the opposite shoulder one hand at a time. Fight the hip rotation."),
        Exercise("stretch_hamstring", "Forward fold", "Mobility", "Hamstrings, lower back", "None", "Beginner", 2, 30, 20,
            "From standing, hinge at the hips and let the torso hang. Knees soft. Let gravity do the work; breathe into the stretch."),
        Exercise("stretch_chest", "Doorway chest stretch", "Mobility", "Chest, shoulders", "Doorway", "Beginner", 2, 30, 20,
            "Forearm on a doorframe, elbow at 90 degrees. Turn gently away until a stretch crosses the chest. Breathe."),
        Exercise("stretch_cat_cow", "Cat-cow", "Mobility", "Spine", "Mat", "Beginner", 2, 10, 15,
            "On all fours, alternate arching the spine (cow) and rounding it (cat) with the breath. Slow and smooth."),
    )

    fun byCategory(): Map<String, List<Exercise>> = ALL.groupBy { it.category }
}

data class WorkoutPlan(
    val id: String,
    val name: String,
    val focus: String,
    val level: String,
    val exerciseIds: List<String>,
    val minutes: Int,
)

object Plans {
    val ALL = listOf(
        WorkoutPlan("foundation", "Foundation", "Full body strength", "Beginner",
            listOf("pushup", "squat", "plank", "glute_bridge", "jumping_jack"), 20),
        WorkoutPlan("iron_core", "Iron Core", "Core & stability", "Beginner",
            listOf("plank", "dead_bug", "superman", "wall_sit", "high_plank_reach"), 18),
        WorkoutPlan("upper_push", "Upper Push", "Chest, shoulders, triceps", "Intermediate",
            listOf("pushup", "pike_pushup", "dip", "incline_pushup"), 25),
        WorkoutPlan("legs", "Leg Day", "Quads, glutes, calves", "Intermediate",
            listOf("squat", "lunge", "glute_bridge", "calf_raise", "wall_sit"), 25),
        WorkoutPlan("cardio_burn", "Conditioning", "Cardio circuit", "Intermediate",
            listOf("burpee", "mountain_climber", "jumping_jack", "high_plank_reach"), 18),
        WorkoutPlan("mobility", "Recovery & Mobility", "Stretching", "Beginner",
            listOf("stretch_hamstring", "stretch_chest", "stretch_cat_cow"), 15),
    )

    fun exercisesOf(plan: WorkoutPlan): List<Exercise> =
        plan.exerciseIds.mapNotNull { id -> ExerciseLibrary.ALL.firstOrNull { it.id == id } }
}

class FitnessViewModel(container: AppContainer) : ViewModel() {
    private val repo: WorkoutRepository = container.workoutRepository

    val history: StateFlow<List<WorkoutSession>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        val Factory = VM.factory { FitnessViewModel(it) }
    }
}

@Composable
fun FitnessScreen(onNavigate: (String) -> Unit) {
    val vm: FitnessViewModel = viewModel(factory = FitnessViewModel.Factory)
    val history by vm.history.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Fitness",
                subtitle = "The body keeps the score.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }

        item { SectionHeader("Start a session") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.WORKOUT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(88.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Text("Build & start workout", maxLines = 1)
                    }
                }
            }
        }

        item { SectionHeader("Guided plans") }
        items(Plans.ALL.size) { index ->
            val plan = Plans.ALL[index]
            val exercises = Plans.exercisesOf(plan)
            if (exercises.isEmpty()) return@items
            CoreCard(Modifier.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.padding(6.dp))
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
                }
            }
        }

        item { SectionHeader("Exercise library") }
        items(ExerciseLibrary.ALL.size, key = { ExerciseLibrary.ALL[it].id }) { index ->
            val exercise = ExerciseLibrary.ALL[index]
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(exercise.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(
                            exercise.difficulty,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        "${exercise.muscles} • ${exercise.equipment} • ${exercise.defaultSets}×${exercise.defaultReps}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        exercise.instructions,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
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
            items(history.size, key = { history[it].id }) { index ->
                val session = history[index]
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
