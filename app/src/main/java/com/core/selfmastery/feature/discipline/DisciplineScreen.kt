package com.core.selfmastery.feature.discipline

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreClickableCard
import com.core.selfmastery.core.design.components.CoreHero
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.StatusDot
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.ErrorRed
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.design.theme.MutedGreen
import com.core.selfmastery.core.design.theme.PrimaryYellow
import com.core.selfmastery.navigation.Destinations

@Composable
fun DisciplineScreen(onNavigate: (String) -> Unit) {
    val vm: DisciplineViewModel = viewModel(factory = DisciplineViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val d = state.dashboard
    val motion = LocalCoreMotion.current
    val haptics = rememberCoreHaptics()

    var showRelapseDialog by rememberSaveable { mutableStateOf(false) }
    var showCheckInDialog by rememberSaveable { mutableStateOf(false) }

    val milestoneProgress = DisciplineStats.milestoneProgress(d.currentStreak, d.nextMilestone)
    val animatedProgress by animateFloatAsState(
        targetValue = milestoneProgress.coerceIn(0f, 1f),
        animationSpec = motion.tweenOf(700, motion.emphasized),
        label = "disciplineMilestone",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ScreenHeader(
            eyebrow = "DISCIPLINE",
            title = "Your streak",
            subtitle = "Self-control is a skill you train daily.",
        )

        CoreHero {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "CURRENT STREAK",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${d.currentStreak}",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "  days",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        "Best ${d.bestStreak}  •  committed ${d.totalDays}  •  urges resisted ${d.urgesResistedTotal}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ProgressRing(
                    progress = animatedProgress,
                    size = 96.dp,
                    stroke = 9.dp,
                    label = "${(animatedProgress * 100).toInt()}%",
                    subLabel = "to ${d.nextMilestone}",
                )
            }

            if (!d.checkedInToday && !d.relapsedToday) {
                Button(
                    onClick = {
                        haptics.confirm()
                        showCheckInDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Confirm today's commitment")
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (d.relapsedToday) "Reset recorded today — honesty is progress."
                            else "Committed today. Keep the promise.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Emergency support is the one action that must never be buried.
        CoreClickableCard(onClick = { onNavigate(Destinations.EMERGENCY) }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBadge(Icons.Outlined.Shield, tint = MaterialTheme.colorScheme.error, size = 44.dp)
                Column(Modifier.weight(1f)) {
                    Text("Emergency urge support", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Breathing, grounding and a way through the next ten minutes. No judgment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionHeader("Milestones")
        MilestonesRow(streak = d.currentStreak, next = d.nextMilestone)

        SectionHeader("Last 8 weeks")
        HistoryGrid(entries = state.history.associateBy { it.date })

        SectionHeader("Reset without shame")
        CoreCard {
            Text(
                "A slip is data, not a verdict. Record it honestly, note the trigger, keep the progress you earned.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showRelapseDialog = true }) {
                Text("Record a reset", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showCheckInDialog) {
        CheckInDialog(
            onDismiss = { showCheckInDialog = false },
            onConfirm = { mood, note ->
                vm.checkIn(mood, note)
                showCheckInDialog = false
            },
        )
    }
    if (showRelapseDialog) {
        RelapseDialog(
            onDismiss = { showRelapseDialog = false },
            onConfirm = { note, triggers ->
                vm.recordRelapse(note, triggers)
                showRelapseDialog = false
            },
        )
    }
}

@Composable
private fun MilestonesRow(streak: Int, next: Int) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(DisciplineStats.MILESTONES) { milestone ->
            val reached = streak >= milestone
            val isNext = milestone == next
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = when {
                    reached -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    isNext -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                border = if (isNext) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) else null,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (reached) Icons.Outlined.Check else Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = if (reached || isNext) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$milestone",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (reached || isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "days",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isNext) {
                        Text(
                            "${(milestone - streak).coerceAtLeast(0)} to go",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryGrid(entries: Map<String, DisciplineEntry>) {
    val days = remember { historyWindow(56) }
    CoreCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            days.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { day ->
                        val status = statusFor(day, entries)
                        val color = when (status) {
                            DayStatus.COMMITTED -> PrimaryYellow
                            DayStatus.RELAPSED -> ErrorRed
                            DayStatus.MISSED -> MaterialTheme.colorScheme.outline
                            DayStatus.TODAY_OPEN -> MutedGreen
                            DayStatus.EMPTY -> Color.Transparent
                        }
                        if (status == DayStatus.TODAY_OPEN) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(1.5.dp, color),
                                modifier = Modifier.size(16.dp),
                            ) {}
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(PrimaryYellow, 10.dp)
                Spacer(Modifier.width(4.dp))
                Legend("committed")
                Spacer(Modifier.width(10.dp))
                StatusDot(ErrorRed, 10.dp)
                Spacer(Modifier.width(4.dp))
                Legend("reset")
                Spacer(Modifier.width(10.dp))
                StatusDot(MutedGreen, 10.dp)
                Spacer(Modifier.width(4.dp))
                Legend("today")
            }
        }
    }
}

@Composable
private fun Legend(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CheckInDialog(onDismiss: () -> Unit, onConfirm: (Int?, String?) -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    var mood by rememberSaveable { mutableStateOf(-1) }
    val moods = listOf("1", "2", "3", "4", "5")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily check-in") },
        text = {
            Column {
                Text("How is your resolve today?")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moods.forEachIndexed { index, label ->
                        Surface(
                            onClick = { mood = index + 1 },
                            shape = CircleShape,
                            color = if (mood == index + 1)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(10.dp),
                                color = if (mood == index + 1)
                                    MaterialTheme.colorScheme.onPrimary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reflection (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(if (mood > 0) mood else null, note.ifBlank { null })
            }) { Text("Commit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RelapseDialog(onDismiss: () -> Unit, onConfirm: (String?, String) -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    var triggers by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record a reset") },
        text = {
            Column {
                Text(
                    "No shame, no guilt. What happened, and what triggered it?",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = triggers,
                    onValueChange = { triggers = it },
                    label = { Text("Triggers (boredom, stress, phone...)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(note.ifBlank { null }, triggers) }) {
                Text("Record & restart")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
