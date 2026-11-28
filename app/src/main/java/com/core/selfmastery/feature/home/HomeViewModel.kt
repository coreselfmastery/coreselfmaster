package com.core.selfmastery.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.alarm.ReminderPlanner
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.DisciplineSeasons
import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.data.UrgeAnalytics
import com.core.selfmastery.core.data.DisciplineRepository
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.core.util.WeekDays
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One upcoming scheduled event (alarm or reminder) shown on the dashboard. */
data class NextUp(
    val label: String,
    val timeLabel: String,
    val detailLabel: String,
)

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
    val nextAlarm: NextUp? = null,
    val nextReminder: NextUp? = null,
    val seasonName: String = "Foundation",
    val seasonMotto: String = "",
    val seasonProgress: Float = 0f,
    val pledge: String = "",
    val recentCheckIns: List<Float> = emptyList(),
    val cleanDays: Int = 0,
    val urgesResistedRate: Float = 0f,
) {
    val waterProgress: Float get() = if (waterTargetMl > 0) waterMl.toFloat() / waterTargetMl else 0f
    val milestoneProgress: Float get() = DisciplineStats.milestoneProgress(streakDays, nextMilestone)
}

class HomeViewModel(container: AppContainer) : ViewModel() {

    private val disciplineRepo: DisciplineRepository = container.disciplineRepository
    private val waterRepo: WaterRepository = container.waterRepository
    private val taskRepo: TaskRepository = container.taskRepository
    private val settingsRepo: SettingsRepository = container.settingsRepository

    private val urgeRepo = container.urgeRepository

    /** Intermediate combine of the five core flows (typed overload limit). */
    private data class Core(
        val dashboard: DisciplineStats.Dashboard,
        val waterMl: Int,
        val active: List<TaskEntity>,
        val completed: List<TaskEntity>,
        val settings: AppSettings,
    )

    private data class Habits(
        val recent: List<DisciplineEntry>,
        val urges: List<UrgeEventEntity>,
    )

    private val coreFlow = combine(
        disciplineRepo.observeDashboard(),
        waterRepo.observeTodayTotal(),
        taskRepo.observeActive(),
        taskRepo.observeCompleted(),
        settingsRepo.settingsFlow,
    ) { dashboard, waterMl, active, completed, settings ->
        Core(dashboard, waterMl, active, completed, settings)
    }

    private val habitsFlow = combine(
        disciplineRepo.observeRecentEntries(14),
        urgeRepo.observeRecent(60),
    ) { entries, urges -> Habits(entries, urges) }

    val uiState: StateFlow<HomeUiState> = combine(
        coreFlow,
        container.alarmRepository.observeEnabled(),
        container.reminderRepository.observeEnabled(),
        habitsFlow,
    ) { core, alarms, reminders, habits ->
        val now = LocalDateTime.now()
        val season = DisciplineSeasons.forStreak(core.dashboard.currentStreak)
        val byDate = habits.recent.associateBy { it.date }
        val lastWeek = (6 downTo 0).map { offset ->
            val entry = byDate[LocalDate.now().minusDays(offset.toLong()).toString()]
            if (entry?.checkedIn == true && entry.relapsed != true) 1f else 0f
        }
        val urgeSummary = UrgeAnalytics.summary(habits.urges)
        HomeUiState(
            greeting = TimeUtils.greetingForNow(),
            dateLabel = TimeUtils.formatFullDate(LocalDate.now()),
            displayName = core.settings.displayName,
            streakDays = core.dashboard.currentStreak,
            bestStreak = core.dashboard.bestStreak,
            checkedInToday = core.dashboard.checkedInToday,
            nextMilestone = core.dashboard.nextMilestone,
            waterMl = core.waterMl,
            waterTargetMl = core.settings.waterTargetMl,
            activeTasks = core.active.take(4),
            completedToday = core.completed.count {
                val at = it.completedAt ?: 0L
                at >= TimeUtils.startOfDayMillis()
            },
            bedtimeLabel = TimeUtils.minutesOfDayToLabel(core.settings.bedtimeMin),
            nextAlarm = alarms.mapNextAlarm(now),
            nextReminder = reminders.mapNextReminder(core.settings, now),
            seasonName = season.name,
            seasonMotto = season.motto,
            seasonProgress = DisciplineSeasons.progress(core.dashboard.currentStreak),
            pledge = core.settings.pledgeText,
            recentCheckIns = lastWeek,
            cleanDays = UrgeAnalytics.cleanDays(habits.urges),
            urgesResistedRate = urgeSummary.resistedRate,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Earliest upcoming alarm occurrence, or null when none are armed. */
    private fun List<com.core.selfmastery.core.database.entity.AlarmEntity>.mapNextAlarm(
        now: LocalDateTime,
    ): NextUp? {
        if (isEmpty()) return null
        val next = minByOrNull { alarm ->
            WeekDays.nextOccurrence(now, alarm.hour * 60 + alarm.minute, alarm.daysMask)
        } ?: return null
        return NextUp(
            label = next.label,
            timeLabel = String.format(java.util.Locale.US, "%02d:%02d", next.hour, next.minute),
            detailLabel = if (next.daysMask == 0) "Once" else WeekDays.label(next.daysMask),
        )
    }

    /**
     * Earliest upcoming reminder across custom reminders and the enabled
     * built-in settings reminders (water, wind-down, check-in).
     */
    private fun List<com.core.selfmastery.core.database.entity.ReminderEntity>.mapNextReminder(
        settings: AppSettings,
        now: LocalDateTime,
    ): NextUp? {
        data class Candidate(val at: LocalDateTime, val next: NextUp)

        val candidates = mutableListOf<Candidate>()
        forEach { reminder ->
            val at = WeekDays.nextOccurrence(now, reminder.minuteOfDay, reminder.daysMask)
            candidates += Candidate(
                at,
                NextUp(
                    label = reminder.label,
                    timeLabel = String.format(java.util.Locale.US, "%02d:%02d", at.hour, at.minute),
                    detailLabel = reminder.category,
                ),
            )
        }
        if (settings.waterReminderEnabled) {
            val at = ReminderPlanner.nextWaterReminder(
                now, settings.waterReminderStartMin, settings.waterReminderEndMin,
                settings.waterReminderIntervalMin,
            )
            candidates += Candidate(at, NextUp("Hydration check", "%02d:%02d".format(at.hour, at.minute), "Built-in"))
        }
        if (settings.bedtimeReminderEnabled) {
            val at = ReminderPlanner.nextBedtimeReminder(now, settings.bedtimeMin, settings.windDownLeadMin)
            candidates += Candidate(at, NextUp("Wind down for sleep", "%02d:%02d".format(at.hour, at.minute), "Built-in"))
        }
        if (settings.checkInReminderEnabled) {
            val at = ReminderPlanner.nextDailyOccurrence(now, settings.checkInReminderMin)
            candidates += Candidate(at, NextUp("Discipline check-in", "%02d:%02d".format(at.hour, at.minute), "Built-in"))
        }
        return candidates.minByOrNull { it.at }?.next
    }

    fun checkIn() = viewModelScope.launch { disciplineRepo.checkInToday() }
    fun addWater(ml: Int) = viewModelScope.launch { waterRepo.add(ml) }
    fun toggleTask(task: TaskEntity) =
        viewModelScope.launch { taskRepo.setCompleted(task.id, !task.completed) }

    companion object {
        val Factory = VM.factory { HomeViewModel(it) }
    }
}
