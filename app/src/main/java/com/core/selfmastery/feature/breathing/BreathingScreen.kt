package com.core.selfmastery.feature.breathing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.PracticeRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreClickableCard
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import com.core.selfmastery.navigation.Destinations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BreathingViewModel(container: AppContainer) : ViewModel() {
    private val repo: PracticeRepository = container.practiceRepository

    val settings = container.settingsRepository.settingsFlow

    fun logSession(technique: String, seconds: Int) = viewModelScope.launch {
        repo.log("BREATHING", technique, seconds)
    }

    companion object {
        val Factory = VM.factory { BreathingViewModel(it) }
    }
}

/**
 * Guided breathing with a phase-synced orb, breath sound, haptics and optional
 * voice cues. The engine ticks once per second; the UI animates the orb on the
 * render thread with the exact phase duration, so it never free-runs ahead of
 * the session.
 */
@Composable
fun BreathingScreen(initialTechniqueId: String, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val vm: BreathingViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = BreathingViewModel.Factory)
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val voice = LocalCoreVoice.current
    val haptics = rememberCoreHaptics()

    var selected by remember { mutableStateOf(BreathPatterns.byId(initialTechniqueId) ?: BreathPatterns.BOX) }
    var running by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<BreathingSession?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var targetMin by remember { mutableIntStateOf(settings.breathingTargetMin) }

    LaunchedEffect(settings.breathingTargetMin) {
        if (!running) targetMin = settings.breathingTargetMin
    }

    LaunchedEffect(settings.breatheSoundEnabled) {
        container.breathCue.enabled = settings.breatheSoundEnabled
        if (!settings.breatheSoundEnabled) container.breathCue.stop()
    }

    // One ticker only while a session runs — no CPU when idle. The target is
    // enforced here, not by the phase animation, so pausing never loses time.
    LaunchedEffect(running) {
        var nextTickAt = android.os.SystemClock.elapsedRealtime() + 1000
        while (running) {
            delay((nextTickAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0))
            nextTickAt += 1000
            session?.let { s ->
                if (!s.finished) {
                    s.tick()
                    tick++
                    val targetSec = targetMin * 60
                    if (s.elapsedSeconds >= targetSec) {
                        running = false
                        s.finish()
                        if (s.elapsedSeconds > 0) vm.logSession(selected.name, s.elapsedSeconds)
                        if (settings.voiceEnabled) {
                            voice?.speakCue(
                                "$targetMin minutes complete. " +
                                    "You completed ${s.completedCycles} breathing cycles.",
                            )
                        }
                        container.breathCue.stop()
                        container.sfx.success()
                        session = null
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            container.breathCue.stop()
            voice?.stop()
            session?.let { s -> if (s.elapsedSeconds > 0) vm.logSession(selected.name, s.elapsedSeconds) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "BREATHING",
                title = "Command the breath",
                subtitle = "Slow exhales switch on the body's built-in brake.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                trailing = {
                    IconButton(onClick = {
                        if (settings.voiceEnabled) {
                            voice?.speakCue("Breathe in slowly. Hold. Breathe out longer.")
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Voice guide")
                    }
                },
            )
        }

        item {
            val active = session
            if (active == null && !running) {
                TechniqueSelector(selected = selected, onSelect = { selected = it })
            }
        }

        item {
            val active = session
            if (active != null) {
                SessionPlayer(
                    pattern = selected,
                    session = active,
                    tick = tick,
                    running = running,
                    targetMin = targetMin,
                    soundEnabled = settings.breatheSoundEnabled,
                    voiceEnabled = settings.voiceEnabled,
                    onToggle = {
                        if (!running && active.elapsedSeconds == 0) session = BreathingSession(selected)
                        if (!running && active.elapsedSeconds >= 15 * 60) session = BreathingSession(selected)
                        running = !running
                    },
                    onFinish = {
                        running = false
                        if (active.elapsedSeconds > 0) vm.logSession(selected.name, active.elapsedSeconds)
                        voice?.stop()
                        container.breathCue.stop()
                        session = null
                        container.sfx.success()
                    },
                )
            } else {
                StartCard(
                    pattern = selected,
                    voiceEnabled = settings.voiceEnabled,
                    targetMin = targetMin,
                    onTargetChange = { targetMin = it },
                    onStart = {
                        session = BreathingSession(selected)
                        running = true
                        haptics.confirm()
                        container.sfx.success()
                        if (settings.breatheSoundEnabled) container.breathCue.inhale(0.75f)
                        if (settings.voiceEnabled) voice?.speakCue("Begin. Breathe in.")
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
        }
    }
}

@Composable
private fun TechniqueSelector(selected: BreathPattern, onSelect: (BreathPattern) -> Unit) {
    SectionHeader("Choose a technique")
    BreathPatterns.ALL.forEach { pattern ->
        val isSelected = pattern.id == selected.id
        CoreClickableCard(onClick = { onSelect(pattern) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Outlined.Air,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 42.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(pattern.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        pattern.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${pattern.inhale}-${pattern.holdIn}-${pattern.exhale}" +
                        if (pattern.holdOut > 0) "-${pattern.holdOut}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StartCard(
    pattern: BreathPattern,
    voiceEnabled: Boolean,
    targetMin: Int,
    onTargetChange: (Int) -> Unit,
    onStart: () -> Unit,
) {
    CoreCard(Modifier.padding(top = 14.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("Ready: ${pattern.name}", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                "${pattern.cycleSeconds}s per cycle • ${pattern.description}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Session length",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { minutes ->
                    FilterChip(
                        selected = targetMin == minutes,
                        onClick = { onTargetChange(minutes) },
                        label = { Text("$minutes min") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Begin $targetMin-minute session")
            }
            if (voiceEnabled) {
                Text(
                    "Voice cues and a soft breath sound guide every phase.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
    targetMin: Int,
    soundEnabled: Boolean,
    voiceEnabled: Boolean,
    onToggle: () -> Unit,
    onFinish: () -> Unit,
) {
    // `tick` is the heartbeat that makes the plain engine fields observable to
    // Compose. Keying the reads on it is what keeps the orb and labels moving.
    val phase = remember(tick) { session.phase }
    val secondsLeft = remember(tick) { session.secondsLeftInPhase }
    val cycles = remember(tick) { session.completedCycles }
    val elapsed = remember(tick) { session.elapsedSeconds }
    val targetSec = (targetMin * 60).coerceAtLeast(60)
    val sessionProgress = (elapsed.toFloat() / targetSec).coerceIn(0f, 1f)
    val phaseDuration = when (phase) {
        BreathPhase.INHALE -> pattern.inhale
        BreathPhase.HOLD_IN -> pattern.holdIn.coerceAtLeast(1)
        BreathPhase.EXHALE -> pattern.exhale
        BreathPhase.HOLD_OUT -> pattern.holdOut.coerceAtLeast(1)
    }.coerceAtLeast(1)
    val phaseProgress = (secondsLeft.toFloat() / phaseDuration).coerceIn(0f, 1f)

    val targetScale = when (phase) {
        BreathPhase.INHALE -> 1f
        BreathPhase.HOLD_IN -> 1f
        BreathPhase.EXHALE -> 0.58f
        BreathPhase.HOLD_OUT -> 0.58f
    }
    val durationMs = when (phase) {
        BreathPhase.INHALE -> pattern.inhale * 1000
        BreathPhase.HOLD_IN -> 280
        BreathPhase.EXHALE -> pattern.exhale * 1000
        BreathPhase.HOLD_OUT -> 280
    }.coerceAtLeast(1)
    val scale = remember { Animatable(0.58f) }
    val motion = LocalCoreMotion.current
    LaunchedEffect(phase, durationMs, motion.enabled) {
        if (motion.enabled) {
            scale.animateTo(
                targetValue = targetScale,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        } else {
            scale.snapTo(targetScale)
        }
    }
    val sweep by animateFloatAsState(
        targetValue = 360f * (1f - phaseProgress),
        animationSpec = tween(durationMillis = 950, easing = LinearEasing),
        label = "breathArc",
    )

    val phaseLabel = when (phase) {
        BreathPhase.INHALE -> "Breathe in"
        BreathPhase.HOLD_IN -> "Hold"
        BreathPhase.EXHALE -> "Breathe out"
        BreathPhase.HOLD_OUT -> "Hold"
    }
    val phaseHint = when (phase) {
        BreathPhase.INHALE -> "Through the nose, belly first."
        BreathPhase.HOLD_IN -> "Soft, easy hold. No strain."
        BreathPhase.EXHALE -> "Longer than the inhale. Let go."
        BreathPhase.HOLD_OUT -> "Empty and still."
    }

    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val voice = LocalCoreVoice.current
    val haptics = rememberCoreHaptics()
    var announcedPhase by remember(session) { mutableStateOf<BreathPhase?>(null) }
    var announcedMinute by remember(session) { mutableIntStateOf(0) }

    // Announce each phase once per cycle transition, not every second.
    LaunchedEffect(tick, running) {
        if (!running) return@LaunchedEffect
        val minute = session.elapsedSeconds / 60
        if (minute > announcedMinute) {
            announcedMinute = minute
            if (voiceEnabled) {
                voice?.speakCue(
                    "$minute minutes. ${session.completedCycles} cycles. Keep the exhale longer.",
                )
            }
        }
        val current = session.phase
        if (current != announcedPhase) {
            announcedPhase = current
            haptics.tap()
            if (soundEnabled) {
                when (current) {
                    BreathPhase.INHALE -> container.breathCue.inhale(0.82f)
                    BreathPhase.EXHALE -> container.breathCue.exhale(0.82f)
                    else -> container.breathCue.tick(0.52f)
                }
            }
            if (voiceEnabled) {
                val cue = when (current) {
                    BreathPhase.INHALE -> "Breathe in"
                    BreathPhase.HOLD_IN, BreathPhase.HOLD_OUT -> "Hold"
                    BreathPhase.EXHALE -> "Breathe out"
                }
                voice?.speakCue(cue)
            }
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val holdAccent = MaterialTheme.colorScheme.secondary

    CoreCard(Modifier.padding(top = 14.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { sessionProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            )
            Spacer(Modifier.height(10.dp))
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(250.dp)) {
                    val stroke = 8f
                    drawCircle(
                        color = accent.copy(alpha = 0.10f),
                        radius = this.size.minDimension / 2f - stroke,
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.18f),
                        radius = this.size.minDimension / 2f - stroke * 2.4f,
                        style = Stroke(width = 2f),
                    )
                    drawArc(
                        color = (if (phase == BreathPhase.HOLD_IN || phase == BreathPhase.HOLD_OUT) holdAccent else accent),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    accent.copy(alpha = 0.60f),
                                    accent.copy(alpha = 0.12f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(phaseLabel, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "%d:%02d  /  %d:%02d".format(
                            elapsed / 60,
                            elapsed % 60,
                            targetMin,
                            0,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${secondsLeft.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.displaySmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        phaseHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("Cycles", "$cycles")
                StatPill("Elapsed", "%d:%02d".format(elapsed / 60, elapsed % 60))
                StatPill("Pattern", pattern.name.substringBefore(' '))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onToggle, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text(if (running) "Pause" else "Resume")
                }
                TextButton(onClick = onFinish, modifier = Modifier.weight(1f)) {
                    Text("Finish & save")
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
