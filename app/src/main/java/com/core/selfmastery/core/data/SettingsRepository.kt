package com.core.selfmastery.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    val accentHex: String = "#2DD4BF",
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
    // ------------------------------------------------------------------
    // v1.0 — The All-Rounder
    // ------------------------------------------------------------------
    // AI providers (opt-in online). LOCAL = the honest on-device engine.
    val aiOnlineEnabled: Boolean = false,
    val aiProvider: String = "LOCAL", // AiProviderId.name
    val aiApiKeyGemini: String = "",
    val aiApiKeyGrok: String = "",
    val aiApiKeyZai: String = "",
    val aiApiKeyCustom: String = "",
    val aiCustomBaseUrl: String = "",
    val aiModelGemini: String = "gemini-2.0-flash",
    val aiModelGrok: String = "grok-3-latest",
    val aiModelZai: String = "glm-4-flash",
    val aiModelCustom: String = "",
    // Voice presets and language (e.g. "", "en-US", "hi-IN", "es-ES")
    val voicePreset: String = "DEEP", // DEEP, CALM, NATURAL, CLEAR
    val voiceLanguage: String = "",
    val voiceContinuous: Boolean = false,
    // App lock (biometric / device credential gate at launch)
    val appLockEnabled: Boolean = false,
    // Workout companion
    val autoWorkoutMusic: Boolean = true,
    // Battery butler & time-to-time nudges
    val batteryButlerEnabled: Boolean = true,
    val chronoNudgesEnabled: Boolean = true,
    // Encrypted cloud sync (the passphrase itself is NEVER stored)
    val syncUrl: String = "",
    val syncToken: String = "",
    val syncLastAt: Long = 0L,
    // Smoke-free economics
    val smokeFreePerDay: Int = 10,
    val smokeFreePricePerPack: Float = 8f,
    // Vault: random salt + encrypted verifier (never the passphrase)
    val vaultSaltB64: String = "",
    val vaultCheckB64: String = "",
    // Online-AI guard rail: monthly request cap (0 = uncapped)
    val aiMonthlyLimitRequests: Int = 300,
    // MCP server (Model Context Protocol) — opt-in tool connection
    val mcpUrl: String = "",
    val mcpToken: String = "",
    // Core assistant (Jarvis mode)
    val assistantWakeWord: Boolean = false,
    val assistantVoicePrint: Boolean = false,
    // Owner voiceprint profile (0 = not enrolled) + tolerance, in Hz
    val voicePrintHz: Float = 0f,
    val voicePrintTolHz: Float = 0f,
    // In-app browser privacy defaults
    val browserAdBlock: Boolean = true,
    val browserDoNotTrack: Boolean = true,
    val browserBlockThirdPartyCookies: Boolean = true,
    // Encrypted cloud sync: automatic daily push when enabled
    val syncAutoEnabled: Boolean = false,
    // v1.1 wave 3
    /** Recognition language for voice input ("" = system default). */
    val voiceInputLanguage: String = "",
    /** Charging announcements (plug / unplug / battery full). */
    val chargeAlertsEnabled: Boolean = false,
    /** Daily goals check notification (make-up-day enforcement included). */
    val goalsReminderEnabled: Boolean = false,
    val goalsReminderMin: Int = 20 * 60 + 30,
) {
    val usesDefaultHydration: Boolean get() = waterTargetMl == 2500
}

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settingsFlow: Flow<AppSettings> = store.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        onboardingComplete = this[KEY_ONBOARDING] ?: false,
        displayName = this[KEY_NAME] ?: "",
        themeMode = runCatching { ThemeMode.valueOf(this[KEY_THEME] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
        accentHex = this[KEY_ACCENT] ?: "#2DD4BF",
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
        aiOnlineEnabled = this[KEY_AI_ONLINE] ?: false,
        aiProvider = this[KEY_AI_PROVIDER] ?: "LOCAL",
        aiApiKeyGemini = this[KEY_AI_KEY_GEMINI] ?: "",
        aiApiKeyGrok = this[KEY_AI_KEY_GROK] ?: "",
        aiApiKeyZai = this[KEY_AI_KEY_ZAI] ?: "",
        aiApiKeyCustom = this[KEY_AI_KEY_CUSTOM] ?: "",
        aiCustomBaseUrl = this[KEY_AI_CUSTOM_URL] ?: "",
        aiModelGemini = this[KEY_AI_MODEL_GEMINI] ?: "gemini-2.0-flash",
        aiModelGrok = this[KEY_AI_MODEL_GROK] ?: "grok-3-latest",
        aiModelZai = this[KEY_AI_MODEL_ZAI] ?: "glm-4-flash",
        aiModelCustom = this[KEY_AI_MODEL_CUSTOM] ?: "",
        voicePreset = this[KEY_VOICE_PRESET] ?: "DEEP",
        voiceLanguage = this[KEY_VOICE_LANGUAGE] ?: "",
        voiceContinuous = this[KEY_VOICE_CONTINUOUS] ?: false,
        appLockEnabled = this[KEY_APP_LOCK] ?: false,
        autoWorkoutMusic = this[KEY_AUTO_WORKOUT_MUSIC] ?: true,
        batteryButlerEnabled = this[KEY_BATTERY_BUTLER] ?: true,
        chronoNudgesEnabled = this[KEY_CHRONO_NUDGES] ?: true,
        syncUrl = this[KEY_SYNC_URL] ?: "",
        syncToken = this[KEY_SYNC_TOKEN] ?: "",
        syncLastAt = this[KEY_SYNC_LAST_AT] ?: 0L,
        smokeFreePerDay = this[KEY_SMOKE_FREE_PER_DAY] ?: 10,
        smokeFreePricePerPack = this[KEY_SMOKE_FREE_PRICE] ?: 8f,
        vaultSaltB64 = this[KEY_VAULT_SALT] ?: "",
        vaultCheckB64 = this[KEY_VAULT_CHECK] ?: "",
        aiMonthlyLimitRequests = this[KEY_AI_MONTHLY_LIMIT] ?: 300,
        mcpUrl = this[KEY_MCP_URL] ?: "",
        mcpToken = this[KEY_MCP_TOKEN] ?: "",
        assistantWakeWord = this[KEY_ASSISTANT_WAKE_WORD] ?: false,
        assistantVoicePrint = this[KEY_ASSISTANT_VOICEPRINT] ?: false,
        voicePrintHz = this[KEY_VOICEPRINT_HZ] ?: 0f,
        voicePrintTolHz = this[KEY_VOICEPRINT_TOL] ?: 0f,
        browserAdBlock = this[KEY_BROWSER_ADBLOCK] ?: true,
        browserDoNotTrack = this[KEY_BROWSER_DNT] ?: true,
        browserBlockThirdPartyCookies = this[KEY_BROWSER_BLOCK_3P] ?: true,
        syncAutoEnabled = this[KEY_SYNC_AUTO] ?: false,
        // v1.1 wave 3
        voiceInputLanguage = this[KEY_VOICE_INPUT_LANGUAGE] ?: "",
        chargeAlertsEnabled = this[KEY_CHARGE_ALERTS] ?: false,
        goalsReminderEnabled = this[KEY_GOALS_REMINDER] ?: false,
        goalsReminderMin = this[KEY_GOALS_REMINDER_TIME] ?: (20 * 60 + 30),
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

    // --- v1.0 setters -------------------------------------------------

    suspend fun setAiOnlineEnabled(value: Boolean) = edit { it[KEY_AI_ONLINE] = value }
    suspend fun setAiProvider(value: String) = edit { it[KEY_AI_PROVIDER] = value }
    suspend fun setAiApiKeyGemini(value: String) = edit { it[KEY_AI_KEY_GEMINI] = value.trim() }
    suspend fun setAiApiKeyGrok(value: String) = edit { it[KEY_AI_KEY_GROK] = value.trim() }
    suspend fun setAiApiKeyZai(value: String) = edit { it[KEY_AI_KEY_ZAI] = value.trim() }
    suspend fun setAiApiKeyCustom(value: String) = edit { it[KEY_AI_KEY_CUSTOM] = value.trim() }
    suspend fun setAiCustomBaseUrl(value: String) = edit { it[KEY_AI_CUSTOM_URL] = value.trim() }
    suspend fun setAiModelGemini(value: String) = edit { it[KEY_AI_MODEL_GEMINI] = value.trim() }
    suspend fun setAiModelGrok(value: String) = edit { it[KEY_AI_MODEL_GROK] = value.trim() }
    suspend fun setAiModelZai(value: String) = edit { it[KEY_AI_MODEL_ZAI] = value.trim() }
    suspend fun setAiModelCustom(value: String) = edit { it[KEY_AI_MODEL_CUSTOM] = value.trim() }
    suspend fun setVoicePreset(value: String) = edit { it[KEY_VOICE_PRESET] = value }
    suspend fun setVoiceLanguage(value: String) = edit { it[KEY_VOICE_LANGUAGE] = value }
    suspend fun setVoiceContinuous(value: Boolean) = edit { it[KEY_VOICE_CONTINUOUS] = value }
    suspend fun setAppLockEnabled(value: Boolean) = edit { it[KEY_APP_LOCK] = value }
    suspend fun setAutoWorkoutMusic(value: Boolean) = edit { it[KEY_AUTO_WORKOUT_MUSIC] = value }
    suspend fun setBatteryButlerEnabled(value: Boolean) = edit { it[KEY_BATTERY_BUTLER] = value }
    suspend fun setChronoNudgesEnabled(value: Boolean) = edit { it[KEY_CHRONO_NUDGES] = value }
    suspend fun setSyncUrl(value: String) = edit { it[KEY_SYNC_URL] = value.trim() }
    suspend fun setSyncToken(value: String) = edit { it[KEY_SYNC_TOKEN] = value.trim() }
    suspend fun setSyncLastAt(value: Long) = edit { it[KEY_SYNC_LAST_AT] = value }
    suspend fun setSmokeFreePerDay(value: Int) = edit { it[KEY_SMOKE_FREE_PER_DAY] = value.coerceIn(0, 60) }
    suspend fun setSmokeFreePricePerPack(value: Float) = edit { it[KEY_SMOKE_FREE_PRICE] = value.coerceIn(0f, 500f) }
    suspend fun setVaultMaterial(saltB64: String, checkB64: String) = edit {
        it[KEY_VAULT_SALT] = saltB64
        it[KEY_VAULT_CHECK] = checkB64
    }
    suspend fun setAiMonthlyLimitRequests(value: Int) = edit { it[KEY_AI_MONTHLY_LIMIT] = value.coerceIn(0, 100_000) }
    suspend fun setMcpUrl(value: String) = edit { it[KEY_MCP_URL] = value.trim() }
    suspend fun setMcpToken(value: String) = edit { it[KEY_MCP_TOKEN] = value.trim() }
    suspend fun setAssistantWakeWord(value: Boolean) = edit { it[KEY_ASSISTANT_WAKE_WORD] = value }
    suspend fun setAssistantVoicePrint(value: Boolean) = edit { it[KEY_ASSISTANT_VOICEPRINT] = value }
    suspend fun setVoicePrintProfile(hz: Float, tolHz: Float) = edit {
        it[KEY_VOICEPRINT_HZ] = hz
        it[KEY_VOICEPRINT_TOL] = tolHz
    }
    suspend fun clearVoicePrintProfile() = edit {
        it[KEY_VOICEPRINT_HZ] = 0f
        it[KEY_VOICEPRINT_TOL] = 0f
    }
    suspend fun setBrowserAdBlock(value: Boolean) = edit { it[KEY_BROWSER_ADBLOCK] = value }
    suspend fun setVoiceInputLanguage(value: String) = edit { it[KEY_VOICE_INPUT_LANGUAGE] = value }
    suspend fun setChargeAlertsEnabled(value: Boolean) = edit { it[KEY_CHARGE_ALERTS] = value }
    suspend fun setGoalsReminderEnabled(value: Boolean) = edit { it[KEY_GOALS_REMINDER] = value }
    suspend fun setGoalsReminderMin(value: Int) = edit { it[KEY_GOALS_REMINDER_TIME] = value.coerceIn(0, 1439) }
    suspend fun setBrowserDoNotTrack(value: Boolean) = edit { it[KEY_BROWSER_DNT] = value }
    suspend fun setBrowserBlockThirdPartyCookies(value: Boolean) = edit { it[KEY_BROWSER_BLOCK_3P] = value }
    suspend fun setSyncAutoEnabled(value: Boolean) = edit { it[KEY_SYNC_AUTO] = value }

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
        private val KEY_AI_ONLINE = booleanPreferencesKey("ai_online_enabled")
        private val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")
        private val KEY_AI_KEY_GEMINI = stringPreferencesKey("ai_key_gemini")
        private val KEY_AI_KEY_GROK = stringPreferencesKey("ai_key_grok")
        private val KEY_AI_KEY_ZAI = stringPreferencesKey("ai_key_zai")
        private val KEY_AI_KEY_CUSTOM = stringPreferencesKey("ai_key_custom")
        private val KEY_AI_CUSTOM_URL = stringPreferencesKey("ai_custom_base_url")
        private val KEY_AI_MODEL_GEMINI = stringPreferencesKey("ai_model_gemini")
        private val KEY_AI_MODEL_GROK = stringPreferencesKey("ai_model_grok")
        private val KEY_AI_MODEL_ZAI = stringPreferencesKey("ai_model_zai")
        private val KEY_AI_MODEL_CUSTOM = stringPreferencesKey("ai_model_custom")
        private val KEY_VOICE_PRESET = stringPreferencesKey("voice_preset")
        private val KEY_VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        private val KEY_VOICE_CONTINUOUS = booleanPreferencesKey("voice_continuous")
        private val KEY_APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        private val KEY_AUTO_WORKOUT_MUSIC = booleanPreferencesKey("auto_workout_music")
        private val KEY_BATTERY_BUTLER = booleanPreferencesKey("battery_butler_enabled")
        private val KEY_CHRONO_NUDGES = booleanPreferencesKey("chrono_nudges_enabled")
        private val KEY_SYNC_URL = stringPreferencesKey("sync_url")
        private val KEY_SYNC_TOKEN = stringPreferencesKey("sync_token")
        private val KEY_SYNC_LAST_AT = longPreferencesKey("sync_last_at")
        private val KEY_SMOKE_FREE_PER_DAY = intPreferencesKey("smoke_free_per_day")
        private val KEY_SMOKE_FREE_PRICE = floatPreferencesKey("smoke_free_price_per_pack")
        private val KEY_VAULT_SALT = stringPreferencesKey("vault_salt_b64")
        private val KEY_VAULT_CHECK = stringPreferencesKey("vault_check_b64")
        private val KEY_AI_MONTHLY_LIMIT = intPreferencesKey("ai_monthly_limit_requests")
        private val KEY_MCP_URL = stringPreferencesKey("mcp_url")
        private val KEY_MCP_TOKEN = stringPreferencesKey("mcp_token")
        private val KEY_ASSISTANT_WAKE_WORD = booleanPreferencesKey("assistant_wake_word")
        private val KEY_ASSISTANT_VOICEPRINT = booleanPreferencesKey("assistant_voiceprint")
        private val KEY_VOICEPRINT_HZ = floatPreferencesKey("voiceprint_hz")
        private val KEY_VOICEPRINT_TOL = floatPreferencesKey("voiceprint_tol_hz")
        private val KEY_BROWSER_ADBLOCK = booleanPreferencesKey("browser_adblock")
        private val KEY_VOICE_INPUT_LANGUAGE = stringPreferencesKey("voice_input_language")
        private val KEY_CHARGE_ALERTS = booleanPreferencesKey("charge_alerts_enabled")
        private val KEY_GOALS_REMINDER = booleanPreferencesKey("goals_reminder_enabled")
        private val KEY_GOALS_REMINDER_TIME = intPreferencesKey("goals_reminder_time")
        private val KEY_BROWSER_DNT = booleanPreferencesKey("browser_dnt")
        private val KEY_BROWSER_BLOCK_3P = booleanPreferencesKey("browser_block_3p_cookies")
        private val KEY_SYNC_AUTO = booleanPreferencesKey("sync_auto_enabled")

        fun fromContext(context: Context): SettingsRepository = SettingsRepository(context.settingsStore)
    }
}
