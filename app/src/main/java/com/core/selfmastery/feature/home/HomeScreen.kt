package com.core.selfmastery.feature.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.QuickActionRow
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.navigation.Destinations

@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ScreenHeader(
            title = buildString {
                append(state.greeting)
                if (state.displayName.isNotBlank()) {
                    append(", ")
                    append(state.displayName)
                }
            },
            subtitle = state.dateLabel,
            trailing = {
                Row {
                    IconButton(onClick = { onNavigate(Destinations.SEARCH) }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { onNavigate(Destinations.SETTINGS) }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                }
            },
        )

        MomentumCard(
            streakDays = state.streakDays,
            bestStreak = state.bestStreak,
            nextMilestone = state.nextMilestone,
            milestoneProgress = state.milestoneProgress,
            checkedInToday = state.checkedInToday,
            tasksCompletedToday = state.completedToday,
            waterPct = (state.waterProgress * 100).toInt(),
            onCheckIn = { vm.checkIn() },
            onOpenDiscipline = { onNavigate(Destinations.DISCIPLINE) },
        )

        Spacer(Modifier.height(12.dp))

        CoreAiCard(onOpen = { onNavigate(Destinations.CORE_AI) })

        Spacer(Modifier.height(12.dp))

        UpNextCard(
            nextAlarm = state.nextAlarm,
            nextReminder = state.nextReminder,
            onOpenAlarms = { onNavigate(Destinations.ALARMS) },
            onOpenReminders = { onNavigate(Destinations.REMINDERS) },
        )

        Spacer(Modifier.height(12.dp))

        HydrationCard(
            waterMl = state.waterMl,
            targetMl = state.waterTargetMl,
            onQuickAdd = { vm.addWater(250) },
            onOpen = { onNavigate(Destinations.HYDRATION) },
        )

        SectionHeader("Quick actions")
        QuickActionRow(
            actions = listOf(
                Icons.Outlined.SelfImprovement to "Breathe",
                Icons.Outlined.AddTask to "Tasks",
                Icons.Outlined.Book to "Journal",
                Icons.Outlined.FitnessCenter to "Workout",
            ),
            onItemClick = { index ->
                when (index) {
                    0 -> onNavigate(Destinations.BREATHING)
                    1 -> onNavigate(Destinations.TASKS)
                    2 -> onNavigate(Destinations.JOURNAL)
                    3 -> onNavigate(Destinations.WORKOUT)
                }
            },
        )
        QuickActionRow(
            actions = listOf(
                Icons.Outlined.Alarm to "Alarms",
                Icons.Outlined.Timer to "Focus",
                Icons.Outlined.MusicNote to "Music",
                Icons.Outlined.BarChart to "Stats",
            ),
            onItemClick = { index ->
                when (index) {
                    0 -> onNavigate(Destinations.ALARMS)
                    1 -> onNavigate(Destinations.FOCUS)
                    2 -> onNavigate(Destinations.MUSIC)
                    3 -> onNavigate(Destinations.ANALYTICS)
                }
            },
        )

        SectionHeader("Today's tasks")
        TasksPreview(
            tasks = state.activeTasks,
            completedToday = state.completedToday,
            onToggle = { vm.toggleTask(it) },
            onOpen = { onNavigate(Destinations.TASKS) },
        )

        SectionHeader("Today's stoic counsel")
        CoreCard {
            Text(
                "\u201C${com.core.selfmastery.core.util.StoicQuotes.forDate().text}\u201D",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "— ${com.core.selfmastery.core.util.StoicQuotes.forDate().author}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        SectionHeader("Tonight")
        WindDownCard(
            bedtimeLabel = state.bedtimeLabel,
            onOpen = { onNavigate(Destinations.SLEEP) },
            onBreathe = { onNavigate(Destinations.breathing("bedtime")) },
        )

        Spacer(Modifier.height(24.dp))
    }
}

/**
 * The signature dark hero card. Every number on it is real: streak from the
 * discipline database, tasks completed today from the task history, water
 * percentage from today's logged water.
 */
@Composable
private fun MomentumCard(
    streakDays: Int,
    bestStreak: Int,
    nextMilestone: Int,
    milestoneProgress: Float,
    checkedInToday: Boolean,
    tasksCompletedToday: Int,
    waterPct: Int,
    onCheckIn: () -> Unit,
    onOpenDiscipline: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = milestoneProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "momentum",
    )
    val accent = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF20251F),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "DAILY MOMENTUM",
                        color = accent,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.8.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$streakDays",
                            color = Color.White,
                            style = MaterialTheme.typography.displayMedium,
                        )
                        Text(
                            "  days",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        "Best $bestStreak • Next milestone $nextMilestone",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        if (checkedInToday) "Checked in" else "Not checked in",
                        color = if (checkedInToday) accent else Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(9.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                MomentumStat(
                    value = "$tasksCompletedToday",
                    label = "tasks done today",
                    modifier = Modifier.weight(1f),
                )
                MomentumStat(
                    value = "$waterPct%",
                    label = "water goal",
                    modifier = Modifier.weight(1f),
                )
                MomentumStat(
                    value = "${(animatedProgress * 100).toInt()}%",
                    label = "to milestone",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!checkedInToday) {
                    Button(onClick = onCheckIn, modifier = Modifier.weight(1f)) {
                        Text("Daily check-in")
                    }
                }
                TextButton(onClick = onOpenDiscipline, modifier = Modifier.weight(1f)) {
                    Text("Open discipline", color = accent)
                }
            }
        }
    }
}

