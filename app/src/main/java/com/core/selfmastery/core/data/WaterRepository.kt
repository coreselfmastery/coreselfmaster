package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.WaterDao
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.util.TimeUtils
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WaterRepository(private val dao: WaterDao) {

    fun observeTodayTotal(): Flow<Int> =
        dao.observeTotalBetween(TimeUtils.startOfDayMillis(), TimeUtils.endOfDayMillis())

    /** Totals per day for the last [days] days, oldest first. */
    fun observeDailyTotals(days: Int = 7): Flow<List<DailyTotal>> =
        dao.observeSince(
            TimeUtils.startOfDayMillis(LocalDate.now().minusDays((days - 1).toLong()))
        ).map { entries ->
            val byDay = entries.groupBy { entry ->
                Instant_dayOf(entry.timestamp)
            }
            (0 until days).map { offset ->
                val date = LocalDate.now().minusDays((days - 1 - offset).toLong())
                DailyTotal(
                    date = date,
                    totalMl = byDay[date].orEmpty().sumOf { it.amountMl },
                )
            }
        }

    fun observeTodayEntries(): Flow<List<WaterEntry>> =
        dao.observeBetween(TimeUtils.startOfDayMillis(), TimeUtils.endOfDayMillis())

    /** Raw entries for the last [days] days — pattern learning input. */
    fun observeRecentEntries(days: Int = 60): Flow<List<WaterEntry>> =
        dao.observeSince(
            TimeUtils.startOfDayMillis(LocalDate.now().minusDays((days - 1).toLong()))
        )

    suspend fun add(amountMl: Int, drinkType: String = "WATER") {
        dao.insert(
            WaterEntry(
                timestamp = System.currentTimeMillis(),
                amountMl = amountMl,
                drinkType = drinkType,
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private fun Instant_dayOf(millis: Long): LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    data class DailyTotal(val date: LocalDate, val totalMl: Int)
}
