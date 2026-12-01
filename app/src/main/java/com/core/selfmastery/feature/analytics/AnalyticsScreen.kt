package com.core.selfmastery.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.DisciplineRepository
import com.core.selfmastery.core.data.PracticeRepository
import com.core.selfmastery.core.data.ProgressInsights
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.data.UrgeAnalytics
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.data.WorkoutRepository
import com.core.selfmastery.core.design.components.AnimatedBarChart
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.StatTile
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AnalyticsUiState(
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val committedThisWeek: Int = 0,
    val waterTotalsWeek: List<Int> = emptyList(), // oldest -> newest
    val disciplineBooleansWeek: List<Boolean> = emptyList(),
    val workoutCountWeek: Int = 0,
    val practiceMinutesWeek: Int = 0,
    val focusMinutesWeek: Int = 0,
    val focusBlocksWeek: Int = 0,
    val tasksCompletedWeek: Int = 0,
    val urgeDays: List<Int> = emptyList(),
    val urgesTotal: Int = 0,
    val urgesResistedRate: Float = 0f,
    val cleanDays: Int = 0,
    val topTrigger: String? = null,
)

class AnalyticsViewModel(container: AppContainer) : ViewModel() {

    // combine() types at most 5 flows — nest two combines instead.
    private data class WeekCore(
        val dashboard: com.core.selfmastery.core.data.DisciplineStats.Dashboard,
        val entries: List<com.core.selfmastery.core.database.entity.DisciplineEntry>,
        val waterWeek: List<com.core.selfmastery.core.data.WaterRepository.DailyTotal>,
        val workouts: List<com.core.selfmastery.core.database.entity.WorkoutSession>,
        val practices: List<com.core.selfmastery.core.database.entity.PracticeSession>,
    )

