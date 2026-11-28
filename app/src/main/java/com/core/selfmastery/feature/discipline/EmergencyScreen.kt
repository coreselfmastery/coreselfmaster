package com.core.selfmastery.feature.discipline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.navigation.Destinations
import kotlinx.coroutines.delay

private data class EmergencyPhase(val label: String, val seconds: Int, val expand: Boolean)

private val EmergencyPattern = listOf(
    EmergencyPhase("Breathe in", 4, expand = true),
    EmergencyPhase("Hold", 7, expand = false),
    EmergencyPhase("Breathe out", 8, expand = false),
)

@Composable
fun EmergencyScreen(onNavigate: (String) -> Unit) {
    val vm: DisciplineViewModel = viewModel(factory = DisciplineViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    var journalText by rememberSaveable { mutableStateOf("") }
    var finished by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
            IconButton(onClick = { onNavigate(Destinations.DISCIPLINE) }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("You are in control", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "The urge is a wave. Waves pass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        BreathingCircle()

        Spacer(Modifier.height(20.dp))

        CoreCard {
            Column {
                Text("Ground yourself right now", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                listOf(
                    "Name 5 things you can see around you.",
                    "Name 4 things you can physically feel.",
                    "Notice 3 sounds, near or far.",
                    "Stand up, roll your shoulders, take 10 slow steps.",
                    "Drink a glass of cold water.",
                ).forEach { tip ->
                    Text(
                        "•  $tip",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        CoreCard {
            Column {
                Text("Put it into words", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Writing the urge down shrinks it. Nobody reads this but you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = journalText,
                    onValueChange = { journalText = it },
                    placeholder = { Text("What is happening inside you right now?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                if (journalText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        vm.logEmergencyNote(journalText)
                        journalText = ""
                    }) { Text("Save to journal") }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        CoreCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (finished) {
                    Text(
                        "Logged. That was strength, not luck.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        "Urges resisted in total: ${state.dashboard.urgesResistedTotal + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = {
                            vm.urgeResisted(journalText.ifBlank { null })
                            finished = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("I got through it")
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { onNavigate(Destinations.breathing("478")) }) {
                        Text("Open full breathing session")
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun BreathingCircle() {
    var phaseIndex by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(EmergencyPattern[0].seconds) }
    var running by remember { mutableStateOf(true) }

    // One Animatable driven by the same engine loop as the timer, so the
    // circle and the countdown can never drift apart and Pause stops both.
    // It starts contracted so the very first "Breathe in" visibly expands.
    val scale = remember { androidx.compose.animation.core.Animatable(0.62f) }

    fun targetScaleFor(index: Int): Float {
        val phase = EmergencyPattern[index]
        val previous = EmergencyPattern[(index + EmergencyPattern.size - 1) % EmergencyPattern.size]
        return if (phase.expand || (phase.label == "Hold" && previous.expand)) 1f else 0.62f
    }

    LaunchedEffect(running) {
        if (running && !scale.isRunning && scale.value != targetScaleFor(phaseIndex)) {
            // Re-align the animation with the current phase whenever we resume.
            scale.animateTo(
                targetScaleFor(phaseIndex),
                androidx.compose.animation.core.tween(
                    durationMillis = secondsLeft * 1000,
                    easing = androidx.compose.animation.core.LinearEasing,
                ),
            )
        }
        while (running) {
            delay(1000)
            val next = secondsLeft - 1
            if (next > 0) {
                secondsLeft = next
            } else {
                phaseIndex = (phaseIndex + 1) % EmergencyPattern.size
                secondsLeft = EmergencyPattern[phaseIndex].seconds
                val target = targetScaleFor(phaseIndex)
                if (scale.value != target) {
                    scale.animateTo(
                        target,
                        androidx.compose.animation.core.tween(
                            durationMillis = EmergencyPattern[phaseIndex].seconds * 1000,
                            easing = androidx.compose.animation.core.LinearEasing,
                        ),
                    )
                }
            }
        }
    }

    val phase = EmergencyPattern[phaseIndex]

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
            )
            Box(
                modifier = Modifier
                    .size(170.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
                    .clip(CircleShape)
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            )
                        )
                    ),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    phase.label,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    "${secondsLeft}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { running = !running }) {
                Text(if (running) "Pause" else "Resume")
            }
        }
    }
}
