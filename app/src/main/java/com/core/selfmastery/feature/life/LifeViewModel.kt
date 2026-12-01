package com.core.selfmastery.feature.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.DailyMetricEntity
import com.core.selfmastery.core.database.entity.JapaSessionEntity
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.database.entity.RoutineLogEntity
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.life.AppUsageSummary
import com.core.selfmastery.core.life.StepState
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LifeUi(
    val waterTodayMl: Int = 0,
    val waterTargetMl: Int = 2500,
    val waterWeek: List<WaterRepository.DailyTotal> = emptyList(),
    val breathingTodayMin: Int = 0,
    val breathingWeekMin: Int = 0,
    val breathingWeekSessions: Int = 0,
    val mealsToday: List<MealEntry> = emptyList(),
    val workouts: List<WorkoutSession> = emptyList(),
    val photos: List<ProgressPhotoEntity> = emptyList(),
    val metrics: List<DailyMetricEntity> = emptyList(),
    val japa: List<JapaSessionEntity> = emptyList(),
    val japaTotal: Int = 0,
    val routines30: List<RoutineLogEntity> = emptyList(),
    val routinesToday: Set<String> = emptySet(),
    val settings: AppSettings = AppSettings(),
    val steps: StepState = StepState(),
    val usage: AppUsageSummary = AppUsageSummary(),
    val todayMetric: DailyMetricEntity? = null,
    val breathingByDay: List<Int> = emptyList(),
    val activityDays: List<DayActivity> = emptyList(),
) {
    val latestWeight: Float? get() = metrics.firstOrNull { it.weightKg != null }?.weightKg
    val breathingGoalMin: Int get() = settings.breathingTargetMin * 2
    val waterProgress: Float get() = (waterTodayMl.toFloat() / waterTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress: Float get() = (steps.steps.toFloat() / settings.stepsGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val breathingProgress: Float get() = (breathingTodayMin.toFloat() / breathingGoalMin.coerceAtLeast(1)).coerceIn(0f, 1f)
    val routineProgress: Float get() = (routinesToday.size.toFloat() / 5f).coerceIn(0f, 1f)
    val japaToday: Int get() = japa.filter { it.timestamp >= TimeUtils.startOfDayMillis() }.sumOf { it.count }
    val weekWorkouts: Int get() = workouts.count {
        it.date >= TimeUtils.isoOf(LocalDate.now().minusDays(6))
    }
    val photosThisWeek: Int get() = photos.count {
        it.timestamp >= TimeUtils.startOfDayMillis(LocalDate.now().minusDays(6))
    }

    val score: Float get() = (
        waterProgress * 0.25f +
            stepProgress * 0.25f +
            breathingProgress * 0.20f +
            routineProgress * 0.15f +
            (if (mealsToday.isNotEmpty()) 0.10f else 0f) +
            (if (photos.any { it.timestamp >= TimeUtils.startOfDayMillis() }) 0.05f else 0f)
        ).coerceIn(0f, 1f)
}

data class DayActivity(val date: LocalDate, val score: Int)

/**
 * Aggregates the Life dashboard from local Room tables, the hardware step
 * sensor, preferences and on-device Usage Access. The 30-day map is computed
 * in memory only when one of those sources changes, not on every frame.
 */
class LifeViewModel(private val container: AppContainer) : ViewModel() {
    private val life = container.lifeRepository
    private val today = TimeUtils.todayIso()
    private val monthStart = TimeUtils.isoOf(LocalDate.now().minusDays(29))
    private val usage = MutableStateFlow(AppUsageSummary())
    val uiMessage = MutableStateFlow<String?>(null)

    // v1.1: body & hygiene quick-log (pee/poop/immunity foods/hair wash/bath).
    private val bodyDao = container.database.bodyLogDao()

    val bodyLogsToday: StateFlow<List<com.core.selfmastery.core.database.entity.BodyLogEntity>> =
        bodyDao.observeSince(TimeUtils.startOfDayMillis(LocalDate.now()))
            .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Logs one body/hygiene event. Bristol scale only applies to POOP. */
    fun logBody(kind: String, bristol: Int? = null) = viewModelScope.launch {
        runCatching {
            bodyDao.insert(
                com.core.selfmastery.core.database.entity.BodyLogEntity(
                    kind = kind,
                    bristol = bristol?.takeIf { kind == com.core.selfmastery.core.database.entity.BodyLogKind.POOP },
                ),
            )
        }.onSuccess {
            uiMessage.value = when (kind) {
                com.core.selfmastery.core.database.entity.BodyLogKind.HAIR_WASH -> "Hair wash logged."
                com.core.selfmastery.core.database.entity.BodyLogKind.BATH -> "Bath logged."
                else -> "Logged."
            }
        }
    }

    private val practiceFlow = container.practiceRepository.observeAll()
    private val mealFlow = container.nutritionRepository.observeToday()
    private val workoutFlow = container.workoutRepository.observeAll()
    private val metricsFlow = life.observeMetrics(120)

    private val activityFlow = combine(
        practiceFlow,
        mealFlow,
        workoutFlow,
        metricsFlow,
    ) { practices, meals, workouts, metrics ->
        ActivitySlice(
            practices = practices,
            meals = meals,
            workouts = workouts,
            metrics = metrics,
        )
    }

    private val lifeFlow = combine(
        container.waterRepository.observeTodayTotal(),
        container.waterRepository.observeDailyTotals(30),
        life.observePhotos(),
        life.observeJapa(),
        life.observeJapaTotal(),
    ) { waterToday, waterWeek, photos, japa, japaTotal ->
        LifeSlice(waterToday, waterWeek, photos, japa, japaTotal)
    }

    private val routinesFlow = combine(
        life.observeRoutinesSince(monthStart),
        life.observeRoutines(today),
    ) { all, todayLogs -> all to todayLogs.map { it.routineId }.toSet() }

    val state: StateFlow<LifeUi> = combine(
        activityFlow,
        lifeFlow,
        routinesFlow,
        container.settingsRepository.settingsFlow,
        container.stepTracker.state,
    ) { activity, lifeSlice, routines, settings, steps ->
        val nowStart = TimeUtils.startOfDayMillis()
        val weekStart = TimeUtils.startOfDayMillis(LocalDate.now().minusDays(6))
        val breathing = activity.practices.filter {
            it.type == "BREATHING" && it.timestamp >= weekStart
        }
        val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
        val breathingByDay = days.map { day ->
            val iso = TimeUtils.isoOf(day)
            activity.practices.filter {
                it.type == "BREATHING" && TimeUtils.isoOf(millisDate(it.timestamp)) == iso
            }.sumOf { it.durationSec } / 60
        }
        val activityDays = (29 downTo 0).map { offset ->
            val day = LocalDate.now().minusDays(offset.toLong())
            val iso = TimeUtils.isoOf(day)
            val water = lifeSlice.waterWeek.firstOrNull { it.date == day }?.totalMl ?: 0
            var score = 0
            if (water >= settings.waterTargetMl / 2) score++
            if (activity.practices.any { TimeUtils.isoOf(millisDate(it.timestamp)) == iso }) score++
            if (lifeSlice.photos.any { TimeUtils.isoOf(millisDate(it.timestamp)) == iso }) score++
            if (lifeSlice.japa.any { TimeUtils.isoOf(millisDate(it.timestamp)) == iso }) score++
            if (routines.first.count { it.date == iso } >= 3) score++
            if (activity.workouts.any { it.date == iso }) score++
            DayActivity(date = day, score = score)
        }
        LifeUi(
            waterTodayMl = lifeSlice.waterTodayMl,
            waterTargetMl = settings.waterTargetMl,
            waterWeek = lifeSlice.waterWeek,
            breathingTodayMin = breathing.filter { it.timestamp >= nowStart }.sumOf { it.durationSec } / 60,
            breathingWeekMin = breathing.sumOf { it.durationSec } / 60,
            breathingWeekSessions = breathing.size,
            mealsToday = activity.meals,
            workouts = activity.workouts,
            photos = lifeSlice.photos,
            metrics = activity.metrics,
            japa = lifeSlice.japa,
            japaTotal = lifeSlice.japaTotal,
            routines30 = routines.first,
            routinesToday = routines.second,
            settings = settings,
            steps = steps,
            usage = usage.value,
            todayMetric = activity.metrics.firstOrNull { it.date == today },
            breathingByDay = breathingByDay,
            activityDays = activityDays,
        )
    }.combine(usage) { ui, usageSummary -> ui.copy(usage = usageSummary) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LifeUi())

    fun refreshUsage() = viewModelScope.launch {
        usage.value = container.appUsageRepository.load()
    }

    fun addWater(amountMl: Int) = viewModelScope.launch {
        container.waterRepository.add(amountMl)
        container.sfx.waterDrop()
    }

    fun saveBody(weight: String, sleepHours: String, mood: Int?) = viewModelScope.launch {
        val weightKg = weight.trim().replace(',', '.').toFloatOrNull()
        val sleepMinutes = sleepHours.trim().replace(',', '.').toFloatOrNull()
            ?.let { (it * 60).toInt() }
        if (weightKg == null && sleepMinutes == null && mood == null) {
            uiMessage.value = "Enter a weight, sleep hours or mood first."
            return@launch
        }
        life.updateToday(weightKg = weightKg, sleepMinutes = sleepMinutes, mood = mood)
        uiMessage.value = "Body log saved."
        container.sfx.success()
    }

    fun saveWeight(weight: String) = viewModelScope.launch {
        val kg = weight.trim().replace(',', '.').toFloatOrNull() ?: return@launch
        life.updateToday(weightKg = kg)
        uiMessage.value = "Weight saved: %.1f kg".format(kg)
    }

    fun toggleRoutine(id: String, done: Boolean) = viewModelScope.launch {
        life.setRoutineDone(id, done)
        if (done) container.sfx.success()
    }

    fun addJapa(count: Int) = viewModelScope.launch {
        life.addJapa(count = count, mantra = "Om Namah Shivaya")
        container.sfx.success()
        uiMessage.value = "$count repetitions saved."
    }

    fun persistSteps(steps: Int) = viewModelScope.launch {
        val current = life.findMetric(today)?.steps ?: 0
        if (steps > 0 && steps != current) {
            life.updateToday(steps = steps)
        }
    }

    fun consumeMessage() {
        uiMessage.value = null
    }

    private fun millisDate(millis: Long): LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    private data class ActivitySlice(
        val practices: List<PracticeSession>,
        val meals: List<MealEntry>,
        val workouts: List<WorkoutSession>,
        val metrics: List<DailyMetricEntity>,
    )

    private data class LifeSlice(
        val waterTodayMl: Int,
        val waterWeek: List<WaterRepository.DailyTotal>,
        val photos: List<ProgressPhotoEntity>,
        val japa: List<JapaSessionEntity>,
        val japaTotal: Int,
    )

    companion object {
        val Factory = VM.factory { LifeViewModel(it) }
    }
}
