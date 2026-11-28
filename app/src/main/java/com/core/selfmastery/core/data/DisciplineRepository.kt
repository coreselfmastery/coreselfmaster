package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.DisciplineDao
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.util.TimeUtils
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DisciplineRepository(private val dao: DisciplineDao) {

    fun observeDashboard(): Flow<DisciplineStats.Dashboard> =
        dao.observeAll().map { DisciplineStats.compute(it, LocalDate.now()) }

    fun observeRecentEntries(limit: Int = 120): Flow<List<DisciplineEntry>> =
        dao.observeRecent(limit)

    fun observeAll(): Flow<List<DisciplineEntry>> = dao.observeAll()

    suspend fun checkInToday(mood: Int? = null, note: String? = null) {
        val today = TimeUtils.todayIso()
        val existing = dao.findByDate(today)
        dao.upsert(
            (existing ?: DisciplineEntry(date = today)).copy(
                checkedIn = true,
                relapsed = false,
                mood = mood ?: existing?.mood,
                note = note ?: existing?.note,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun recordRelapse(note: String?, triggers: String) {
        val today = TimeUtils.todayIso()
        val existing = dao.findByDate(today)
        dao.upsert(
            (existing ?: DisciplineEntry(date = today)).copy(
                relapsed = true,
                checkedIn = false,
                note = note,
                urgesResisted = existing?.urgesResisted ?: 0,
                updatedAt = System.currentTimeMillis(),
            )
        )
        if (triggers.isNotBlank()) {
            // Triggers are preserved in the note for the journal timeline.
            val merged = listOfNotNull(existing?.note, "Triggers: $triggers").joinToString(separator = " | ")
            dao.upsert(
                (dao.findByDate(today) ?: DisciplineEntry(date = today)).copy(
                    relapsed = true,
                    checkedIn = false,
                    note = merged,
                )
            )
        }
    }

    suspend fun recordUrgeResisted() {
        val today = TimeUtils.todayIso()
        val existing = dao.findByDate(today)
        dao.upsert(
            (existing ?: DisciplineEntry(date = today)).copy(
                checkedIn = true,
                relapsed = false,
                urgesResisted = (existing?.urgesResisted ?: 0) + 1,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}
