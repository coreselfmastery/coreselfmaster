package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.UrgeDao
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import kotlinx.coroutines.flow.Flow

/** Structured urge journal for the brahmacharya / celibacy path. */
class UrgeRepository(private val dao: UrgeDao) {

    fun observeAll(): Flow<List<UrgeEventEntity>> = dao.observeAll()

    fun observeRecent(limit: Int = 120): Flow<List<UrgeEventEntity>> = dao.observeRecent(limit)

    suspend fun log(
        intensity: Int,
        trigger: String,
        resisted: Boolean,
        durationSec: Int = 0,
        note: String = "",
    ): Long = dao.insert(
        UrgeEventEntity(
            timestamp = System.currentTimeMillis(),
            intensity = intensity.coerceIn(1, 5),
            trigger = trigger.trim(),
            resisted = resisted,
            durationSec = durationSec.coerceAtLeast(0),
            note = note.trim(),
        )
    )

    suspend fun delete(id: Long) = dao.delete(id)
}
