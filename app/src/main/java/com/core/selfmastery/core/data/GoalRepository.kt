package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.GoalDao
import com.core.selfmastery.core.database.dao.GoalLogDao
import com.core.selfmastery.core.database.entity.GoalEntity
import com.core.selfmastery.core.database.entity.GoalLogEntity
import com.core.selfmastery.core.database.entity.PlaceVisitEntity
import com.core.selfmastery.core.database.dao.PlaceDao
import com.core.selfmastery.core.database.dao.AppLimitDao
import com.core.selfmastery.core.database.entity.AppLimitEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** A goal with its full make-up-day streak status, ready for the UI. */
data class GoalWithStatus(
    val goal: GoalEntity,
    val status: GoalStreak.Status,
    val doneToday: Int,
)

/**
 * Goals & targets with the make-up-day streak engine.
 * Also hosts the built-in immunity goals (garlic / ginger / cloves) so the
 * owner's food-tracking rule becomes a real chain, not a note.
 */
class GoalRepository(
    private val goalDao: GoalDao,
    private val logDao: GoalLogDao,
) {
    fun observeGoals(): Flow<List<GoalEntity>> = goalDao.observeActive()

    fun observeLogs(goalId: Long): Flow<List<GoalLogEntity>> = logDao.observeForGoal(goalId)

    suspend fun create(title: String, unit: String, dailyTarget: Int): Long =
        goalDao.upsert(
            GoalEntity(
                title = title.trim().ifBlank { "New goal" },
                unit = unit,
                dailyTarget = dailyTarget.coerceIn(1, 100000),
            ),
        )

    suspend fun archive(id: Long) = goalDao.archive(id)

    suspend fun log(goalId: Long, amount: Int, date: LocalDate = LocalDate.now()) {
        val goal = goalDao.byId(goalId) ?: return
        logDao.insert(
            GoalLogEntity(goalId = goalId, date = date.toString(), amount = amount.coerceIn(0, 100000)),
        )
    }

    /** Increment by [delta] (may be negative, floor 0) — quick-tap logging. */
    suspend fun adjust(goalId: Long, delta: Int, date: LocalDate = LocalDate.now()) {
        val current = todayAmount(goalId, date)
        val next = (current + delta).coerceAtLeast(0)
        logDao.deleteForDay(goalId, date.toString())
        logDao.insert(GoalLogEntity(goalId = goalId, date = date.toString(), amount = next))
    }

    suspend fun todayAmount(goalId: Long, date: LocalDate = LocalDate.now()): Int =
        logDao.forGoals(listOf(goalId)).filter { it.date == date.toString() }.sumOf { it.amount }

    /** Full status list for the Goals screen (streaks, make-up days, progress). */
    suspend fun statuses(): List<GoalWithStatus> {
        val goals = goalDao.active()
        if (goals.isEmpty()) return emptyList()
        val idSet = goals.map { it.id }
        val logs = logDao.forGoals(idSet)
        return goals.map { goal ->
            val totals = logs.filter { it.goalId == goal.id }
                .groupBy({ it.date }, { it.amount })
                .mapValues { (_, v) -> v.sum() }
            GoalWithStatus(goal, GoalStreak.status(totals, goal.dailyTarget, LocalDate.now()), totals[LocalDate.now().toString()] ?: 0)
        }
    }

    /** Short spoken summary for the daily goals check notification. */
    suspend fun dailySummary(): String {
        val statuses = statuses()
        if (statuses.isEmpty()) return ""
        val makeUps = statuses.filter { it.status.makeUpDay && !it.status.targetTodayMet }
        val open = statuses.filter { !it.status.targetTodayMet && !it.status.makeUpDay }
        return buildString {
            if (makeUps.isNotEmpty()) {
                append("Mandatory make-up day: ")
                append(makeUps.joinToString(", ") { "${it.goal.title} — ${it.status.requiredToday} ${it.goal.unit} required" })
                append(". Miss it and the streak resets. ")
            }
            if (open.isNotEmpty()) {
                append("Still open: ")
                append(open.joinToString(", ") { "${it.goal.title} (${it.status.doneToday}/${it.status.requiredToday})" })
                append(".")
            }
            if (makeUps.isEmpty() && open.isEmpty()) append("All targets met today. The chain holds.")
        }
    }

    /** Seeds/repairs the built-in immunity goals. Idempotent. */
    suspend fun ensureBuiltins() {
        val existing = goalDao.builtinActive()
        val wanted = listOf(
            "Garlic" to 1,
            "Ginger" to 1,
            "Cloves" to 1,
        )
        for ((title, target) in wanted) {
            if (existing.none { it.title.equals(title, ignoreCase = true) }) {
                goalDao.upsert(GoalEntity(title = title, unit = "serving", dailyTarget = target, builtin = true))
            }
        }
    }
}

/** Saved places for the map screen. */
class PlaceRepository(private val dao: PlaceDao) {
    fun observeRecent(): Flow<List<PlaceVisitEntity>> = dao.observeRecent()

    suspend fun home(): PlaceVisitEntity? = dao.home()

    suspend fun setHome(label: String, lat: Double, lon: Double) {
        dao.clearHome()
        dao.insert(PlaceVisitEntity(timestamp = System.currentTimeMillis(), label = label, latitude = lat, longitude = lon, isHome = true))
    }

    suspend fun save(label: String, lat: Double, lon: Double): Long =
        dao.insert(PlaceVisitEntity(timestamp = System.currentTimeMillis(), label = label, latitude = lat, longitude = lon))

    suspend fun delete(id: Long) = dao.delete(id)
}

/** Per-app daily limits (social-media control). */
class AppLimitRepository(private val dao: AppLimitDao) {
    fun observeAll(): Flow<List<AppLimitEntity>> = dao.observeAll()

    suspend fun set(packageName: String, label: String, minutesPerDay: Int) =
        dao.upsert(AppLimitEntity(packageName = packageName, label = label, minutesPerDay = minutesPerDay.coerceIn(1, 1440)))

    suspend fun remove(packageName: String) = dao.delete(packageName)

    suspend fun all(): List<AppLimitEntity> = dao.all()

    suspend fun markNudged(packageName: String, date: String) = dao.markNudged(packageName, date)
}
