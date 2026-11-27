package com.core.selfmastery.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackEntity
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.database.entity.WorkoutSession
import kotlinx.coroutines.flow.Flow

@Dao
interface DisciplineDao {
    @Query("SELECT * FROM discipline_entries ORDER BY date DESC")
    fun observeAll(): Flow<List<DisciplineEntry>>

    @Query("SELECT * FROM discipline_entries ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DisciplineEntry>>

    @Query("SELECT * FROM discipline_entries WHERE date = :date LIMIT 1")
    suspend fun findByDate(date: String): DisciplineEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DisciplineEntry)

    @Query("SELECT COUNT(*) FROM discipline_entries")
    suspend fun count(): Int
}

@Dao
interface WaterDao {
    @Insert
    suspend fun insert(entry: WaterEntry): Long

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entries WHERE timestamp BETWEEN :from AND :to")
    fun observeTotalBetween(from: Long, to: Long): Flow<Int>

    @Query("SELECT * FROM water_entries WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<WaterEntry>>

    @Query("SELECT * FROM water_entries WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<WaterEntry>>

    @Query("DELETE FROM water_entries WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("UPDATE tasks SET completed = :completed, completedAt = :completedAt WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean, completedAt: Long?)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM tasks WHERE completed = 0 ORDER BY priority DESC, dueAt IS NULL, dueAt ASC, createdAt DESC")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE completed = 1 ORDER BY completedAt DESC LIMIT 50")
    fun observeCompleted(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 30")
    fun search(query: String): Flow<List<TaskEntity>>
}

@Dao
interface JournalDao {
    @Insert
    suspend fun insert(entry: JournalEntry): Long

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM journal_entries ORDER BY createdAt DESC LIMIT 300")
    fun observeAll(): Flow<List<JournalEntry>>

    @Query("SELECT * FROM journal_entries WHERE text LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 50")
    fun search(query: String): Flow<List<JournalEntry>>
}

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(session: WorkoutSession): Long

    @Query("SELECT * FROM workout_sessions ORDER BY createdAt DESC LIMIT 200")
    fun observeAll(): Flow<List<WorkoutSession>>

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PracticeDao {
    @Insert
    suspend fun insert(session: PracticeSession): Long

    @Query("SELECT * FROM practice_sessions ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<PracticeSession>>

    @Query("SELECT * FROM practice_sessions WHERE timestamp >= :since")
    fun observeSince(since: Long): Flow<List<PracticeSession>>
}

@Dao
interface MealDao {
    @Insert
    suspend fun insert(entry: MealEntry): Long

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM meal_entries WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<MealEntry>>

    @Query("SELECT * FROM meal_entries WHERE timestamp >= :since ORDER BY timestamp DESC LIMIT 300")
    fun observeSince(since: Long): Flow<List<MealEntry>>
}

@Dao
interface TrackDao {
    @Insert
    suspend fun insert(track: TrackEntity): Long

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE tracks SET category = :category WHERE id = :id")
    suspend fun setCategory(id: Long, category: String)

    @Query("UPDATE tracks SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: Long)

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TrackEntity>>
}
