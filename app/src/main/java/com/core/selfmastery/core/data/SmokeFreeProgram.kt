package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.entity.SmokeFreeEntity
import java.time.LocalDate

/**
 * Pure smoke-free program logic — no Android, fully unit-testable.
 *
 * Health facts below are the widely published WHO / CDC / NHS milestones for
 * quitting; they are motivational, not a diagnosis.
 */
object SmokeFreeProgram {

    data class Milestone(val days: Int, val title: String, val fact: String)

    val TIMELINE = listOf(
        Milestone(0, "20 minutes", "Heart rate and blood pressure start dropping back toward normal."),
        Milestone(0, "8 hours", "Nicotine and carbon monoxide levels in the blood fall to half."),
        Milestone(1, "24 hours", "Carbon monoxide clears from the blood. Heart attack risk starts falling."),
        Milestone(2, "48 hours", "Nerve endings regrow. Taste and smell begin to sharpen."),
        Milestone(3, "72 hours", "Bronchial tubes relax. Breathing gets easier, energy rises."),
        Milestone(14, "2 weeks", "Circulation improves. Lung function climbs toward its ceiling."),
        Milestone(90, "3 months", "Coughing and shortness of breath keep decreasing."),
        Milestone(365, "1 year", "Coronary heart disease risk is about half a smoker's."),
        Milestone(1826, "5 years", "Stroke risk can fall to that of a person who never smoked."),
        Milestone(3650, "10 years", "Lung cancer risk is about half that of a continuing smoker."),
    )

    /** Rotating hard-truth facts used by the nudge notifications. */
    val FACTS = listOf(
        "Smoking kills up to half of the people who use it and never quit.",
        "Every cigarette you skip buys back roughly 11 minutes of life.",
        "Tobacco smoke carries around 7,000 chemicals; at least 70 cause cancer.",
        "Smokers lose, on average, about 10 years of life expectancy.",
        "Quitting before 40 wins back around 9 of those 10 years.",
        "Lung cancer is diagnosed in about 9 of 10 cases in smokers — skip today's cigarette and keep changing the odds.",
        "One in two long-term smokers dies of a smoking-related disease.",
        "Cravings peak for about 3 minutes. Breathe through one wave and the day is yours.",
    )

    fun factFor(seed: Long): String = FACTS[(seed / 1000 % FACTS.size).toInt().let { if (it < 0) 0 else it }]

    /** Consecutive logged smoke-free days ending today (or yesterday, grace for an unlogged today). */
    fun streak(entries: List<SmokeFreeEntity>, today: LocalDate): Int {
        val byDate = entries.associateBy { it.date }
        var anchor = today
        if (byDate[iso(anchor)]?.smokeFree != true) {
            val y = today.minusDays(1)
            if (byDate[iso(y)]?.smokeFree != true) return 0
            anchor = y
        }
        var streak = 0
        var cursor = anchor
        while (byDate[iso(cursor)]?.smokeFree == true) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun totalSmokeFreeDays(entries: List<SmokeFreeEntity>): Int = entries.count { it.smokeFree }

    /** Cigarettes not smoked across all logged smoke-free days. */
    fun cigarettesAvoided(entries: List<SmokeFreeEntity>, perDay: Int): Int =
        totalSmokeFreeDays(entries) * perDay.coerceIn(0, 60)

    /** Money not burned, based on cigarettes-per-day and price-per-pack of 20. */
    fun moneySaved(entries: List<SmokeFreeEntity>, perDay: Int, pricePerPack: Float): Float {
        val perCigarette = (pricePerPack.coerceIn(0f, 500f)) / 20f
        return cigarettesAvoided(entries, perDay) * perCigarette
    }

    /** The next timeline milestone still ahead of the streak. */
    fun nextMilestone(streakDays: Int): Milestone =
        TIMELINE.firstOrNull { streakDays < it.days } ?: TIMELINE.last()

    fun iso(date: LocalDate): String = date.toString()
}