    val uiState: StateFlow<AnalyticsUiState> = combine(
        combine(
            container.disciplineRepository.observeDashboard(),
            container.disciplineRepository.observeRecentEntries(30),
            container.waterRepository.observeDailyTotals(7),
            container.workoutRepository.observeAll(),
            container.practiceRepository.observeSince(TimeUtils.startOfDayMillis(LocalDate.now().minusDays(6))),
        ) { dashboard, entries, waterWeek, workouts, practices ->
            WeekCore(dashboard, entries, waterWeek, workouts, practices)
        },
        combine(
            container.taskRepository.observeCompleted(),
            container.urgeRepository.observeRecent(60),
            container.focusRepository.observeSince(TimeUtils.startOfDayMillis(LocalDate.now().minusDays(6))),
        ) { completedTasks, urges, focusSessions ->
            Triple(completedTasks, urges, focusSessions)
        },
        container.waterRepository.observeRecentEntries(60),
    ) { core, weekExtra, waterRecent ->
        val (completedTasks, urges, focusSessions) = weekExtra
        latestPatternInput = com.core.selfmastery.core.data.PatternInput(
            workoutAt = core.workouts.map { it.createdAt },
            waterAt = waterRecent.map { it.timestamp },
            checkInAt = core.entries.filter { it.checkedIn }.map { it.updatedAt },
            focusAt = focusSessions.map { it.startedAt },
        )
        val weekStart = LocalDate.now().minusDays(6)
        val byDate = core.entries.associateBy { it.date }
        AnalyticsUiState(
            streakDays = core.dashboard.currentStreak,
            bestStreak = core.dashboard.bestStreak,
            committedThisWeek = (0..6).count { offset ->
                val date = weekStart.plusDays(offset.toLong())
                val e = byDate[date.toString()]
                e != null && e.checkedIn && !e.relapsed
            },
            waterTotalsWeek = core.waterWeek.map { it.totalMl },
            disciplineBooleansWeek = (0..6).map { offset ->
                val e = byDate[weekStart.plusDays(offset.toLong()).toString()]
                e != null && e.checkedIn && !e.relapsed
            },
            workoutCountWeek = core.workouts.count { it.date >= weekStart.toString() },
            practiceMinutesWeek = core.practices.sumOf { it.durationSec } / 60,
            focusMinutesWeek = focusSessions.sumOf { it.actualMin },
            focusBlocksWeek = focusSessions.size,
            tasksCompletedWeek = completedTasks.count { (it.completedAt ?: 0) >= TimeUtils.startOfDayMillis(weekStart) },
            urgeDays = UrgeAnalytics.byDay(urges, 14),
            urgesTotal = urges.size,
            urgesResistedRate = UrgeAnalytics.summary(urges).resistedRate,
            cleanDays = UrgeAnalytics.cleanDays(urges),
            topTrigger = UrgeAnalytics.summary(urges).topTrigger,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    /** v1.1 learned patterns — history turned into readable habits.
     *  Re-learned from the latest raw data snapshot whenever data changes. */
    private var latestPatternInput = com.core.selfmastery.core.data.PatternInput()

    val patterns: StateFlow<List<com.core.selfmastery.core.data.PatternInsight>> = uiState
        .map { com.core.selfmastery.core.data.PatternLearner.learn(latestPatternInput) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        val Factory = VM.factory { AnalyticsViewModel(it) }
    }
}

@Composable
fun AnalyticsScreen(onNavigate: (String) -> Unit) {
    val vm: AnalyticsViewModel = viewModel(factory = AnalyticsViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val patterns by vm.patterns.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "PROGRESS",
                title = "Measured, not guessed",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
        }

        item {
            Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                StatTile(
                    icon = Icons.Outlined.LocalFireDepartment,
                    value = "${state.streakDays}d",
                    caption = "Current streak",
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Outlined.Analytics,
                    value = "${state.bestStreak}d",
                    caption = "Best streak",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                StatTile(
                    icon = Icons.Outlined.Timer,
                    value = "${state.practiceMinutesWeek}m",
                    caption = "Mindfulness this week",
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Outlined.Analytics,
                    value = "${state.workoutCountWeek}",
                    caption = "Workouts this week",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                StatTile(
                    icon = Icons.Outlined.Timer,
                    value = "${state.focusMinutesWeek}m",
                    caption = "Focused this week",
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Outlined.Timer,
                    value = "${state.focusBlocksWeek}",
                    caption = "Focus blocks",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            val insights = remember(state) {
                ProgressInsights.weekly(
                    waterTotals = state.waterTotalsWeek,
                    committedDays = state.committedThisWeek,
                    workouts = state.workoutCountWeek,
                    practiceMinutes = state.practiceMinutesWeek,
                    focusMinutes = state.focusMinutesWeek,
                    focusBlocks = state.focusBlocksWeek,
                    tasksCompleted = state.tasksCompletedWeek,
                    urgesLogged = state.urgesTotal,
                    resistedRate = state.urgesResistedRate,
                    topTrigger = state.topTrigger,
                )
            }
            SectionHeader("CORE read this week")
            CoreCard {
                insights.forEachIndexed { index, insight ->
                    if (index > 0) Spacer(Modifier.height(12.dp))
                    Text(
                        insight.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        insight.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // v1.1: learned patterns from the owner's own history.
            if (patterns.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionHeader("Learned patterns")
                CoreCard {
                    patterns.forEachIndexed { index, insight ->
                        if (index > 0) Spacer(Modifier.height(12.dp))
                        Text(
                            insight.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            insight.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { SectionHeader("Discipline — last 7 days") }
        item {
            CoreCard {
                AnimatedBarChart(
                    values = state.disciplineBooleansWeek.map { if (it) 1f else 0f },
                    target = 1f,
                    barHeight = 96.dp,
                )
                Text(
                    "${state.committedThisWeek} of 7 days committed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        item { SectionHeader("Hydration — last 7 days (liters)") }
        item {
            CoreCard {
                AnimatedBarChart(
                    values = state.waterTotalsWeek.map { it.toFloat() },
                    barHeight = 120.dp,
                )
            }
        }

        item { SectionHeader("Urge control — last 14 days") }
        item {
            CoreCard {
                val topTrigger = state.topTrigger
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        icon = Icons.Outlined.Analytics,
                        value = "${state.urgesTotal}",
                        caption = "urges logged",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        icon = Icons.Outlined.Analytics,
                        value = "${(state.urgesResistedRate * 100).toInt()}%",
                        caption = "resisted",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        icon = Icons.Outlined.LocalFireDepartment,
                        value = "${state.cleanDays}",
                        caption = "clean days",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                AnimatedBarChart(
                    values = state.urgeDays.map { it.toFloat() },
                    barHeight = 100.dp,
                )
                Text(
                    if (topTrigger.isNullOrBlank()) "Log urges on Discipline to reveal patterns."
                    else "Most common trigger: ${topTrigger.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        item { SectionHeader("Tasks completed this week") }
        item {
            CoreCard {
                Text(
                    "${state.tasksCompletedWeek} tasks closed. Every closed task is a promise kept to yourself.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
