package com.core.selfmastery.feature.discipline

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.DisciplineSeasons
import com.core.selfmastery.core.data.DisciplineSeason
import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.data.UrgeAnalytics
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.design.components.AnimatedBarChart
import com.core.selfmastery.core.design.components.AnimatedCounter
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreClickableCard
import com.core.selfmastery.core.design.components.CoreHero
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.HeatStrip
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.MilestoneCelebration
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.Sparkline
import com.core.selfmastery.core.design.components.StatTile
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.design.theme.ErrorRed
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.design.theme.MutedGreen
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.navigation.Destinations
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun DisciplineScreen(onNavigate: (String) -> Unit) {
    val vm: DisciplineViewModel = viewModel(factory = DisciplineViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val d = state.dashboard
    val motion = LocalCoreMotion.current
    val haptics = rememberCoreHaptics()
    val voice = LocalCoreVoice.current
    val sfx = (LocalContext.current.applicationContext as CoreApp).container.sfx

    var showRelapseDialog by rememberSaveable { mutableStateOf(false) }
    var showCheckInDialog by rememberSaveable { mutableStateOf(false) }
    var showUrgeDialog by rememberSaveable { mutableStateOf(false) }
    var showUrgeSurf by rememberSaveable { mutableStateOf(false) }
    var celebration by remember { mutableIntStateOf(0) }
    var lastStreak by remember { mutableIntStateOf(d.currentStreak) }

    LaunchedEffect(d.currentStreak) {
        if (d.currentStreak > lastStreak && d.currentStreak in DisciplineStats.MILESTONES) {
            celebration = d.currentStreak
            haptics.confirm()
            voice?.speakCue("${d.currentStreak} days. You are becoming the man you promised to be.")
        }
        lastStreak = d.currentStreak
    }

    val season = DisciplineSeasons.forStreak(d.currentStreak)
    val nextSeason = DisciplineSeasons.next(d.currentStreak)
    val seasonProgress = DisciplineSeasons.progress(d.currentStreak)
    val animatedSeason by animateFloatAsState(
        targetValue = seasonProgress,
        animationSpec = motion.tweenOf(900, motion.emphasized),
        label = "seasonProgress",
    )
    val streakHistory = state.history.associateBy { it.date }
    val last14 = (13 downTo 0).map { offset ->
        val date = LocalDate.now().minusDays(offset.toLong()).toString()
        val entry = streakHistory[date]
        if (entry?.checkedIn == true && entry.relapsed != true) 1f else 0f
    }
    val urgeSummary = UrgeAnalytics.summary(state.urges)
    val urgeDays = UrgeAnalytics.byDay(state.urges, 14)
    val urgeBuckets = UrgeAnalytics.byTimeBucket(state.urges)
    val triggers = UrgeAnalytics.byTrigger(state.urges)
    val cleanDays = UrgeAnalytics.cleanDays(state.urges)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "DISCIPLINE",
                title = "${season.name} season",
                subtitle = season.motto,
                trailing = {
                    androidx.compose.material3.IconButton(onClick = { onNavigate(Destinations.ANALYTICS) }) {
                        Icon(Icons.AutoMirrored.Outlined.ShowChart, contentDescription = "Progress analytics")
                    }
                },
            )
        }

        item {
            if (settings.pledgeText.isBlank()) {
                CoreClickableCard(onClick = { onNavigate(Destinations.SETTINGS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.Edit, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Write your reason", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "One sentence you will read when the urge is loud. Shown here and on Emergency.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                PledgeCard(text = settings.pledgeText, onEdit = { onNavigate(Destinations.SETTINGS) })
            }
        }

        item {
            CoreHero(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "CURRENT STREAK",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 2.sp,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedCounter(
                                value = d.currentStreak,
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
                            "Best ${d.bestStreak} • committed ${d.totalDays} • urges resisted ${d.urgesResistedTotal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SeasonChip(season.name)
                            nextSeason?.let { SeasonChip("${DisciplineSeasons.daysToNext(d.currentStreak)}d → ${it.name}") }
                        }
                    }
                    ProgressRing(
                        progress = animatedSeason,
                        size = 104.dp,
                        stroke = 9.dp,
                        label = "${(animatedSeason * 100).toInt()}%",
                        subLabel = nextSeason?.name ?: "Legend",
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (!d.checkedInToday && !d.relapsedToday) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            showCheckInDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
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
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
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

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showUrgeSurf = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Urge surf")
                    }
                    OutlinedButton(
                        onClick = { showUrgeDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Log an urge")
                    }
                }
            }
        }

        item { SectionHeader("Urge control") }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UrgeTool(
                    icon = Icons.Outlined.SelfImprovement,
                    title = "Breathe",
                    subtitle = "Slow the body",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        onNavigate(Destinations.breathing("slow"))
                    },
                )
                UrgeTool(
                    icon = Icons.Outlined.Bolt,
                    title = "Surf 90s",
                    subtitle = "Ride the wave",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        showUrgeSurf = true
                    },
                )
                UrgeTool(
                    icon = Icons.Outlined.Shield,
                    title = "Emergency",
                    subtitle = "Get help now",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        onNavigate(Destinations.EMERGENCY)
                    },
                )
            }
        }

        item { SectionHeader("Season path") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(DisciplineSeasons.ALL, key = { it.id }) { item ->
                    SeasonCard(
                        season = item,
                        streak = d.currentStreak,
                        isCurrent = item.id == season.id,
                    )
                }
            }
        }

        item { SectionHeader("Momentum") }
        item {
            CoreCard {
                Text("Check-ins, last 14 days", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Sparkline(values = last14, maxValue = 1f)
                Text(
                    "${last14.count { it > 0f }} of 14 days committed. " +
                        "Today is ${if (d.checkedInToday) "closed strong" else "still open"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            val thisWeek = last14.takeLast(7).count { it > 0f }
            val previousWeek = last14.take(7).count { it > 0f }
            val delta = thisWeek - previousWeek
            com.core.selfmastery.core.design.components.TripleRingCard(
                title = when {
                    delta > 0 -> "WEEKLY REVIEW: UP $delta ON LAST WEEK"
                    delta < 0 -> "WEEKLY REVIEW: DOWN ${-delta} ON LAST WEEK"
                    else -> "WEEKLY REVIEW: HOLDING STEADY"
                },
                rings = listOf(
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Check-ins this week",
                        progress = thisWeek / 7f,
                        color = MaterialTheme.colorScheme.primary,
                        valueText = "$thisWeek of 7",
                    ),
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Urges resisted",
                        progress = urgeSummary.resistedRate,
                        color = MaterialTheme.colorScheme.secondary,
                        valueText = if (urgeSummary.total == 0) "None logged" else "${urgeSummary.resisted} of ${urgeSummary.total}",
                    ),
                    com.core.selfmastery.core.design.components.RingSpec(
                        label = "Progress to next milestone",
                        progress = d.currentStreak.toFloat() / d.nextMilestone.coerceAtLeast(1),
                        color = MaterialTheme.colorScheme.tertiary,
                        valueText = "${d.currentStreak} of ${d.nextMilestone} days",
                    ),
                ),
            )
        }

        item {
            SectionHeader(
                "Urge patterns",
                actionLabel = if (state.urges.isEmpty()) null else "Log",
                onAction = if (state.urges.isEmpty()) null else ({ showUrgeDialog = true }),
            )
        }
        item {
            if (state.urges.isEmpty()) {
                CoreCard {
                    EmptyState(
                        icon = Icons.Outlined.Bolt,
                        title = "No urge logged yet",
                        hint = "When one hits, log it. Patterns beat willpower. The 90-second urge-surf timer is above.",
                    )
                }
            } else {
                CoreCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(
                            icon = Icons.Outlined.Bolt,
                            value = "${urgeSummary.total}",
                            caption = "logged",
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            icon = Icons.Outlined.Shield,
                            value = "${(urgeSummary.resistedRate * 100).toInt()}%",
                            caption = "resisted",
                            modifier = Modifier.weight(1f),
                            accent = MutedGreen,
                        )
                        StatTile(
                            icon = Icons.Outlined.CheckCircle,
                            value = "$cleanDays",
                            caption = "clean days",
                            modifier = Modifier.weight(1f),
                            accent = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Episodes, last 14 days", style = MaterialTheme.typography.titleSmall)
                    AnimatedBarChart(
                        values = urgeDays.map { it.toFloat() },
                        target = null,
                        barHeight = 92.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Most common trigger: ${urgeSummary.topTrigger?.replaceFirstChar { it.uppercase() } ?: "not enough data"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (triggers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            triggers.forEach { (trigger, count) ->
                                TriggerChip("$trigger · $count")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Time of day", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    HeatStrip(values = urgeBuckets)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("0–4", "4–8", "8–12", "12–16", "16–20", "20–24").forEach {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Milestones") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DisciplineStats.MILESTONES) { milestone ->
                    MilestoneChip(
                        milestone = milestone,
                        current = d.currentStreak,
                        next = d.nextMilestone,
                    )
                }
            }
        }

        item { SectionHeader("Last 8 weeks") }
        item {
            CoreCard {
                HistoryGrid(entries = state.history)
                Spacer(Modifier.height(8.dp))
                HistoryLegend()
            }
        }

        item { SectionHeader("Reset without shame") }
        item {
            CoreCard {
                Text(
                    "A slip is data, not a verdict. Record it honestly, note the trigger, " +
                        "keep the progress you earned. The streak restarts; the man does not.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showRelapseDialog = true }) {
                        Text("Record a reset", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { onNavigate(Destinations.EMERGENCY) }) {
                        Text("Emergency support")
                    }
                }
            }
        }
    }

    if (showCheckInDialog) {
        CheckInDialog(
            onDismiss = { showCheckInDialog = false },
            onConfirm = { mood, note ->
                vm.checkIn(mood, note)
                showCheckInDialog = false
                haptics.confirm()
                sfx.success()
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
    if (showUrgeDialog) {
        UrgeDialog(
            onDismiss = { showUrgeDialog = false },
            onSave = { intensity, trigger, resisted, note ->
                vm.logUrge(intensity, trigger, resisted, 0, note)
                showUrgeDialog = false
                haptics.confirm()
            },
        )
    }
    if (showUrgeSurf) {
        UrgeSurfDialog(
            onDismiss = { showUrgeSurf = false },
            onFinish = { resisted, seconds, trigger ->
                vm.logUrge(if (resisted) 3 else 4, trigger.ifBlank { "urge surf" }, resisted, seconds, "")
                showUrgeSurf = false
                if (resisted) sfx.success() else sfx.tap()
            },
        )
    }

    MilestoneCelebration(
        visible = celebration > 0,
        milestone = celebration,
        message = "You have held the line for $celebration days. This is who you are becoming.",
        onDismiss = { celebration = 0 },
    )
}

@Composable
private fun PledgeCard(text: String, onEdit: () -> Unit) {
    CoreCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "YOUR REASON",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.sp,
                )
                Text(
                    "\u201C$text\u201D",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TextButton(onClick = onEdit) { Text("Edit") }
        }
    }
}

@Composable
private fun SeasonChip(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SeasonCard(season: DisciplineSeason, streak: Int, isCurrent: Boolean) {
    val progress = season.progress(streak)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.width(168.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                season.name,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                season.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isCurrent) MaterialTheme.colorScheme.primary else MutedGreen),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (season.startDay > streak) "Starts day ${season.startDay + 1}"
                else "${(progress * 100).toInt()}% complete",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TriggerChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MilestoneChip(milestone: Int, current: Int, next: Int) {
    val done = current >= milestone
    val isNext = milestone == next
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            done -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            isNext -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier.width(96.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Outlined.EmojiEvents,
                contentDescription = null,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                "${milestone}d",
                style = MaterialTheme.typography.titleMedium,
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                when {
                    done -> "earned"
                    isNext -> "${milestone - current} to go"
                    else -> "locked"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryGrid(entries: List<DisciplineEntry>) {
    val map = entries.associateBy { it.date }
    val dates = remember { historyWindow(56) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        dates.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                week.forEach { date ->
                    val status = statusFor(date, map)
                    val color = when (status) {
                        DayStatus.COMMITTED -> MutedGreen
                        DayStatus.RELAPSED -> ErrorRed
                        DayStatus.MISSED -> MaterialTheme.colorScheme.surfaceContainerHighest
                        DayStatus.TODAY_OPEN -> MaterialTheme.colorScheme.primary
                        DayStatus.EMPTY -> Color.Transparent
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(color.copy(alpha = if (status == DayStatus.TODAY_OPEN) 0.35f else 0.85f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLegend() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendDot("Committed", MutedGreen)
        LegendDot("Reset", ErrorRed)
        LegendDot("Missed", MaterialTheme.colorScheme.surfaceContainerHighest)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CheckInDialog(onDismiss: () -> Unit, onConfirm: (Int?, String?) -> Unit) {
    var mood by rememberSaveable { mutableIntStateOf(0) }
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Close the day strong") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How was today's control?", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        PillChip(text = "$value", selected = mood == value, onClick = { mood = value })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mood.takeIf { it > 0 }, note.ifBlank { null }) }) {
                Text("Confirm")
            }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "No shame. Name the trigger so the next attempt is smarter.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = triggers,
                    onValueChange = { triggers = it },
                    label = { Text("Trigger (e.g. late night, stress)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("What happened? (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(note.ifBlank { null }, triggers) }) {
                Text("Record honestly", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun UrgeDialog(
    onDismiss: () -> Unit,
    onSave: (Int, String, Boolean, String) -> Unit,
) {
    var intensity by rememberSaveable { mutableIntStateOf(3) }
    var trigger by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val triggerOptions = listOf("Stress", "Boredom", "Loneliness", "Late night", "Phone", "Anger", "Other")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log an urge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Intensity", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        PillChip(text = "$value", selected = intensity == value, onClick = { intensity = value })
                    }
                }
                Text("Trigger (optional)", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    triggerOptions.forEach { option ->
                        PillChip(text = option, selected = trigger == option, onClick = {
                            trigger = if (trigger == option) "" else option
                        })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(intensity, trigger, true, note) }) {
                Text("I rode it out", color = MutedGreen)
            }
        },
        dismissButton = {
            TextButton(onClick = { onSave(intensity, trigger, false, note) }) {
                Text("I slipped", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

/**
 * 90-second urge surf. The wave metaphor is literal: the ring drains, the
 * owner breathes, and the episode is logged with its real duration.
 */
@Composable
private fun UrgeSurfDialog(
    onDismiss: () -> Unit,
    onFinish: (resisted: Boolean, seconds: Int, trigger: String) -> Unit,
) {
    val voice = LocalCoreVoice.current
    var remaining by rememberSaveable { mutableIntStateOf(90) }
    var trigger by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        voice?.speakCue("Ride the wave. Breathe in. The urge peaks, then it falls.")
        while (remaining > 0) {
            delay(1_000)
            remaining -= 1
        }
        voice?.speakCue("The wave has passed. You are still here.")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Urge surf — 90 seconds") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProgressRing(
                    progress = remaining / 90f,
                    size = 150.dp,
                    stroke = 10.dp,
                    label = "$remaining",
                    subLabel = "seconds",
                )
                Text(
                    "Breathe slowly. Do not fight the urge; watch it rise and fall. " +
                        "It cannot hold this intensity for long.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Stress", "Boredom", "Late night", "Lonely").forEach { option ->
                        PillChip(text = option, selected = trigger == option, onClick = {
                            trigger = if (trigger == option) "" else option
                        })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onFinish(true, 90 - remaining, trigger) }) {
                Text("I rode it out", color = MutedGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { onFinish(false, 90 - remaining, trigger) }) {
                Text("I slipped", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}


@Composable
private fun UrgeTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.height(104.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}
