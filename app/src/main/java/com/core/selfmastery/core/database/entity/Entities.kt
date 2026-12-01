package com.core.selfmastery.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.core.selfmastery.core.util.WeekDays

/** One row per calendar day for the discipline / celibacy journey. */
@Entity(tableName = "discipline_entries")
data class DisciplineEntry(
    @PrimaryKey val date: String, // ISO-8601 yyyy-MM-dd
    val checkedIn: Boolean = false,
    val relapsed: Boolean = false,
    val urgesResisted: Int = 0,
    val mood: Int? = null, // 1..5
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** A single drink entry (water or other beverage). */
@Entity(tableName = "water_entries")
data class WaterEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val amountMl: Int,
    val drinkType: String, // WATER, TEA, COFFEE, MILK, JUICE, OTHER
)

/** Recurrence modes for tasks. */
object Recurrence {
    const val NONE = "NONE"
    const val DAILY = "DAILY"
    const val WEEKDAYS = "WEEKDAYS"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    val ALL = listOf(NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY)
}

/** Personal task with optional recurrence (added in schema v2). */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String? = null,
    val priority: Int = 1, // 0 low, 1 normal, 2 high
    val dueAt: Long? = null,
    val category: String = "personal",
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "NONE") val recurrence: String = Recurrence.NONE,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
)

/** Subtask belonging to a task (schema v2). */
@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("taskId")],
)
data class SubtaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val done: Boolean = false,
    val position: Int = 0,
)

/** Private journal entry. */
@Entity(tableName = "journal_entries")
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val title: String? = null,
    val text: String,
    val mood: Int? = null, // 1..5
    val tags: String = "",
    val kind: String = KIND_JOURNAL,
) {
    companion object {
        const val KIND_JOURNAL = "journal"
        const val KIND_DISCIPLINE = "discipline"
        const val KIND_GRATITUDE = "gratitude"
        const val KIND_SLEEP = "sleep"
    }
}

/** Completed workout session. */
@Entity(tableName = "workout_sessions")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // yyyy-MM-dd
    val name: String,
    val durationMin: Int,
    val totalSets: Int,
    val exerciseSummary: String, // "Push-ups: 3x12; Squats: 4x15"
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Mindfulness practice session (breathing / meditation). */
@Entity(tableName = "practice_sessions")
data class PracticeSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val type: String, // BREATHING, MEDITATION
    val technique: String,
    val durationSec: Int,
)

/** Food / meal entry. */
@Entity(tableName = "meal_entries")
data class MealEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val mealType: String, // BREAKFAST, LUNCH, DINNER, SNACK
    val description: String,
    val calories: Int? = null,
    val proteinG: Int? = null,
)

// ---------------------------------------------------------------------------
// Music system (schema v2) — many-to-many categories and playlists.
// One physical audio file can belong to any number of categories/playlists.
// ---------------------------------------------------------------------------

/** Imported personal audio track (successor of the v1 `tracks` table). */
@Entity(tableName = "audio_tracks")
data class AudioTrack(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)

/** A music category. Built-in ones are seeded; the owner can add more. */
@Entity(tableName = "music_categories", indices = [Index(value = ["name"], unique = true)])
data class MusicCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val builtin: Boolean = false,
    val sortOrder: Int = 0,
) {
    companion object {
        /** Built-in categories, in display order. */
        val BUILTIN = listOf(
            "Meditation", "Yoga", "Stretching", "Cardio", "Strength", "Calisthenics",
            "Gym", "Combat", "Relaxation", "Sleep", "Deep Focus", "Study",
            "Motivation", "Walking", "Nature", "Ambient",
        )

        /** Maps v0.1.0 category strings onto v0.2.0 category names. */
        fun fromV1(raw: String): String = when (raw.trim().lowercase()) {
            "personal" -> "Personal"
            "relaxation" -> "Relaxation"
            "meditation" -> "Meditation"
            "deep focus" -> "Deep Focus"
            "study" -> "Study"
            "workout" -> "Gym"
            "motivation" -> "Motivation"
            "sleep" -> "Sleep"
            "nature" -> "Nature"
            "ambient" -> "Ambient"
            else -> raw.trim().ifBlank { "Personal" }
        }
    }
}

/** Track <-> category membership. */
@Entity(
    tableName = "track_categories",
    primaryKeys = ["trackId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = AudioTrack::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MusicCategory::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("trackId"), Index("categoryId")],
)
data class TrackCategoryCrossRef(
    val trackId: Long,
    val categoryId: Long,
)

/** A user playlist. */
@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Ordered playlist membership. */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AudioTrack::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int = 0,
)

// ---------------------------------------------------------------------------
// Alarm clock (schema v2)
// ---------------------------------------------------------------------------

