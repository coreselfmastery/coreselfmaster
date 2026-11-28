package com.core.selfmastery.feature.meditation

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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.PracticeRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class MeditationTechnique(
    val id: String,
    val name: String,
    val guidance: String,
)

val Techniques = listOf(
    MeditationTechnique("silence", "Silent sit", "Sit upright. Eyes closed. Follow the breath. When the mind wanders — and it will — return, without judgment."),
    MeditationTechnique("bodyscan", "Body scan", "Move attention slowly from crown to feet. Notice tension. Let each area soften before moving on."),
    MeditationTechnique("gratitude", "Gratitude", "Call to mind three things earned this week — effort, people, health. Hold each one for a full breath."),
    MeditationTechnique("mindfulness", "Mindfulness", "Observe thoughts as passing clouds. You are the sky, not the weather."),
    MeditationTechnique("visualization", "Visualization", "See the man you are building. Stand, walk, decide as him. Two minutes of rehearsal sharpens the real thing."),
    MeditationTechnique("concentration", "Concentration", "Fix attention on a single point — the breath at the nostrils. Every distraction is one rep of return."),
    MeditationTechnique("reflection", "Evening reflection", "Review the day: what went right, what slipped, what tomorrow demands. Close the ledger, then rest."),
)

class MeditationViewModel(container: AppContainer) : ViewModel() {
    private val repo: PracticeRepository = container.practiceRepository
    private val toneEngine = container.toneEngine

    fun logSession(technique: String, seconds: Int) = viewModelScope.launch {
        repo.log("MEDITATION", technique, seconds)
    }

    fun chime() = toneEngine.chime()

    companion object {
        val Factory = VM.factory { MeditationViewModel(it) }
    }
}

@Composable
fun MeditationScreen(onNavigate: (String) -> Unit) {
    val vm: MeditationViewModel = viewModel(factory = MeditationViewModel.Factory)

    var technique by remember { mutableStateOf(Techniques.first()) }
    var durationMin by remember { mutableIntStateOf(5) }
    var running by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(running) {
        while (running) {
            delay(1000)
            secondsLeft -= 1
            if (secondsLeft <= 0) {
                running = false
                vm.chime()
                vm.logSession(technique.name, durationMin * 60)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "MEDITATION",
                title = "Stillness is a strength drill",
                subtitle = "Sit. Breathe. Return. Repeat.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
        }

        item {
            CoreCard(Modifier.padding(top = 14.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (running) {
                        Text(
                            technique.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val arcColor = MaterialTheme.colorScheme.primary
                        val totalSeconds = (durationMin * 60).coerceAtLeast(1)
                        val sessionProgress = androidx.compose.animation.core.animateFloatAsState(
                            targetValue = (1f - secondsLeft.toFloat() / totalSeconds).coerceIn(0f, 1f),
                            animationSpec = androidx.compose.animation.core.tween(
                                durationMillis = 1000,
                                easing = androidx.compose.animation.core.LinearEasing,
                            ),
                            label = "meditationRing",
                        ).value
                        Box(contentAlignment = Alignment.Center) {
                            com.core.selfmastery.core.design.components.PulseOrb(active = true, size = 220.dp)
                            androidx.compose.foundation.Canvas(Modifier.size(220.dp)) {
                                val strokeWidth = 6.dp.toPx()
                                val inset = strokeWidth / 2f
                                val arcSize = androidx.compose.ui.geometry.Size(size.width - strokeWidth, size.height - strokeWidth)
                                drawArc(
                                    color = arcColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * sessionProgress,
                                    useCenter = false,
                                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                    size = arcSize,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = strokeWidth,
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    ),
                                )
                            }
                            Text(
                                "%d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                                style = MaterialTheme.typography.displayMedium,
                            )
                        }
                        Text(
                            technique.guidance,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                        Button(
                            onClick = {
                                running = false
                                vm.logSession(technique.name, durationMin * 60 - secondsLeft)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("End early & save") }
                    } else {
                        Text(technique.name, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            technique.guidance,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 10, 15).forEach { min ->
                                PillChip(
                                    text = "${min}m",
                                    selected = durationMin == min,
                                    onClick = { durationMin = min },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                secondsLeft = durationMin * 60
                                running = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) { Text("Sit") }
                    }
                }
            }
        }

        item {
            com.core.selfmastery.feature.music.ContextMusicSection(
                title = "Meditation music",
                categoryName = "Meditation",
            )
        }

        item { SectionHeader("Choose a practice") }
        items(Techniques.size) { index ->
            val t = Techniques[index]
            Surface(
                onClick = { technique = t },
                shape = RoundedCornerShape(16.dp),
                color = if (t.id == technique.id) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    t.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.SOUNDCAPES) }, modifier = Modifier.fillMaxWidth()) {
                Text("Add a soundscape underneath")
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
