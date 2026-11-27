package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.JournalDao
import com.core.selfmastery.core.database.dao.MealDao
import com.core.selfmastery.core.database.dao.PracticeDao
import com.core.selfmastery.core.database.dao.TaskDao
import com.core.selfmastery.core.database.dao.TrackDao
import com.core.selfmastery.core.database.dao.WorkoutDao
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackEntity
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.util.TimeUtils
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val dao: TaskDao) {
    fun observeActive(): Flow<List<TaskEntity>> = dao.observeActive()
    fun observeCompleted(): Flow<List<TaskEntity>> = dao.observeCompleted()
    fun search(query: String): Flow<List<TaskEntity>> = dao.search(query)

    suspend fun add(title: String, notes: String?, priority: Int, dueAt: Long?, category: String) {
        if (title.isBlank()) return
        dao.insert(
            TaskEntity(
                title = title.trim(),
                notes = notes?.trim()?.ifBlank { null },
                priority = priority,
                dueAt = dueAt,
                category = category,
            )
        )
    }

    suspend fun setCompleted(id: Long, completed: Boolean) =
        dao.setCompleted(id, completed, if (completed) System.currentTimeMillis() else null)

    suspend fun delete(id: Long) = dao.delete(id)
}

class JournalRepository(private val dao: JournalDao) {
    fun observeAll(): Flow<List<JournalEntry>> = dao.observeAll()
    fun search(query: String): Flow<List<JournalEntry>> = dao.search(query)

    suspend fun add(title: String?, text: String, mood: Int?, tags: String, kind: String) {
        if (text.isBlank() && title.isNullOrBlank()) return
        dao.insert(
            JournalEntry(
                createdAt = System.currentTimeMillis(),
                title = title?.trim()?.ifBlank { null },
                text = text.trim(),
                mood = mood,
                tags = tags.trim(),
                kind = kind,
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

class WorkoutRepository(private val dao: WorkoutDao) {
    fun observeAll(): Flow<List<WorkoutSession>> = dao.observeAll()

    suspend fun save(session: WorkoutSession): Long = dao.insert(session)
    suspend fun delete(id: Long) = dao.delete(id)
}

class PracticeRepository(private val dao: PracticeDao) {
    fun observeAll(): Flow<List<PracticeSession>> = dao.observeAll()
    fun observeSince(since: Long): Flow<List<PracticeSession>> = dao.observeSince(since)

    suspend fun log(type: String, technique: String, durationSec: Int) {
        if (durationSec < 5) return
        dao.insert(
            PracticeSession(
                timestamp = System.currentTimeMillis(),
                type = type,
                technique = technique,
                durationSec = durationSec,
            )
        )
    }
}

class NutritionRepository(private val dao: MealDao) {
    fun observeToday(): Flow<List<MealEntry>> =
        dao.observeBetween(TimeUtils.startOfDayMillis(), TimeUtils.endOfDayMillis())

    fun observeRecent(): Flow<List<MealEntry>> =
        dao.observeSince(System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000)

    suspend fun add(mealType: String, description: String, calories: Int?, proteinG: Int?) {
        if (description.isBlank()) return
        dao.insert(
            MealEntry(
                timestamp = System.currentTimeMillis(),
                mealType = mealType,
                description = description.trim(),
                calories = calories,
                proteinG = proteinG,
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

class MusicRepository(private val dao: TrackDao) {
    fun observeAll(): Flow<List<TrackEntity>> = dao.observeAll()

    suspend fun add(title: String, uri: String, category: String): Long =
        dao.insert(
            TrackEntity(
                title = title.ifBlank { "Untitled" },
                uri = uri,
                category = category,
            )
        )

    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun setCategory(id: Long, category: String) = dao.setCategory(id, category)
    suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)
}