/** Wake-up challenge types. */
object AlarmChallenge {
    const val NONE = "NONE"
    const val MATH = "MATH"
    const val PHRASE = "PHRASE"
    const val SEQUENCE = "SEQUENCE"
    val ALL = listOf(NONE, MATH, PHRASE, SEQUENCE)
}

/**
 * A wake-up alarm. `daysMask` is a MON..SUN bitmask (see [WeekDays]);
 * 0 means a one-time alarm that fires at its next occurrence and disables itself.
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "Alarm",
    val hour: Int, // 0..23
    val minute: Int, // 0..59
    val daysMask: Int = WeekDays.EVERY_DAY,
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    val challenge: String = AlarmChallenge.NONE,
    val challengeLevel: Int = 1, // 1 easy .. 3 hard
    val snoozeMinutes: Int = 9,
    val ringMinutes: Int = 15,
    val gradualVolume: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A user-created reminder (informational, unlike a wake-up alarm).
 * `daysMask` works like on [AlarmEntity]; 0 means one-time.
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val category: String = "Custom",
    val minuteOfDay: Int, // 0..1439
    val daysMask: Int = WeekDays.EVERY_DAY,
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        val CATEGORIES = listOf(
            "Hydration", "Meals", "Medicine", "Workout", "Meditation", "Breathing", "Sleep",
            "Bedtime", "Wake-up", "Hygiene", "Tasks", "Study", "Focus", "Discipline",
            "Journal", "Custom",
        )
    }
}

// ---------------------------------------------------------------------------
// Focus sessions (schema v2)
// ---------------------------------------------------------------------------

/** A completed (or abandoned) focus session. */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val plannedMin: Int,
    val actualMin: Int,
    val taskId: Long? = null,
    val completed: Boolean = false,
)

// ---------------------------------------------------------------------------
// CORE AI (schema v3)
// ---------------------------------------------------------------------------

/**
 * History of actions executed by the CORE AI assistant. Every action the AI
 * claims to perform is recorded here with its result — success or failure —
 * so the log is a truthful record, not a marketing surface.
 */
@Entity(tableName = "ai_actions")
data class AiActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val input: String,
    val intent: String,
    val summary: String,
    val success: Boolean,
)

// ---------------------------------------------------------------------------
// Notification history (schema v4)
// ---------------------------------------------------------------------------

/**
 * Audit trail of every notification the app actually posted (spec §8:
 * notification history + audit trail). Written by [NotificationHelper];
 * viewable in Settings.
 */
@Entity(tableName = "notification_log")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val channel: String,
    val title: String,
    val text: String,
)

/**
 * One urge episode. Kept separate from the daily discipline row so the owner
 * can see patterns (time of day, trigger, intensity) without turning the
 * daily streak into a per-minute log.
 */
@Entity(tableName = "urge_events")
data class UrgeEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val intensity: Int = 3, // 1..5, self-reported
    val trigger: String = "",
    val resisted: Boolean = true,
    val durationSec: Int = 0,
    val note: String = "",
)

// ---------------------------------------------------------------------------
// Life tracker (schema v6) — progress photos, daily metrics, Japa, routines
// ---------------------------------------------------------------------------

/** Photo categories used by the progress gallery and the Life dashboard. */
object PhotoCategory {
    const val WEIGHT = "WEIGHT"
    const val BEFORE_WORKOUT = "BEFORE_WORKOUT"
    const val AFTER_WORKOUT = "AFTER_WORKOUT"
    const val MEAL = "MEAL"
    const val WATER = "WATER"
    const val SKINCARE = "SKINCARE"
    const val SLEEP = "SLEEP"
    const val OTHER = "OTHER"

    val ALL = listOf(WEIGHT, BEFORE_WORKOUT, AFTER_WORKOUT, MEAL, WATER, SKINCARE, SLEEP, OTHER)

    fun label(raw: String): String = when (raw) {
        WEIGHT -> "Weight"
        BEFORE_WORKOUT -> "Before workout"
        AFTER_WORKOUT -> "After workout"
        MEAL -> "Meal"
        WATER -> "Water"
        SKINCARE -> "Skincare"
        SLEEP -> "Sleep"
        else -> "Moment"
    }
}

/**
 * A local progress photo. Only the app-private file path is stored; images are
 * copied into app storage so a gallery permission is not needed after import.
 */
@Entity(tableName = "progress_photos", indices = [Index("timestamp"), Index("category")])
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String = PhotoCategory.OTHER,
    val filePath: String,
    val caption: String? = null,
    val weightKg: Float? = null,
    val note: String? = null,
)

