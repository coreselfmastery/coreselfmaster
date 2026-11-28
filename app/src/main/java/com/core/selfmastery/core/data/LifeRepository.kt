package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.LifeDao
import com.core.selfmastery.core.database.entity.DailyMetricEntity
import com.core.selfmastery.core.database.entity.JapaSessionEntity
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.database.entity.RoutineLogEntity
import com.core.selfmastery.core.util.TimeUtils
import java.io.File
import kotlinx.coroutines.flow.Flow

/**
 * Local-only life tracker: progress photos, body metrics, Japa and routines.
 * Nothing here touches the network or a cloud service.
 */
class LifeRepository(private val dao: LifeDao) {
    fun observePhotos(): Flow<List<ProgressPhotoEntity>> = dao.observePhotos()

    fun observePhotosSince(since: Long): Flow<List<ProgressPhotoEntity>> =
        dao.observePhotosSince(since)

    fun observePhotosInCategory(category: String): Flow<List<ProgressPhotoEntity>> =
        dao.observePhotosInCategory(category)

    fun observeMetrics(limit: Int = 90): Flow<List<DailyMetricEntity>> = dao.observeMetrics(limit)

    fun observeMetricsSince(fromDate: String): Flow<List<DailyMetricEntity>> =
        dao.observeMetricsSince(fromDate)

    fun observeJapa(): Flow<List<JapaSessionEntity>> = dao.observeJapa()

    fun observeJapaSince(since: Long): Flow<List<JapaSessionEntity>> = dao.observeJapaSince(since)

    fun observeJapaTotal(): Flow<Int> = dao.observeJapaTotal()

    fun observeJapaSessionCount(): Flow<Int> = dao.observeJapaSessionCount()

    fun observeRoutines(date: String = TimeUtils.todayIso()): Flow<List<RoutineLogEntity>> =
        dao.observeRoutines(date)

    fun observeRoutinesSince(fromDate: String): Flow<List<RoutineLogEntity>> =
        dao.observeRoutinesSince(fromDate)

    suspend fun addPhoto(
        filePath: String,
        category: String,
        caption: String? = null,
        weightKg: Float? = null,
        note: String? = null,
        timestamp: Long = System.currentTimeMillis(),
    ): Long = dao.insertPhoto(
        ProgressPhotoEntity(
            timestamp = timestamp,
            category = category,
            filePath = filePath,
            caption = caption?.trim()?.ifBlank { null },
            weightKg = weightKg,
            note = note?.trim()?.ifBlank { null },
        ),
    )

    suspend fun deletePhoto(photo: ProgressPhotoEntity) {
        dao.deletePhoto(photo.id)
        runCatching { File(photo.filePath).delete() }
    }

    suspend fun findMetric(date: String): DailyMetricEntity? = dao.findMetric(date)

    suspend fun saveMetric(metric: DailyMetricEntity) = dao.upsertMetric(
        metric.copy(updatedAt = System.currentTimeMillis()),
    )

    /** Saves only the fields supplied; the rest of today's row is preserved. */
    suspend fun updateToday(
        weightKg: Float? = null,
        sleepMinutes: Int? = null,
        steps: Int? = null,
        mood: Int? = null,
        note: String? = null,
        date: String = TimeUtils.todayIso(),
    ) {
        val old = dao.findMetric(date)
        dao.upsertMetric(
            DailyMetricEntity(
                date = date,
                weightKg = weightKg ?: old?.weightKg,
                sleepMinutes = sleepMinutes ?: old?.sleepMinutes,
                steps = steps ?: old?.steps ?: 0,
                mood = mood ?: old?.mood,
                note = note ?: old?.note,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addJapa(count: Int, mantra: String, durationSec: Int = 0) {
        if (count <= 0) return
        dao.insertJapa(
            JapaSessionEntity(
                mantra = mantra.ifBlank { "Om Namah Shivaya" },
                count = count,
                durationSec = durationSec.coerceAtLeast(0),
            ),
        )
    }

    suspend fun setRoutineDone(routineId: String, done: Boolean, date: String = TimeUtils.todayIso()) {
        if (done) {
            dao.markRoutine(RoutineLogEntity(date = date, routineId = routineId))
        } else {
            dao.unmarkRoutine(date, routineId)
        }
    }
}
