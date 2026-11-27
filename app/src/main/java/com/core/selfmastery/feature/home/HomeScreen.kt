package com.core.selfmastery.feature.home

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SelfImprovement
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.QuickActionRow
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.StatusDot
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

        DisciplineCard(
            streak = state.streakDays,
            best = state.bestStreak,
            nextMilestone = state.nextMilestone,
            checkedInToday = state.checkedInToday,
            onCheckIn = { vm.checkIn() },
            onOpen = { onNavigate(Destinations.DISCIPLINE) },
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

@Composable
private fun DisciplineCard(
    streak: Int,
    best: Int,
    nextMilestone: Int,
    checkedInToday: Boolean,
    onCheckIn: () -> Unit,
    onOpen: () -> Unit,
) {
    CoreCard(Modifier.padding(top = 8.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Discipline streak",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$streak",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "  days",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Best: $best days   •   Next milestone: $nextMilestone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (checkedInToday) {
                    StatusDot(color = MaterialTheme.colorScheme.primary, size = 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Checked in",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { DisciplineProgress(streak, nextMilestone) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!checkedInToday) {
                    Button(onClick = onCheckIn, modifier = Modifier.weight(1f)) {
                        Text("Daily check-in")
                    }
                }
                TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                    Text("Open discipline")
                }
            }
        }
    }
}

private fun DisciplineProgress(streak: Int, milestone: Int): Float =
    (streak.toFloat() / milestone).coerceIn(0f, 1f)

@Composable
private fun HydrationCard(
    waterMl: Int,
    targetMl: Int,
    onQuickAdd: () -> Unit,
    onOpen: () -> Unit,
) {
    CoreCard {
        Column {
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
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { if (targetMl > 0) (waterMl.toFloat() / targetMl).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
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
            Column {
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
                            StatusDot(MaterialTheme.colorScheme.error, size = 8.dp)
                        }
                    }
                }
                TextButton(onClick = onOpen) { Text("All tasks") }
            }
        }
    }
}

@Composable
private fun WindDownCard(bedtimeLabel: String, onOpen: () -> Unit, onBreathe: () -> Unit) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bedtime $bedtimeLabel", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Prepare for quality sleep with a wind-down routine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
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