/** One row per day for manually logged body and recovery metrics. */
@Entity(tableName = "daily_metrics")
data class DailyMetricEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val weightKg: Float? = null,
    val sleepMinutes: Int? = null,
    val steps: Int = 0,
    val mood: Int? = null, // 1..5
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** A completed Nam Japa repetition session. */
@Entity(tableName = "japa_sessions", indices = [Index("timestamp")])
data class JapaSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val mantra: String = "Om Namah Shivaya",
    val count: Int,
    val durationSec: Int = 0,
)

/** Daily routine checklist item (skincare, shower, grooming, sleep prep). */
@Entity(tableName = "routine_logs", primaryKeys = ["date", "routineId"])
data class RoutineLogEntity(
    val date: String, // yyyy-MM-dd
    val routineId: String,
    val completedAt: Long = System.currentTimeMillis(),
)

/** Built-in routine definitions. Kept in code so they stay easy to evolve. */
object Routines {
    data class Definition(
        val id: String,
        val title: String,
        val timeOfDay: String,
        val steps: List<String>,
    )

    val ALL = listOf(
        Definition(
            "skin_am",
            "Morning skincare",
            "Morning",
            listOf("Cleanse", "Moisturise", "Sunscreen"),
        ),
        Definition(
            "skin_pm",
            "Night skincare",
            "Night",
            listOf("Cleanse", "Treat", "Moisturise"),
        ),
        Definition(
            "shower",
            "Shower",
            "Daily",
            listOf("Rinse", "Wash", "Dry", "Dress"),
        ),
        Definition(
            "grooming",
            "Grooming",
            "Daily",
            listOf("Brush", "Floss", "Nails", "Beard"),
        ),
        Definition(
            "sleep_prep",
            "Sleep preparation",
            "Night",
            listOf("Screens off", "Stretch", "Breathe", "Dark room"),
        ),
    )
}

// ---------------------------------------------------------------------------
// v1.0 — The All-Rounder additions
// ---------------------------------------------------------------------------

/** Vault categories. */
object VaultCategory {
    const val PASSWORD = "PASSWORD"
    const val BANK = "BANK"
    const val EMAIL = "EMAIL"
    const val WEBSITE = "WEBSITE"
    const val NOTE = "NOTE"
    val ALL = listOf(PASSWORD, BANK, EMAIL, WEBSITE, NOTE)

    fun label(raw: String): String = when (raw) {
        PASSWORD -> "Password"
        BANK -> "Bank account"
        EMAIL -> "Email / Gmail"
        WEBSITE -> "Website login"
        NOTE -> "Secure note"
        else -> "Secret"
    }
}

/**
 * One encrypted vault item (password, bank account, email login, website).
 * Secrets are AES-256-GCM encrypted with a key derived from the owner's
 * passphrase; the passphrase itself is never stored anywhere.
 */
@Entity(tableName = "vault_entries", indices = [Index("category")])
data class VaultEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = VaultCategory.PASSWORD,
    val title: String,
    val username: String = "", // e-mail / login / IBAN holder etc.
    val secretEnc: String,     // encrypted password / secret
    val url: String = "",
    val notesEnc: String = "", // encrypted notes
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** A body elimination log entry (hydration accountability, gut health). */
@Entity(tableName = "body_logs", indices = [Index("timestamp")])
data class BodyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val kind: String,     // BodyLogKind.PEE / POOP / GARLIC / GINGER / CLOVE / HAIR_WASH / BATH
    val bristol: Int? = null, // Bristol stool scale 1..7 (POOP only)
)

object BodyLogKind {
    const val PEE = "PEE"
    const val POOP = "POOP"
    // Immunity foods the owner tracks daily (garlic, ginger, clove).
    const val GARLIC = "GARLIC"
    const val GINGER = "GINGER"
    const val CLOVE = "CLOVE"
    // Hygiene cycle logs (hair wash day, full bath day).
    const val HAIR_WASH = "HAIR_WASH"
    const val BATH = "BATH"

    /** All loggable kinds, in display order. */
    val LOGGABLE = listOf(PEE, POOP, GARLIC, GINGER, CLOVE, HAIR_WASH, BATH)

    fun label(raw: String): String = when (raw) {
        PEE -> "Pee"
        POOP -> "Poop"
        GARLIC -> "Garlic"
        GINGER -> "Ginger"
        CLOVE -> "Clove"
        HAIR_WASH -> "Hair wash"
        BATH -> "Bath"
        else -> raw.lowercase().replaceFirstChar { it.uppercase() }
    }
}

/** One row per day of online-AI usage (requests + tokens, for the monthly cap). */
@Entity(tableName = "ai_usage")
data class AiUsageEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val provider: String,
    val requests: Int = 0,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
)

/** One row per logged day in the smoke-free program. */
@Entity(tableName = "smoke_free_days")
data class SmokeFreeEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val smokeFree: Boolean = true,
    val cigarettesSmoked: Int = 0,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
