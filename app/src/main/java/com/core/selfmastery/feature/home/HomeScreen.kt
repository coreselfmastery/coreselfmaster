package com.core.selfmastery.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.core.selfmastery.core.design.theme.WaterBlue
import kotlin.math.PI
import kotlin.math.sin
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.design.components.AnimatedCounter
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreClickableCard
import com.core.selfmastery.core.design.components.CoreHero
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.QuickActionRow
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.Sparkline
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.util.StoicQuotes
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.navigation.Destinations
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Home is the command center: one scrollable feed that answers "how am I doing,
 * what is next, and what should I do right now". Everything shown here is real
 * data from Room — no placeholder numbers.
 *
 * Built as a LazyColumn so long task lists stay cheap on a 3 GB phone.
 */
@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val toast = com.core.selfmastery.core.design.components.rememberCoreToast()
    var liveNow by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            liveNow = LocalDateTime.now()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = com.core.selfmastery.core.util.TimeUtils.formatFullDate(liveNow.toLocalDate()),
                title = buildString {
                    append(com.core.selfmastery.core.util.TimeUtils.greetingForNow(liveNow))
                    if (state.displayName.isNotBlank()) {
                        append(", ")
                        append(state.displayName)
                    }
                },
                subtitle = "Build discipline. Master yourself.",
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
        }

        item {
            Spacer(Modifier.height(6.dp))
            NowBar(
                seasonName = state.seasonName,
                cleanDays = state.cleanDays,
                streakDays = state.streakDays,
            )
        }

        item {
            Spacer(Modifier.height(10.dp))
            DailyRitualStrip(
                waterPct = (state.waterProgress * 100).toInt(),
                openTasks = state.activeTasks.count { !it.completed },
                onBreathe = { onNavigate(Destinations.breathing("box")) },
                onWater = { onNavigate(Destinations.HYDRATION) },
                onMove = { onNavigate(Destinations.WORKOUT) },
                onFocus = { onNavigate(Destinations.FOCUS) },
            )
        }

        item {
            Spacer(Modifier.height(10.dp))
            SmartTimeCard(now = liveNow, onNavigate = onNavigate)
        }

        item {
            Spacer(Modifier.height(8.dp))
            MomentumHero(
                streakDays = state.streakDays,
                bestStreak = state.bestStreak,
                nextMilestone = state.nextMilestone,
                milestoneProgress = state.milestoneProgress,
                checkedInToday = state.checkedInToday,
                tasksCompletedToday = state.completedToday,
                waterPct = (state.waterProgress * 100).toInt(),
                seasonName = state.seasonName,
                recentCheckIns = state.recentCheckIns,
                onCheckIn = {
                    vm.checkIn()
                    toast("Checked in. Today is locked in.")
                },
                onOpenDiscipline = { onNavigate(Destinations.DISCIPLINE) },
            )
        }

        item {
            Spacer(Modifier.height(10.dp))
            val openTasks = state.activeTasks.count { !it.completed }
            val taskTotal = state.completedToday + openTasks
            com.core.selfmastery.core.design.components.TripleRingCard(
                title = "TODAY AT A GLANCE",
                rings = listOf(
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Streak to day ${state.nextMilestone}",
                        progress = state.milestoneProgress,
                        color = MaterialTheme.colorScheme.primary,
                        valueText = "${state.streakDays} days",
                    ),
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Tasks done",
                        progress = if (taskTotal > 0) state.completedToday.toFloat() / taskTotal else 0f,
                        color = MaterialTheme.colorScheme.secondary,
                        valueText = "${state.completedToday} of $taskTotal",
                    ),
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Water goal",
                        progress = state.waterProgress,
                        color = WaterBlue,
                        valueText = "${(state.waterProgress * 100).toInt().coerceAtMost(100)}%",
                    ),
                ),
            )
        }

        if (state.pledge.isNotBlank()) {
            item {
                Spacer(Modifier.height(10.dp))
                CoreCard {
                    Text(
                        "YOUR REASON",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        "\u201C" + state.pledge + "\u201D",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            CoreAiEntry(onOpen = { onNavigate(Destinations.CORE_AI) })
        }

        item {
            Spacer(Modifier.height(12.dp))
            UpNextCard(
                nextAlarm = state.nextAlarm,
                nextReminder = state.nextReminder,
                onOpenAlarms = { onNavigate(Destinations.ALARMS) },
                onOpenReminders = { onNavigate(Destinations.REMINDERS) },
            )
        }

        item {
            Spacer(Modifier.height(12.dp))
            HydrationCard(
                waterMl = state.waterMl,
                targetMl = state.waterTargetMl,
                onQuickAdd = {
                    vm.addWater(250)
                    toast("+250 ml logged")
                },
                onOpen = { onNavigate(Destinations.HYDRATION) },
            )
        }

        item {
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
            Spacer(Modifier.height(10.dp))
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
        }

        item {
            SectionHeader(
                title = "Today's tasks",
                actionLabel = "All tasks",
                onAction = { onNavigate(Destinations.TASKS) },
            )
            TasksPreview(
                tasks = state.activeTasks,
                completedToday = state.completedToday,
                onToggle = { vm.toggleTask(it) },
                onOpen = { onNavigate(Destinations.TASKS) },
            )
        }

        item {
            SectionHeader("Stoic counsel")
            CounselCard(seasonId = state.seasonName.lowercase(Locale.US))
        }

        item {
            SectionHeader("Tonight")
            WindDownCard(
                bedtimeLabel = state.bedtimeLabel,
                onOpen = { onNavigate(Destinations.SLEEP) },
                onBreathe = { onNavigate(Destinations.breathing("bedtime")) },
            )
        }
    }
}

/**
 * The signature hero. Streak, milestone ring and today's momentum, all real.
 * The gradient is theme-aware, so light mode keeps the same structure without
 * the dark-green slab that used to fight the palette.
 */
@Composable
private fun MomentumHero(
    streakDays: Int,
    bestStreak: Int,
    nextMilestone: Int,
    milestoneProgress: Float,
    checkedInToday: Boolean,
    tasksCompletedToday: Int,
    waterPct: Int,
    seasonName: String,
    recentCheckIns: List<Float>,
    onCheckIn: () -> Unit,
    onOpenDiscipline: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val haptics = rememberCoreHaptics()
    val motion = LocalCoreMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = milestoneProgress.coerceIn(0f, 1f),
        animationSpec = motion.tweenOf(700, motion.emphasized),
        label = "momentum",
    )

    CoreHero {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "DAILY MOMENTUM",
                        color = accent,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 2.2.sp,
                    )
                    Spacer(Modifier.width(6.dp))
                    PulsingFlame(accent)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedCounter(
                        value = streakDays,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.displayMedium,
                    )
                    Text(
                        "  days",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Text(
                    "Best $bestStreak  •  next milestone $nextMilestone",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        "$seasonName season",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }
            ProgressRing(
                progress = animatedProgress,
                size = 96.dp,
                stroke = 9.dp,
                label = "${(animatedProgress * 100).toInt()}%",
                subLabel = "to $nextMilestone",
                accent = accent,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            HeroStat("$tasksCompletedToday", "tasks today")
            HeroStat("$waterPct%", "water goal")
            HeroStat("${(nextMilestone - streakDays).coerceAtLeast(0)}", "days to go")
        }

        if (recentCheckIns.any { it > 0f }) {
            Column {
                Text(
                    "LAST 7 DAYS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.5.sp,
                )
                Sparkline(
                    values = recentCheckIns,
                    maxValue = 1f,
                    modifier = Modifier.height(46.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!checkedInToday) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onCheckIn()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Daily check-in")
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Checked in today", color = accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            TextButton(onClick = onOpenDiscipline) {
                Text("Open discipline", color = accent)
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Entry point to the CORE AI console. */
@Composable
private fun CoreAiEntry(onOpen: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    CoreClickableCard(onClick = onOpen) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(Icons.Outlined.Bolt, tint = accent, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    "CORE AI",
                    color = accent,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 2.sp,
                )
                Text(
                    "Plan, log, ask — or talk with voice",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "On-device • voice mode • private",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Icon(
                Icons.Outlined.Mic,
                contentDescription = null,
                tint = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Next scheduled alarm and reminder — the "Up next" command-center card. */
@Composable
private fun UpNextCard(
    nextAlarm: NextUp?,
    nextReminder: NextUp?,
    onOpenAlarms: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.Alarm, size = 38.dp)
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
            UpNextRow(
                label = nextAlarm.label,
                detail = "Alarm · ${nextAlarm.detailLabel}",
                time = nextAlarm.timeLabel,
                onClick = onOpenAlarms,
            )
        }
        if (nextReminder != null) {
            UpNextRow(
                label = nextReminder.label,
                detail = "Reminder · ${nextReminder.detailLabel}",
                time = nextReminder.timeLabel,
                onClick = onOpenReminders,
            )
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
private fun UpNextRow(label: String, detail: String, time: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                time,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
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
    val accent = MaterialTheme.colorScheme.primary
    val progress = if (targetMl > 0) (waterMl.toFloat() / targetMl).coerceIn(0f, 1f) else 0f
    val haptics = rememberCoreHaptics()

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.WaterDrop, size = 38.dp)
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
                "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
        val transition = rememberInfiniteTransition(label = "homeWater")
        val wave by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "homeWaterWave",
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
        ) {
            val fillWidth = size.width * progress
            if (fillWidth <= 0f) return@Canvas
            clipRect(right = fillWidth) {
                drawRect(color = accent.copy(alpha = 0.82f))
                val path = Path()
                path.moveTo(0f, size.height * 0.32f)
                val steps = 32
                for (i in 0..steps) {
                    val x = size.width * i / steps
                    val y = size.height * 0.32f +
                        sin(i.toFloat() / steps * 2f * PI.toFloat() + wave * 2f * Math.PI.toFloat()) * 3.2f
                    path.lineTo(x, y)
                }
                path.lineTo(size.width, 0f)
                path.lineTo(0f, 0f)
                path.close()
                drawPath(path, color = Color.White.copy(alpha = 0.20f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    haptics.tap()
                    onQuickAdd()
                },
                modifier = Modifier.weight(1f),
            ) { Text("+250 ml") }
            TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("Open hydration") }
        }
    }
}

@Composable
private fun TasksPreview(
    tasks: List<TaskEntity>,
    completedToday: Int,
    onToggle: (TaskEntity) -> Unit,
    onOpen: () -> Unit,
) {
    val haptics = rememberCoreHaptics()
    if (tasks.isEmpty()) {
        CoreCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No open tasks", style = MaterialTheme.typography.titleMedium)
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
                val done = task.completed
                val titleColor by animateColorAsState(
                    targetValue = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    label = "taskColor",
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    Checkbox(
                        checked = done,
                        onCheckedChange = {
                            haptics.tap()
                            onToggle(task)
                        },
                    )
                    Text(
                        task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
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
private fun CounselCard(seasonId: String) {
    val accent = MaterialTheme.colorScheme.primary
    val voice = LocalCoreVoice.current
    var offset by remember { mutableIntStateOf(0) }
    val quote = StoicQuotes.forSeason(
        seasonId = seasonId,
        date = LocalDate.now().plusDays(offset.toLong()),
    )
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "STOIC COUNSEL",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                letterSpacing = 2.sp,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { voice?.speakCue("${quote.text}. ${quote.author}.") }) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Hear the quote", tint = accent)
            }
        }
        Text(quote.text, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "— ${quote.author}",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { offset += 1 }) { Text("Next") }
        }
    }
}

/** Live time, current season and clean days — a quick situational read. */
@Composable
private fun SmartTimeCard(now: LocalDateTime, onNavigate: (String) -> Unit) {
    val part = com.core.selfmastery.core.util.TimeUtils.dayPart(now)
    val title: String
    val body: String
    val primaryLabel: String
    val primaryRoute: String
    val secondaryLabel: String
    val secondaryRoute: String
    when (part) {
        "morning" -> {
            title = "Morning protocol"
            body = "Weigh in, drink water, then five slow minutes of breath before the phone gets loud."
            primaryLabel = "Morning photo"; primaryRoute = Destinations.GALLERY
            secondaryLabel = "5-min breath"; secondaryRoute = Destinations.breathing("morning")
        }
        "afternoon" -> {
            title = "Midday reset"
            body = "Eat without a screen, walk a little, then one box-breathing round to reset attention."
            primaryLabel = "Log food"; primaryRoute = Destinations.NUTRITION
            secondaryLabel = "Box breath"; secondaryRoute = Destinations.breathing("box")
        }
        "evening" -> {
            title = "Evening standard"
            body = "Train, photograph the work, eat early, then finish the day's non-negotiables."
            primaryLabel = "Workout"; primaryRoute = Destinations.WORKOUT
            secondaryLabel = "After photo"; secondaryRoute = Destinations.GALLERY
        }
        else -> {
            title = "Night wind-down"
            body = "Dim the screen, finish skincare, and breathe 4-7-8 until the body is ready for sleep."
            primaryLabel = "Sleep prep"; primaryRoute = Destinations.SLEEP
            secondaryLabel = "4-7-8 breath"; secondaryRoute = Destinations.breathing("478")
        }
    }
    CoreCard {
        Text(
            "RIGHT NOW • ${part.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.6.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onNavigate(primaryRoute) }, modifier = Modifier.weight(1f)) {
                Text(primaryLabel)
            }
            OutlinedButton(onClick = { onNavigate(secondaryRoute) }, modifier = Modifier.weight(1f)) {
                Text(secondaryLabel)
            }
        }
    }
}

@Composable
private fun NowBar(seasonName: String, cleanDays: Int, streakDays: Int) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalTime.now()
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ) {
            Text(
                com.core.selfmastery.core.util.TimeUtils.formatHourMinute(now.hour, now.minute),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            "$seasonName • $streakDays day streak" +
                if (cleanDays > 0) " • $cleanDays clean" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WindDownCard(bedtimeLabel: String, onOpen: () -> Unit, onBreathe: () -> Unit) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.SelfImprovement, size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Bedtime $bedtimeLabel", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Prepare for quality sleep with a wind-down routine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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


@Composable
private fun PulsingFlame(accent: Color) {
    val motion = LocalCoreMotion.current
    val transition = rememberInfiniteTransition(label = "streakFlame")
    val pulse by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "streakFlameScale",
    )
    Icon(
        Icons.Outlined.LocalFireDepartment,
        contentDescription = null,
        tint = accent,
        modifier = Modifier
            .size(16.dp)
            .graphicsLayer { scaleX = if (motion.enabled) pulse else 1f; scaleY = if (motion.enabled) pulse else 1f },
    )
}

@Composable
private fun DailyRitualStrip(
    waterPct: Int,
    openTasks: Int,
    onBreathe: () -> Unit,
    onWater: () -> Unit,
    onMove: () -> Unit,
    onFocus: () -> Unit,
) {
    val motion = LocalCoreMotion.current
    val haptics = rememberCoreHaptics()
    val transition = rememberInfiniteTransition(label = "ritual")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ritualPhase",
    )
    val rituals = listOf(
        Triple(Icons.Outlined.SelfImprovement, "Breathe", "2 min reset") to onBreathe,
        Triple(Icons.Outlined.WaterDrop, "Water", "$waterPct% goal") to onWater,
        Triple(Icons.Outlined.FitnessCenter, "Move", "$openTasks open tasks") to onMove,
        Triple(Icons.Outlined.Timer, "Focus", "one block") to onFocus,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rituals.forEachIndexed { index, (ritual, onClick) ->
            val bob = if (motion.enabled) sin((phase + index * 0.19f) * 2f * PI.toFloat()) * 2.4f else 0f
            Surface(
                onClick = {
                    haptics.tap()
                    onClick()
                },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationY = bob },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        if (ritual.second == "Water") WaterBlue.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                                        Color.Transparent,
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            ritual.first,
                            contentDescription = null,
                            tint = if (ritual.second == "Water") WaterBlue else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(ritual.second, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Text(
                        ritual.third,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
