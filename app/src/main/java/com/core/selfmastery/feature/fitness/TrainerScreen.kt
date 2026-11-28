package com.core.selfmastery.feature.fitness

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.design.components.AnimatedCounter
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.navigation.Destinations
import kotlinx.coroutines.delay

/**
 * Trainer: the pieces a workout was missing. A tap-to-count rep counter that
 * speaks each rep, an interval (work/rest) timer for HIIT, tabata and holds,
 * and a stopwatch with laps. Everything runs locally with no permissions.
 */
@Composable
fun TrainerScreen(onNavigate: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(0) }
    val modes = listOf("Reps", "Intervals", "Stopwatch")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "TRAINER",
                title = "Count. Time. Push.",
                subtitle = "Tap-to-count reps, interval rounds and a stopwatch.",
                onBack = { onNavigate(Destinations.BACK) },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEachIndexed { index, label ->
                    FilterChip(
                        selected = mode == index,
                        onClick = { mode = index },
                        label = { Text(label) },
                    )
                }
            }
        }
        item {
            when (mode) {
                0 -> RepCounterCard()
                1 -> IntervalTimerCard()
                else -> StopwatchCard()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Rep counter
// ---------------------------------------------------------------------------

@Composable
private fun RepCounterCard() {
    val container = (LocalContext.current.applicationContext as CoreApp).container
    val sfx = container.sfx
    val voice = LocalCoreVoice.current
    val haptics = rememberCoreHaptics()
    val motion = LocalCoreMotion.current

    var count by rememberSaveable { mutableStateOf(0) }
    var target by rememberSaveable { mutableStateOf(12) }
    var sets by rememberSaveable { mutableStateOf(0) }

    val progress by animateFloatAsState(
        targetValue = (count.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = motion.tweenOf(motion.medium, motion.emphasized),
        label = "repRing",
    )
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = ringColor.copy(alpha = 0.14f)
    val reached = count >= target

    CoreCard {
        Text(
            if (reached) "Set complete. Take a breath." else "Tap the circle on every rep",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(248.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (count < target) {
                            count += 1
                            sfx.tap()
                            haptics.tap()
                            voice?.speakCue(count.toString())
                            if (count >= target) {
                                sfx.success()
                                haptics.confirm()
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val strokeWidth = 16.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    if (progress > 0.002f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCounter(
                        value = count,
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Text(
                        "of $target reps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            "Sets completed: $sets",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Stepper("Target reps", target, "", 1, 100, 1) { target = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { if (count > 0) count -= 1 },
                enabled = count > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Undo rep") }
            Button(
                onClick = {
                    sets += 1
                    count = 0
                    sfx.beep()
                    haptics.confirm()
                },
                enabled = count > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Next set") }
        }
        TextButton(
            onClick = {
                count = 0
                sets = 0
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Reset everything") }
    }
}

// ---------------------------------------------------------------------------
// Interval timer
// ---------------------------------------------------------------------------

private const val PHASE_IDLE = 0
private const val PHASE_WORK = 1
private const val PHASE_REST = 2
private const val PHASE_DONE = 3

@Composable
private fun IntervalTimerCard() {
    val container = (LocalContext.current.applicationContext as CoreApp).container
    val sfx = container.sfx
    val voice = LocalCoreVoice.current
    val haptics = rememberCoreHaptics()
    val motion = LocalCoreMotion.current

    var work by rememberSaveable { mutableStateOf(40) }
    var rest by rememberSaveable { mutableStateOf(20) }
    var rounds by rememberSaveable { mutableStateOf(8) }
    var phase by rememberSaveable { mutableStateOf(PHASE_IDLE) }
    var left by rememberSaveable { mutableStateOf(0) }
    var round by rememberSaveable { mutableStateOf(1) }
    var running by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running) {
            delay(1000)
            if (!running) break
            if (left > 1) {
                left -= 1
                if (left <= 3) sfx.tap()
            } else if (phase == PHASE_WORK) {
                if (round >= rounds) {
                    phase = PHASE_DONE
                    left = 0
                    running = false
                    sfx.success()
                    haptics.confirm()
                    voice?.speakCue("Workout complete")
                } else if (rest > 0) {
                    phase = PHASE_REST
                    left = rest
                    sfx.beep()
                    haptics.tap()
                    voice?.speakCue("Rest")
                } else {
                    round += 1
                    left = work
                    sfx.beep()
                    haptics.tap()
                }
            } else if (phase == PHASE_REST) {
                round += 1
                phase = PHASE_WORK
                left = work
                sfx.beep()
                haptics.confirm()
                voice?.speakCue("Go. Round $round")
            } else {
                running = false
            }
        }
    }

    val totalForPhase = if (phase == PHASE_REST) rest else work
    val target = when (phase) {
        PHASE_WORK, PHASE_REST -> left.toFloat() / totalForPhase.coerceAtLeast(1)
        PHASE_DONE -> 1f
        else -> 0f
    }
    val progress by animateFloatAsState(
        targetValue = target.coerceIn(0f, 1f),
        animationSpec = motion.tweenOf(900, LinearEasing),
        label = "intervalRing",
    )
    val ringColor = if (phase == PHASE_REST) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val trackColor = ringColor.copy(alpha = 0.14f)
    val idle = phase == PHASE_IDLE || phase == PHASE_DONE
    val phaseLabel = when (phase) {
        PHASE_WORK -> "WORK"
        PHASE_REST -> "REST"
        PHASE_DONE -> "DONE"
        else -> "READY"
    }

    CoreCard {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(248.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val strokeWidth = 16.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    if (progress > 0.002f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        phaseLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = ringColor,
                    )
                    Text(
                        if (idle) formatSeconds(work) else formatSeconds(left),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Round ${round.coerceAtMost(rounds)} of $rounds",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (idle) {
            Stepper("Work", work, "s", 5, 300, 5) { work = it }
            Stepper("Rest", rest, "s", 0, 180, 5) { rest = it }
            Stepper("Rounds", rounds, "", 1, 30, 1) { rounds = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (idle) {
                        phase = PHASE_WORK
                        round = 1
                        left = work
                        running = true
                        sfx.beep()
                        haptics.confirm()
                        voice?.speakCue("Go")
                    } else {
                        running = !running
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (running) "Pause" else if (idle) "Start" else "Resume")
            }
            OutlinedButton(
                onClick = {
                    running = false
                    phase = PHASE_IDLE
                    left = 0
                    round = 1
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Reset")
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Stopwatch
// ---------------------------------------------------------------------------

@Composable
private fun StopwatchCard() {
    val haptics = rememberCoreHaptics()
    var elapsedMs by rememberSaveable { mutableStateOf(0L) }
    var running by rememberSaveable { mutableStateOf(false) }
    val laps = remember { mutableStateListOf<Long>() }

    LaunchedEffect(running) {
        if (running) {
            val base = SystemClock.elapsedRealtime() - elapsedMs
            while (true) {
                elapsedMs = SystemClock.elapsedRealtime() - base
                delay(50)
            }
        }
    }

    CoreCard {
        Text(
            formatStopwatch(elapsedMs),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    running = !running
                    haptics.confirm()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (running) "Pause" else if (elapsedMs > 0L) "Resume" else "Start")
            }
            OutlinedButton(
                onClick = {
                    laps.add(elapsedMs)
                    haptics.tap()
                },
                enabled = running,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Lap")
            }
        }
        TextButton(
            onClick = {
                running = false
                elapsedMs = 0L
                laps.clear()
            },
            enabled = elapsedMs > 0L,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Reset") }
        laps.toList().asReversed().forEachIndexed { reversedIndex, lapMs ->
            val index = laps.size - reversedIndex
            val previous = if (index >= 2) laps[index - 2] else 0L
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "Lap $index",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "+" + formatStopwatch(lapMs - previous) + "   " + formatStopwatch(lapMs),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared bits
// ---------------------------------------------------------------------------

@Composable
private fun Stepper(
    label: String,
    value: Int,
    suffix: String,
    min: Int,
    max: Int,
    step: Int,
    onChange: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = { onChange((value - step).coerceAtLeast(min)) }) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
        }
        Text(
            "$value$suffix",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.widthIn(min = 56.dp),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { onChange((value + step).coerceAtMost(max)) }) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $label")
        }
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

private fun formatStopwatch(ms: Long): String {
    val tenthsTotal = (ms / 100).coerceAtLeast(0L)
    val tenths = tenthsTotal % 10
    val seconds = (tenthsTotal / 10) % 60
    val minutes = tenthsTotal / 600
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}
