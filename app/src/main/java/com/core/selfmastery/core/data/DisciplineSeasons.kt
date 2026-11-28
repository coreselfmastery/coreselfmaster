package com.core.selfmastery.core.data

/**
 * The brahmacharya path is long, so it is split into seasons. Seasons give the
 * owner a nearby target instead of an intimidating 365-day number, and they
 * match the language used in the UI and notifications.
 *
 * Seasons are pure data: no Android, no storage, easy to unit-test.
 */
data class DisciplineSeason(
    val id: String,
    val name: String,
    val subtitle: String,
    val motto: String,
    val startDay: Int,
    val endDay: Int,
) {
    val length: Int get() = (endDay - startDay + 1).coerceAtLeast(1)
    fun contains(streak: Int): Boolean = streak in startDay..endDay
    fun progress(streak: Int): Float =
        if (streak <= 0) 0f
        else ((streak - startDay + 1).toFloat() / length.toFloat()).coerceIn(0f, 1f)
}

object DisciplineSeasons {

    val FOUNDATION = DisciplineSeason(
        id = "foundation",
        name = "Foundation",
        subtitle = "Days 1–30",
        motto = "Build the base. Keep it boring.",
        startDay = 0,
        endDay = 29,
    )
    val FORGE = DisciplineSeason(
        id = "forge",
        name = "Forge",
        subtitle = "Days 31–90",
        motto = "Pressure reveals the man.",
        startDay = 30,
        endDay = 89,
    )
    val MASTERY = DisciplineSeason(
        id = "mastery",
        name = "Mastery",
        subtitle = "Days 91–180",
        motto = "Discipline becomes identity.",
        startDay = 90,
        endDay = 179,
    )
    val SOVEREIGNTY = DisciplineSeason(
        id = "sovereignty",
        name = "Sovereignty",
        subtitle = "Days 181–365",
        motto = "You lead yourself. No one has to.",
        startDay = 180,
        endDay = 364,
    )
    val LEGEND = DisciplineSeason(
        id = "legend",
        name = "Legend",
        subtitle = "Beyond one year",
        motto = "A standard other men can follow.",
        startDay = 365,
        endDay = Int.MAX_VALUE,
    )

    val ALL = listOf(FOUNDATION, FORGE, MASTERY, SOVEREIGNTY, LEGEND)

    fun forStreak(streak: Int): DisciplineSeason =
        ALL.firstOrNull { it.contains(streak.coerceAtLeast(0)) } ?: FOUNDATION

    fun next(streak: Int): DisciplineSeason? {
        val current = forStreak(streak)
        val index = ALL.indexOf(current)
        return ALL.getOrNull(index + 1)
    }

    fun progress(streak: Int): Float = forStreak(streak).progress(streak)

    fun daysToNext(streak: Int): Int? =
        next(streak)?.let { (it.startDay - streak).coerceAtLeast(0) }
}
