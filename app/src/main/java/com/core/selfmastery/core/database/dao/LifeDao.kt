package com.core.selfmastery.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.core.selfmastery.core.database.entity.DailyMetricEntity
import com.core.selfmastery.core.database.entity.JapaSessionEntity
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.database.entity.RoutineLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeDao {
    @Insert
    suspend fun insertPhoto(photo: ProgressPhotoEntity): Long

    @Query("DELETE FROM progress_photos WHERE id = :id")
    suspend fun deletePhoto(id: Long)

    @Query("SELECT * FROM progress_photos ORDER BY timestamp DESC LIMIT 500")
    fun observePhotos(): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM progress_photos WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observePhotosSince(since: Long): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM progress_photos WHERE category = :category ORDER BY timestamp DESC LIMIT 500")
    fun observePhotosInCategory(category: String): Flow<List<ProgressPhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetric(metric: DailyMetricEntity)

    @Query("SELECT * FROM daily_metrics WHERE date = :date LIMIT 1")
    suspend fun findMetric(date: String): DailyMetricEntity?

    @Query("SELECT * FROM daily_metrics ORDER BY date DESC LIMIT :limit")
    fun observeMetrics(limit: Int): Flow<List<DailyMetricEntity>>

    @Query("SELECT * FROM daily_metrics WHERE date >= :fromDate ORDER BY date ASC")
    fun observeMetricsSince(fromDate: String): Flow<List<DailyMetricEntity>>

    @Query("SELECT * FROM daily_metrics ORDER BY date ASC")
    suspend fun snapshotMetrics(): List<DailyMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreMetrics(metrics: List<DailyMetricEntity>)

    @Insert
    suspend fun insertJapa(session: JapaSessionEntity): Long

    @Query("SELECT * FROM japa_sessions ORDER BY timestamp DESC LIMIT 300")
    fun observeJapa(): Flow<List<JapaSessionEntity>>

    @Query("SELECT * FROM japa_sessions WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeJapaSince(since: Long): Flow<List<JapaSessionEntity>>

    @Query("SELECT COALESCE(SUM(count), 0) FROM japa_sessions")
    fun observeJapaTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM japa_sessions")
    fun observeJapaSessionCount(): Flow<Int>

    @Query("SELECT * FROM japa_sessions")
    suspend fun snapshotJapa(): List<JapaSessionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreJapa(sessions: List<JapaSessionEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markRoutine(log: RoutineLogEntity)

    @Query("DELETE FROM routine_logs WHERE date = :date AND routineId = :routineId")
    suspend fun unmarkRoutine(date: String, routineId: String)

    @Query("SELECT * FROM routine_logs WHERE date = :date ORDER BY routineId ASC")
    fun observeRoutines(date: String): Flow<List<RoutineLogEntity>>

    @Query("SELECT * FROM routine_logs WHERE date >= :fromDate ORDER BY date DESC")
    fun observeRoutinesSince(fromDate: String): Flow<List<RoutineLogEntity>>

    @Query("SELECT * FROM routine_logs ORDER BY date DESC")
    suspend fun snapshotRoutines(): List<RoutineLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreRoutines(logs: List<RoutineLogEntity>): List<Long>
}
