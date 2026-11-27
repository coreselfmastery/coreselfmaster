package com.core.selfmastery.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.data.DisciplineRepository
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val greeting: String = "",
    val dateLabel: String = "",
    val displayName: String = "",
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val checkedInToday: Boolean = false,
    val nextMilestone: Int = 7,
    val waterMl: Int = 0,
    val waterTargetMl: Int = 2500,
    val activeTasks: List<TaskEntity> = emptyList(),
    val completedToday: Int = 0,
    val bedtimeLabel: String = "",
) {
    val waterProgress: Float get() = if (waterTargetMl > 0) waterMl.toFloat() / waterTargetMl else 0f
    val milestoneProgress: Float get() = DisciplineStats.milestoneProgress(streakDays, nextMilestone)
}

class HomeViewModel(container: AppContainer) : ViewModel() {

    private val disciplineRepo: DisciplineRepository = container.disciplineRepository
    private val waterRepo: WaterRepository = container.waterRepository
    private val taskRepo: TaskRepository = container.taskRepository
    private val settingsRepo: SettingsRepository = container.settingsRepository

    val uiState: StateFlow<HomeUiState> = combine(
        disciplineRepo.observeDashboard(),
        waterRepo.observeTodayTotal(),
        taskRepo.observeActive(),
        taskRepo.observeCompleted(),
        settingsRepo.settingsFlow,
    ) { dashboard, waterMl, active, completed, settings ->
        HomeUiState(
            greeting = TimeUtils.greetingForNow(),
            dateLabel = TimeUtils.formatFullDate(LocalDate.now()),
            displayName = settings.displayName,
            streakDays = dashboard.currentStreak,
            bestStreak = dashboard.bestStreak,
            checkedInToday = dashboard.checkedInToday,
            nextMilestone = dashboard.nextMilestone,
            waterMl = waterMl,
            waterTargetMl = settings.waterTargetMl,
            activeTasks = active.take(4),
            completedToday = completed.count {
                val at = it.completedAt ?: 0L
                at >= TimeUtils.startOfDayMillis()
            },
            bedtimeLabel = TimeUtils.minutesOfDayToLabel(settings.bedtimeMin),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun checkIn() = viewModelScope.launch { disciplineRepo.checkInToday() }
    fun addWater(ml: Int) = viewModelScope.launch { waterRepo.add(ml) }
    fun toggleTask(task: TaskEntity) =
        viewModelScope.launch { taskRepo.setCompleted(task.id, !task.completed) }

    companion object {
        val Factory = VM.factory { HomeViewModel(it) }
    }
}
