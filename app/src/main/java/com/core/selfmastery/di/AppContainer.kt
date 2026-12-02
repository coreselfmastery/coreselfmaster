package com.core.selfmastery.di

import android.content.Context
import com.core.selfmastery.core.backup.BackupManager
import com.core.selfmastery.core.alarm.AlarmScheduler
import com.core.selfmastery.core.alarm.NotificationHelper
import com.core.selfmastery.core.audio.MusicController
import com.core.selfmastery.core.audio.NoiseEngine
import com.core.selfmastery.core.audio.BreathCueEngine
import com.core.selfmastery.core.audio.CoreSfx
import com.core.selfmastery.core.audio.ToneEngine
import com.core.selfmastery.core.data.AlarmRepository
import com.core.selfmastery.core.data.DisciplineRepository
import com.core.selfmastery.core.data.FocusRepository
import com.core.selfmastery.core.data.JournalRepository
import com.core.selfmastery.core.data.LifeRepository
import com.core.selfmastery.core.data.MusicRepository
import com.core.selfmastery.core.data.NutritionRepository
import com.core.selfmastery.core.data.PracticeRepository
import com.core.selfmastery.core.data.ReminderRepository
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.data.UrgeRepository
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.data.WorkoutRepository
import com.core.selfmastery.core.database.CoreDatabase
import com.core.selfmastery.core.focus.FocusTimerStore
import com.core.selfmastery.core.life.AppUsageRepository
import com.core.selfmastery.core.life.PhotoStore
import com.core.selfmastery.core.life.StepTracker
import com.core.selfmastery.core.voice.CoreVoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container — one instance per process, owned by [com.core.selfmastery.CoreApp].
 * Kept deliberately simple: no DI framework to configure, everything lazy and testable.
 *
 * Power note: every dependency is lazy — nothing (database, players, engines) is
 * constructed until the owner actually opens the screen that needs it.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** Application context for system-facing helpers (alarm scheduling etc.). */
    val context: Context get() = appContext

    /** Main-scoped scope for UI-facing singletons like the music controller. */
    val appScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    val database: CoreDatabase by lazy { CoreDatabase.build(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository.fromContext(appContext) }

    val disciplineRepository: DisciplineRepository by lazy { DisciplineRepository(database.disciplineDao()) }
    val waterRepository: WaterRepository by lazy { WaterRepository(database.waterDao()) }
    val taskRepository: TaskRepository by lazy { TaskRepository(database.taskDao(), database.subtaskDao()) }
    val journalRepository: JournalRepository by lazy {
        JournalRepository(
            dao = database.journalDao(),
            encrypt = { com.core.selfmastery.core.security.JournalCrypto.encrypt(it) },
            decrypt = { com.core.selfmastery.core.security.JournalCrypto.decrypt(it) },
        )
    }
    val workoutRepository: WorkoutRepository by lazy { WorkoutRepository(database.workoutDao()) }
    val practiceRepository: PracticeRepository by lazy { PracticeRepository(database.practiceDao()) }
    val nutritionRepository: NutritionRepository by lazy { NutritionRepository(database.mealDao()) }
    val musicRepository: MusicRepository by lazy { MusicRepository(database.musicDao()) }
    val alarmRepository: AlarmRepository by lazy { AlarmRepository(database.alarmDao()) }
    val reminderRepository: ReminderRepository by lazy { ReminderRepository(database.reminderDao()) }
    val focusRepository: FocusRepository by lazy { FocusRepository(database.focusDao()) }
    val focusTimerStore: FocusTimerStore by lazy { FocusTimerStore(appContext) }
    val urgeRepository: UrgeRepository by lazy { UrgeRepository(database.urgeDao()) }
    val lifeRepository: LifeRepository by lazy { LifeRepository(database.lifeDao()) }
    val photoStore: PhotoStore by lazy { PhotoStore(appContext) }
    val stepTracker: StepTracker by lazy { StepTracker(appContext) }
    val appUsageRepository: AppUsageRepository by lazy { AppUsageRepository(appContext) }

    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }

    val musicController: MusicController by lazy { MusicController(appContext, appScope) }
    val coreVoice: CoreVoice by lazy { CoreVoice(appContext) }
    val voicePrintRecorder: com.core.selfmastery.core.voice.VoicePrintRecorder by lazy {
        com.core.selfmastery.core.voice.VoicePrintRecorder(appContext)
    }
    val voicePrintStore: com.core.selfmastery.core.voice.VoicePrintStore by lazy {
        com.core.selfmastery.core.voice.VoicePrintStore(settingsRepository)
    }

    // v1.0 — All-Rounder services (lazy; only touch what the owner opens).
    val vaultRepository: com.core.selfmastery.core.data.VaultRepository by lazy {
        com.core.selfmastery.core.data.VaultRepository(database.vaultDao(), this)
    }
    // v1.1 wave 3 — goals with make-up-day streaks, places, app limits.
    val goalRepository: com.core.selfmastery.core.data.GoalRepository by lazy {
        com.core.selfmastery.core.data.GoalRepository(database.goalDao(), database.goalLogDao())
    }
    val placeRepository: com.core.selfmastery.core.data.PlaceRepository by lazy {
        com.core.selfmastery.core.data.PlaceRepository(database.placeDao())
    }
    val appLimitRepository: com.core.selfmastery.core.data.AppLimitRepository by lazy {
        com.core.selfmastery.core.data.AppLimitRepository(database.appLimitDao())
    }
    val aiCoordinator: com.core.selfmastery.core.ai.AiCoordinator by lazy {
        com.core.selfmastery.core.ai.AiCoordinator(this)
    }
    val cloudSync: com.core.selfmastery.core.sync.CloudSync by lazy {
        com.core.selfmastery.core.sync.CloudSync(BackupManager(appContext, this), settingsRepository)
    }
    val mcpClient: com.core.selfmastery.core.mcp.McpClient by lazy {
        com.core.selfmastery.core.mcp.McpClient(settingsRepository)
    }
    val breathCue: BreathCueEngine by lazy { BreathCueEngine() }
    val sfx: CoreSfx by lazy { CoreSfx() }
    val toneEngine: ToneEngine by lazy { ToneEngine() }
    val whiteNoise: NoiseEngine by lazy { NoiseEngine() }
    val pinkNoise: NoiseEngine by lazy { NoiseEngine() }
    val brownNoise: NoiseEngine by lazy { NoiseEngine() }
}