@Composable
private fun MomentumStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            value,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Entry point to the CORE AI console. */
@Composable
private fun CoreAiCard(onOpen: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF20251F),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.5f), accent.copy(alpha = 0.15f))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, tint = accent)
            }
            Column(Modifier.weight(1f)) {
                Text("CORE AI", color = accent, style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp)
                Text(
                    "Plan your day, log anything, ask your numbers",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "On-device • rule-based • private",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(
                "→",
                color = accent,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

/** Next scheduled alarm and reminder — the "Up next" command-center rows (spec §13). */
@Composable
private fun UpNextCard(
    nextAlarm: com.core.selfmastery.feature.home.NextUp?,
    nextReminder: com.core.selfmastery.feature.home.NextUp?,
    onOpenAlarms: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Alarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Up next", style = MaterialTheme.typography.titleMedium)
                if (nextAlarm == null && nextReminder == null) {
                    Text(
                        "Nothing scheduled. Alarms and reminders appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (nextAlarm != null) {
            Surface(
                onClick = onOpenAlarms,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            nextAlarm.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Alarm · ${nextAlarm.detailLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        nextAlarm.timeLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (nextReminder != null) {
            Surface(
                onClick = onOpenReminders,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            nextReminder.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Reminder · ${nextReminder.detailLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        nextReminder.timeLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (nextAlarm == null && nextReminder == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenAlarms, modifier = Modifier.weight(1f)) { Text("Set alarm") }
                TextButton(onClick = onOpenReminders, modifier = Modifier.weight(1f)) { Text("Add reminder") }
            }
        }
    }
}

@Composable
private fun HydrationCard(
    waterMl: Int,
    targetMl: Int,
    onQuickAdd: () -> Unit,
    onOpen: () -> Unit,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.WaterDrop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Hydration", style = MaterialTheme.typography.titleMedium)
                Text(
                    String.format(java.util.Locale.US, "%.1f L of %.1f L", waterMl / 1000f, targetMl / 1000f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${(if (targetMl > 0) waterMl * 100 / targetMl else 0)}%",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { if (targetMl > 0) (waterMl.toFloat() / targetMl).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onQuickAdd, modifier = Modifier.weight(1f)) {
                Text("+250 ml")
            }
            TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                Text("Open hydration")
            }
        }
    }
}

@Composable
private fun TasksPreview(
    tasks: List<com.core.selfmastery.core.database.entity.TaskEntity>,
    completedToday: Int,
    onToggle: (com.core.selfmastery.core.database.entity.TaskEntity) -> Unit,
    onOpen: () -> Unit,
) {
    if (tasks.isEmpty()) {
        CoreCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "No open tasks",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (completedToday > 0) "$completedToday completed today — nice work."
                    else "Add a task to plan your day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpen) { Text("Open tasks") }
            }
        }
    } else {
        CoreCard {
            tasks.forEach { task ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = task.completed,
                        onCheckedChange = { onToggle(task) },
                    )
                    Text(
                        task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (task.priority >= 2) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                }
            }
            TextButton(onClick = onOpen) { Text("All tasks") }
        }
    }
}

@Composable
private fun WindDownCard(bedtimeLabel: String, onOpen: () -> Unit, onBreathe: () -> Unit) {
    CoreCard {
        Text("Bedtime $bedtimeLabel", style = MaterialTheme.typography.titleMedium)
        Text(
            "Prepare for quality sleep with a wind-down routine.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onBreathe, modifier = Modifier.weight(1f)) {
                Text("Bedtime breathing")
            }
            TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                Text("Sleep plan")
            }
        }
    }
}
