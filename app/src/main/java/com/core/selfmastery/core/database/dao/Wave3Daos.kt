package com.core.selfmastery.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.core.selfmastery.core.database.entity.AppLimitEntity
import com.core.selfmastery.core.database.entity.GoalEntity
import com.core.selfmastery.core.database.entity.GoalLogEntity
import com.core.selfmastery.core.database.entity.PlaceVisitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE archived = 0 ORDER BY builtin DESC, createdAt ASC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE archived = 0")
    suspend fun active(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun byId(id: Long): GoalEntity?

    @Query("SELECT * FROM goals WHERE builtin = 1 AND archived = 0")
    suspend fun builtinActive(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: GoalEntity): Long

    @Query("UPDATE goals SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE goals SET archived = 0 WHERE builtin = 1")
    suspend fun restoreBuiltins()

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface GoalLogDao {
    @Query("SELECT * FROM goal_logs WHERE goalId = :goalId ORDER BY date DESC")
    fun observeForGoal(goalId: Long): Flow<List<GoalLogEntity>>

    @Query("SELECT * FROM goal_logs WHERE date >= :sinceIso ORDER BY date DESC")
    suspend fun since(sinceIso: String): List<GoalLogEntity>

    @Query("SELECT * FROM goal_logs WHERE goalId IN (:goalIds)")
    suspend fun forGoals(goalIds: List<Long>): List<GoalLogEntity>

    @Insert
    suspend fun insert(log: GoalLogEntity): Long

    @Query("DELETE FROM goal_logs WHERE goalId = :goalId AND date = :date")
    suspend fun deleteForDay(goalId: Long, date: String)
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM place_visits ORDER BY timestamp DESC LIMIT 300")
    fun observeRecent(): Flow<List<PlaceVisitEntity>>

    @Query("SELECT * FROM place_visits WHERE isHome = 1 ORDER BY timestamp DESC LIMIT 1")
    suspend fun home(): PlaceVisitEntity?

    @Insert
    suspend fun insert(place: PlaceVisitEntity): Long

    @Query("DELETE FROM place_visits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE place_visits SET isHome = 0 WHERE isHome = 1")
    suspend fun clearHome()
}

@Dao
interface AppLimitDao {
    @Query("SELECT * FROM app_limits ORDER BY packageName ASC")
    fun observeAll(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits")
    suspend fun all(): List<AppLimitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(limit: AppLimitEntity)

    @Query("DELETE FROM app_limits WHERE packageName = :pkg")
    suspend fun delete(pkg: String)

    @Query("UPDATE app_limits SET lastNudgeDate = :date WHERE packageName = :pkg")
    suspend fun markNudged(pkg: String, date: String)
}
