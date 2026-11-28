package com.core.selfmastery.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "core_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class AppSettings(
    val onboardingComplete: Boolean = false,
    val displayName: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentHex: String = "#F5C542",
    // Hydration
    val waterTargetMl: Int = 2500,
    val waterReminderEnabled: Boolean = false,
    val waterReminderStartMin: Int = 8 * 60,
    val waterReminderEndMin: Int = 22 * 60,
    val waterReminderIntervalMin: Int = 90,
    // Clock and daily life
    val use12HourFormat: Boolean = true,
    val stepsGoal: Int = 8000,
    // Deep breathing sessions and two daily prompts
    val breathingTargetMin: Int = 5,
    val breathingReminderEnabled: Boolean = true,
    val breathingReminder1Min: Int = 9 * 60,
    val breathingReminder2Min: Int = 17 * 60,
    // Meal prompts
    val mealReminderEnabled: Boolean = false,
    val breakfastMin: Int = 8 * 60,
    val lunchMin: Int = 13 * 60,
    val dinnerMin: Int = 20 * 60,
    // Progress-photo prompts
    val photoReminderEnabled: Boolean = true,
    val morningPhotoMin: Int = 7 * 60,
    val postWorkoutPhotoMin: Int = 18 * 60,
    // Sleep
    val bedtimeMin: Int = 23 * 60,
    val waketimeMin: Int = 6 * 60,
    val bedtimeReminderEnabled: Boolean = false,
    val windDownLeadMin: Int = 30,
    // Discipline
    val checkInReminderEnabled: Boolean = false,
    val checkInReminderMin: Int = 21 * 60,
    // Privacy
    val journalLockEnabled: Boolean = false,
    // Accessibility / performance
    val reduceMotion: Boolean = false,
    // Voice (on-device text-to-speech only)
    val voiceEnabled: Boolean = true,
    val voiceRate: Float = 0.92f,
    val voicePitch: Float = 0.72f,
    val speakQuotes: Boolean = true,
    val speakAiReplies: Boolean = true,
    val speakAlarm: Boolean = true,
    val speakNotifications: Boolean = true,
    val breatheSoundEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    // Daily motivation notifications
    val morningQuoteEnabled: Boolean = false,
    val morningQuoteMin: Int = 7 * 60,
    val eveningQuoteEnabled: Boolean = false,
    val eveningQuoteMin: Int = 21 * 60,
    // Celibacy / brahmacharya commitment
    val pledgeText: String = "",
    val sleepChecklistDate: String = "",
    val sleepChecklistMask: Int = 0,
) {
    val usesDefaultHydration: Boolean get() = waterTargetMl == 2500
}

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settingsFlow: Flow<AppSettings> = store.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        onboardingComplete = this[KEY_ONBOARDING] ?: false,
        displayName = this[KEY_NAME] ?: "",
        themeMode = runCatching { ThemeMode.valueOf(this[KEY_THEME] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
        accentHex = this[KEY_ACCENT] ?: "#F5C542",
        waterTargetMl = this[KEY_WATER_TARGET] ?: 2500,
        waterReminderEnabled = this[KEY_WATER_REMINDER] ?: false,
        waterReminderStartMin = this[KEY_WATER_START] ?: (8 * 60),
        waterReminderEndMin = this[KEY_WATER_END] ?: (22 * 60),
        waterReminderIntervalMin = this[KEY_WATER_INTERVAL] ?: 90,
        use12HourFormat = this[KEY_USE_12H] ?: true,
        stepsGoal = this[KEY_STEPS_GOAL] ?: 8000,
        breathingTargetMin = this[KEY_BREATHE_TARGET] ?: 5,
        breathingReminderEnabled = this[KEY_BREATHE_REMINDER] ?: true,
        breathingReminder1Min = this[KEY_BREATHE_TIME_1] ?: (9 * 60),
        breathingReminder2Min = this[KEY_BREATHE_TIME_2] ?: (17 * 60),
        mealReminderEnabled = this[KEY_MEAL_REMINDER] ?: false,
        breakfastMin = this[KEY_BREAKFAST] ?: (8 * 60),
        lunchMin = this[KEY_LUNCH] ?: (13 * 60),
        dinnerMin = this[KEY_DINNER] ?: (20 * 60),
        photoReminderEnabled = this[KEY_PHOTO_REMINDER] ?: true,
        morningPhotoMin = this[KEY_MORNING_PHOTO] ?: (7 * 60),
        postWorkoutPhotoMin = this[KEY_POST_WORKOUT_PHOTO] ?: (18 * 60),
        bedtimeMin = this[KEY_BEDTIME] ?: (23 * 60),
        waketimeMin = this[KEY_WAKETIME] ?: (6 * 60),
        bedtimeReminderEnabled = this[KEY_BEDTIME_REMINDER] ?: false,
        windDownLeadMin = this[KEY_WIND_DOWN] ?: 30,
        checkInReminderEnabled = this[KEY_CHECKIN_REMINDER] ?: false,
        checkInReminderMin = this[KEY_CHECKIN_TIME] ?: (21 * 60),
        journalLockEnabled = this[KEY_JOURNAL_LOCK] ?: false,
        reduceMotion = this[KEY_REDUCE_MOTION] ?: false,
        voiceEnabled = this[KEY_VOICE_ENABLED] ?: true,
        voiceRate = this[KEY_VOICE_RATE] ?: 0.92f,
        voicePitch = this[KEY_VOICE_PITCH] ?: 0.72f,
        speakQuotes = this[KEY_SPEAK_QUOTES] ?: true,
        speakAiReplies = this[KEY_SPEAK_AI] ?: true,
        speakAlarm = this[KEY_SPEAK_ALARM] ?: true,
        speakNotifications = this[KEY_SPEAK_NOTIF] ?: true,
        breatheSoundEnabled = this[KEY_BREATHE_SOUND] ?: true,
        soundEffectsEnabled = this[KEY_SFX] ?: true,
        morningQuoteEnabled = this[KEY_MORNING_QUOTE] ?: false,
        morningQuoteMin = this[KEY_MORNING_QUOTE_TIME] ?: (7 * 60),
        eveningQuoteEnabled = this[KEY_EVENING_QUOTE] ?: false,
        eveningQuoteMin = this[KEY_EVENING_QUOTE_TIME] ?: (21 * 60),
        pledgeText = this[KEY_PLEDGE] ?: "",
        sleepChecklistDate = this[KEY_SLEEP_CHECKLIST_DATE] ?: "",
        sleepChecklistMask = this[KEY_SLEEP_CHECKLIST_MASK] ?: 0,
    )

    suspend fun setOnboardingComplete(value: Boolean) = edit { it[KEY_ONBOARDING] = value }
    suspend fun setDisplayName(value: String) = edit { it[KEY_NAME] = value }
    suspend fun setThemeMode(value: ThemeMode) = edit { it[KEY_THEME] = value.name }
    suspend fun setAccentHex(value: String) = edit { it[KEY_ACCENT] = value }

    suspend fun setWaterTargetMl(value: Int) = edit { it[KEY_WATER_TARGET] = value.coerceIn(500, 6000) }
    suspend fun setWaterReminderEnabled(value: Boolean) = edit { it[KEY_WATER_REMINDER] = value }
    suspend fun setWaterReminderStartMin(value: Int) = edit { it[KEY_WATER_START] = value.coerceIn(0, 1439) }
    suspend fun setWaterReminderEndMin(value: Int) = edit { it[KEY_WATER_END] = value.coerceIn(1, 1439) }
    suspend fun setWaterReminderIntervalMin(value: Int) = edit { it[KEY_WATER_INTERVAL] = value.coerceIn(15, 360) }

    suspend fun setUse12HourFormat(value: Boolean) = edit { it[KEY_USE_12H] = value }
    suspend fun setStepsGoal(value: Int) = edit { it[KEY_STEPS_GOAL] = value.coerceIn(1000, 50000) }
    suspend fun setBreathingTargetMin(value: Int) = edit { it[KEY_BREATHE_TARGET] = value.coerceIn(1, 30) }
    suspend fun setBreathingReminderEnabled(value: Boolean) = edit { it[KEY_BREATHE_REMINDER] = value }
    suspend fun setBreathingReminder1Min(value: Int) = edit { it[KEY_BREATHE_TIME_1] = value.coerceIn(0, 1439) }
    suspend fun setBreathingReminder2Min(value: Int) = edit { it[KEY_BREATHE_TIME_2] = value.coerceIn(0, 1439) }
    suspend fun setMealReminderEnabled(value: Boolean) = edit { it[KEY_MEAL_REMINDER] = value }
    suspend fun setBreakfastMin(value: Int) = edit { it[KEY_BREAKFAST] = value.coerceIn(0, 1439) }
    suspend fun setLunchMin(value: Int) = edit { it[KEY_LUNCH] = value.coerceIn(0, 1439) }
    suspend fun setDinnerMin(value: Int) = edit { it[KEY_DINNER] = value.coerceIn(0, 1439) }
    suspend fun setPhotoReminderEnabled(value: Boolean) = edit { it[KEY_PHOTO_REMINDER] = value }
    suspend fun setMorningPhotoMin(value: Int) = edit { it[KEY_MORNING_PHOTO] = value.coerceIn(0, 1439) }
    suspend fun setPostWorkoutPhotoMin(value: Int) = edit { it[KEY_POST_WORKOUT_PHOTO] = value.coerceIn(0, 1439) }

    suspend fun setBedtimeMin(value: Int) = edit { it[KEY_BEDTIME] = value.coerceIn(0, 1439) }
    suspend fun setWaketimeMin(value: Int) = edit { it[KEY_WAKETIME] = value.coerceIn(0, 1439) }
    suspend fun setBedtimeReminderEnabled(value: Boolean) = edit { it[KEY_BEDTIME_REMINDER] = value }
    suspend fun setWindDownLeadMin(value: Int) = edit { it[KEY_WIND_DOWN] = value.coerceIn(0, 120) }

    suspend fun setCheckInReminderEnabled(value: Boolean) = edit { it[KEY_CHECKIN_REMINDER] = value }
    suspend fun setCheckInReminderMin(value: Int) = edit { it[KEY_CHECKIN_TIME] = value.coerceIn(0, 1439) }

    suspend fun setJournalLockEnabled(value: Boolean) = edit { it[KEY_JOURNAL_LOCK] = value }

    suspend fun setReduceMotion(value: Boolean) = edit { it[KEY_REDUCE_MOTION] = value }

    suspend fun setVoiceEnabled(value: Boolean) = edit { it[KEY_VOICE_ENABLED] = value }
    suspend fun setVoiceRate(value: Float) = edit { it[KEY_VOICE_RATE] = value.coerceIn(0.5f, 1.6f) }
    suspend fun setVoicePitch(value: Float) = edit { it[KEY_VOICE_PITCH] = value.coerceIn(0.55f, 1.2f) }
    suspend fun setSpeakQuotes(value: Boolean) = edit { it[KEY_SPEAK_QUOTES] = value }
    suspend fun setSpeakAiReplies(value: Boolean) = edit { it[KEY_SPEAK_AI] = value }
    suspend fun setSpeakAlarm(value: Boolean) = edit { it[KEY_SPEAK_ALARM] = value }
    suspend fun setSpeakNotifications(value: Boolean) = edit { it[KEY_SPEAK_NOTIF] = value }
    suspend fun setBreatheSound(value: Boolean) = edit { it[KEY_BREATHE_SOUND] = value }
    suspend fun setSoundEffects(value: Boolean) = edit { it[KEY_SFX] = value }
    suspend fun setMorningQuoteEnabled(value: Boolean) = edit { it[KEY_MORNING_QUOTE] = value }
    suspend fun setMorningQuoteMin(value: Int) = edit { it[KEY_MORNING_QUOTE_TIME] = value }
    suspend fun setEveningQuoteEnabled(value: Boolean) = edit { it[KEY_EVENING_QUOTE] = value }
    suspend fun setEveningQuoteMin(value: Int) = edit { it[KEY_EVENING_QUOTE_TIME] = value }
    suspend fun setPledgeText(value: String) = edit { it[KEY_PLEDGE] = value }
    suspend fun setSleepChecklist(date: String, mask: Int) = edit {
        it[KEY_SLEEP_CHECKLIST_DATE] = date
        it[KEY_SLEEP_CHECKLIST_MASK] = mask
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    companion object {
        private val KEY_ONBOARDING = booleanPreferencesKey("onboarding_complete")
        private val KEY_NAME = stringPreferencesKey("display_name")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT = stringPreferencesKey("accent_hex")
        private val KEY_WATER_TARGET = intPreferencesKey("water_target_ml")
        private val KEY_WATER_REMINDER = booleanPreferencesKey("water_reminder_enabled")
        private val KEY_WATER_START = intPreferencesKey("water_reminder_start_min")
        private val KEY_WATER_END = intPreferencesKey("water_reminder_end_min")
        private val KEY_WATER_INTERVAL = intPreferencesKey("water_reminder_interval_min")
        private val KEY_USE_12H = booleanPreferencesKey("use_12_hour_format")
        private val KEY_STEPS_GOAL = intPreferencesKey("steps_goal")
        private val KEY_BREATHE_TARGET = intPreferencesKey("breathing_target_min")
        private val KEY_BREATHE_REMINDER = booleanPreferencesKey("breathing_reminder_enabled")
        private val KEY_BREATHE_TIME_1 = intPreferencesKey("breathing_reminder_1_min")
        private val KEY_BREATHE_TIME_2 = intPreferencesKey("breathing_reminder_2_min")
        private val KEY_MEAL_REMINDER = booleanPreferencesKey("meal_reminder_enabled")
        private val KEY_BREAKFAST = intPreferencesKey("breakfast_min")
        private val KEY_LUNCH = intPreferencesKey("lunch_min")
        private val KEY_DINNER = intPreferencesKey("dinner_min")
        private val KEY_PHOTO_REMINDER = booleanPreferencesKey("photo_reminder_enabled")
        private val KEY_MORNING_PHOTO = intPreferencesKey("morning_photo_min")
        private val KEY_POST_WORKOUT_PHOTO = intPreferencesKey("post_workout_photo_min")
        private val KEY_BEDTIME = intPreferencesKey("bedtime_min")
        private val KEY_WAKETIME = intPreferencesKey("waketime_min")
        private val KEY_BEDTIME_REMINDER = booleanPreferencesKey("bedtime_reminder_enabled")
        private val KEY_WIND_DOWN = intPreferencesKey("wind_down_lead_min")
        private val KEY_CHECKIN_REMINDER = booleanPreferencesKey("checkin_reminder_enabled")
        private val KEY_CHECKIN_TIME = intPreferencesKey("checkin_reminder_min")
        private val KEY_JOURNAL_LOCK = booleanPreferencesKey("journal_lock_enabled")
        private val KEY_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        private val KEY_VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        private val KEY_VOICE_RATE = floatPreferencesKey("voice_rate")
        private val KEY_VOICE_PITCH = floatPreferencesKey("voice_pitch")
        private val KEY_SFX = booleanPreferencesKey("sound_effects")
        private val KEY_SPEAK_QUOTES = booleanPreferencesKey("speak_quotes")
        private val KEY_SPEAK_AI = booleanPreferencesKey("speak_ai_replies")
        private val KEY_SPEAK_ALARM = booleanPreferencesKey("speak_alarm")
        private val KEY_SPEAK_NOTIF = booleanPreferencesKey("speak_notifications")
        private val KEY_BREATHE_SOUND = booleanPreferencesKey("breathe_sound")
        private val KEY_MORNING_QUOTE = booleanPreferencesKey("morning_quote_enabled")
        private val KEY_MORNING_QUOTE_TIME = intPreferencesKey("morning_quote_min")
        private val KEY_EVENING_QUOTE = booleanPreferencesKey("evening_quote_enabled")
        private val KEY_EVENING_QUOTE_TIME = intPreferencesKey("evening_quote_min")
        private val KEY_PLEDGE = stringPreferencesKey("pledge_text")
        private val KEY_SLEEP_CHECKLIST_DATE = stringPreferencesKey("sleep_checklist_date")
        private val KEY_SLEEP_CHECKLIST_MASK = intPreferencesKey("sleep_checklist_mask")

        fun fromContext(context: Context): SettingsRepository = SettingsRepository(context.settingsStore)
    }
}
