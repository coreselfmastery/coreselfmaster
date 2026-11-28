package com.core.selfmastery.feature.breathing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.PracticeRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BreathingViewModel(container: AppContainer) : ViewModel() {
    private val repo: PracticeRepository = container.practiceRepository

    fun logSession(technique: String, seconds: Int) = viewModelScope.launch {
        repo.log("BREATHING", technique, seconds)
    }

    companion object {
        val Factory = VM.factory { BreathingViewModel(it) }
    }
}

@Composable
fun BreathingScreen(initialTechniqueId: String, onNavigate: (String) -> Unit) {
    val vm: BreathingViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = BreathingViewModel.Factory)

    var selected by remember { mutableStateOf(BreathPatterns.byId(initialTechniqueId) ?: BreathPatterns.BOX) }
    var running by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<BreathingSession?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    // One ticker only while a session runs — no CPU when idle. Ticks are
    // aligned to the monotonic clock (SystemClock.elapsedRealtime) so the
    // animation never drifts from the engine, even after frame hiccups.
    LaunchedEffect(running) {
        var nextTickAt = android.os.SystemClock.elapsedRealtime() + 1000
        while (running) {
            delay((nextTickAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0))
            nextTickAt += 1000
            session?.let { s ->
                s.tick()
                tick++
                if (s.elapsedSeconds >= 15 * 60) { // safety cap at 15 minutes
                    running = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            session?.let { s -> vm.logSession(selected.name, s.elapsedSeconds) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.WELLNESS) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Breathing", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Command the breath, command the man.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            val active = session
            if (active == null || !running && active.elapsedSeconds == 0) {
                TechniqueSelector(selected = selected, onSelect = { selected = it })
            }
        }

        item {
            val active = session
            if (active != null && (running || active.elapsedSeconds > 0)) {
                SessionPlayer(
                    pattern = selected,
                    session = active,
                    tick = tick,
                    running = running,
                    onToggle = {
                        if (!running && active.elapsedSeconds == 0) {
                            session = BreathingSession(selected)
                        }
                        running = !running
                    },
                    onFinish = {
                        running = false
                        vm.logSession(selected.name, active.elapsedSeconds)
                        session = null
                    },
                )
            } else {
                StartCard(
                    pattern = selected,
                    onStart = {
                        session = BreathingSession(selected)
                        running = true
                    },
                )
            }
        }

        item {
            com.core.selfmastery.feature.music.ContextMusicSection(
                title = "Breathing music",
                categoryName = "Relaxation",
            )

            SectionHeader("Why it works")
            CoreCard {
                Text(
                    "Slow exhales activate the parasympathetic system — the body's built-in brake. " +
                        "Use breathing before sleep, before hard tasks, and whenever an urge rises. " +
                        "Never force holds; comfort first.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun TechniqueSelector(selected: BreathPattern, onSelect: (BreathPattern) -> Unit) {
    SectionHeader("Choose a technique")
    BreathPatterns.ALL.forEach { pattern ->
        val isSelected = pattern.id == selected.id
        Surface(
            onClick = { onSelect(pattern) },
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            else MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pattern.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        pattern.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${pattern.inhale}-${if (pattern.holdIn > 0) pattern.holdIn else 0}-${pattern.exhale}" +
                        if (pattern.holdOut > 0) "-${pattern.holdOut}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StartCard(pattern: BreathPattern, onStart: () -> Unit) {
    CoreCard(Modifier.padding(top = 14.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "Ready: ${pattern.name}",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onStart, modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)) {
                Text("Begin session")
            }
        }
    }
}

@Composable
private fun SessionPlayer(
    pattern: BreathPattern,
    session: BreathingSession,
    tick: Int,
    running: Boolean,
    onToggle: () -> Unit,
    onFinish: () -> Unit,
) {
    // Read state each tick; keep Compose out of the timing loop.
    val phase = session.phase
    val secondsLeft = session.secondsLeftInPhase

    val targetScale = when (phase) {
        BreathPhase.INHALE -> 1f
        BreathPhase.HOLD_IN -> 1f
        BreathPhase.EXHALE -> 0.6f
        BreathPhase.HOLD_OUT -> 0.6f
    }
    val durationMs = when (phase) {
        BreathPhase.INHALE -> pattern.inhale * 1000
        BreathPhase.HOLD_IN -> 300
        BreathPhase.EXHALE -> pattern.exhale * 1000
        BreathPhase.HOLD_OUT -> 300
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = durationMs, easing = androidx.compose.animation.core.LinearEasing),
        label = "breathScale",
    )

    val phaseLabel = when (phase) {
        BreathPhase.INHALE -> "Breathe in"
        BreathPhase.HOLD_IN -> "Hold"
        BreathPhase.EXHALE -> "Breathe out"
        BreathPhase.HOLD_OUT -> "Hold"
    }

    CoreCard(Modifier.padding(top = 14.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                )
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .graphicsLayer {
                            // GPU layer scaling: no recomposition per animation frame.
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                )
                            )
                        ),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(phaseLabel, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${secondsLeft}s",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Cycles completed: ${session.completedCycles}   •   Elapsed: ${session.elapsedSeconds / 60}:${"%02d".format(session.elapsedSeconds % 60)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onToggle, modifier = Modifier.weight(1f)) {
                    Text(if (running) "Pause" else "Resume")
                }
                TextButton(onClick = onFinish, modifier = Modifier.weight(1f)) {
                    Text("Finish & save")
                }
            }
        }
    }
}
