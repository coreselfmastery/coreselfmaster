package com.core.selfmastery.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * v8 (v1.1.0) — the All-Pointer wave 3 tables: goals with make-up-day
 * streaks, saved places for the map, and per-app daily limits.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val unit: String = "times",   // times / ml / min / pages / reps
    val dailyTarget: Int = 1,
    val builtin: Boolean = false, // seeded immunity goals (garlic/ginger/clove)
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "goal_logs", indices = [Index("goalId"), Index("date")])
data class GoalLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val date: String, // ISO yyyy-MM-dd
    val amount: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "place_visits", indices = [Index("timestamp")])
data class PlaceVisitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val isHome: Boolean = false,
)

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val minutesPerDay: Int,
    val lastNudgeDate: String = "", // ISO date of the last "time's up" nudge
)
