package com.core.selfmastery.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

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

/** Personal task. */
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

/** Imported personal audio track. */
@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,
    val category: String = "Personal",
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)
