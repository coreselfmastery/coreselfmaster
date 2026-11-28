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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.data.WorkoutRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.StatTile
import com.core.selfmastery.core.design.theme.PrimaryYellow
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AnalyticsUiState(
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val committedThisWeek: Int = 0,
    val waterTotalsWeek: List<Int> = emptyList(), // oldest -> newest
    val disciplineBooleansWeek: List<Boolean> = emptyList(),
    val workoutCountWeek: Int = 0,
    val practiceMinutesWeek: Int = 0,
    val tasksCompletedWeek: Int = 0,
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
        container.taskRepository.observeCompleted(),
    ) { core, completedTasks ->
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
            tasksCompletedWeek = completedTasks.count { (it.completedAt ?: 0) >= TimeUtils.startOfDayMillis(weekStart) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    companion object {
        val Factory = VM.factory { AnalyticsViewModel(it) }
    }
}

@Composable
fun AnalyticsScreen(onNavigate: (String) -> Unit) {
    val vm: AnalyticsViewModel = viewModel(factory = AnalyticsViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Progress",
                subtitle = "Measured, not guessed.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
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

        item { SectionHeader("Discipline — last 7 days") }
        item {
            CoreCard {
                WeekBooleanBar(values = state.disciplineBooleansWeek)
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
                WaterBars(totals = state.waterTotalsWeek)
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

@Composable
private fun WeekBooleanBar(values: List<Boolean>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        if (values.isEmpty()) return@Canvas
        val gap = 10f
        val barWidth = (size.width - gap * (values.size - 1)) / values.size
        values.forEachIndexed { index, committed ->
            drawRoundRect(
                color = if (committed) PrimaryYellow else PrimaryYellow.copy(alpha = 0.18f),
                topLeft = Offset(index * (barWidth + gap), size.height - 48f),
                size = Size(barWidth, 48f),
                cornerRadius = CornerRadius(10f, 10f),
            )
        }
    }
}

@Composable
private fun WaterBars(totals: List<Int>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        if (totals.isEmpty()) return@Canvas
        val max = maxOf(totals.max().toFloat(), 1f)
        val gap = 10f
        val barWidth = (size.width - gap * (totals.size - 1)) / totals.size
        totals.forEachIndexed { index, total ->
            val h = (total / max) * (size.height - 20f)
            drawRoundRect(
                color = PrimaryYellow.copy(alpha = 0.8f),
                topLeft = Offset(index * (barWidth + gap), size.height - h - 8f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }
    }
}
