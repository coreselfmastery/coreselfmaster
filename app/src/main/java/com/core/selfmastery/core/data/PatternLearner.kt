package com.core.selfmastery.core.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
/**
 * THE PATTERN LEARNER — the owner asked for an app that learns his daily
 * patterns. This engine turns raw history (epoch timestamps of workouts,
 * water logs, check-ins and focus sessions) into plain-language patterns,
 * and those patterns feed the time-aware AI prompt and the Analytics screen.
 *
 * Pure Kotlin: fully unit-testable; no Android imports.
 */
data class PatternInput(
    val workoutAt: List<Long> = emptyList(),
    val waterAt: List<Long> = emptyList(),
    val checkInAt: List<Long> = emptyList(),
    val focusAt: List<Long> = emptyList(),
    val stepCounts: Map<String, Int> = emptyMap(), // ISO date -> steps
    val now: Instant = Instant.now(),
    val zone: ZoneId = ZoneId.systemDefault(),
)

data class PatternInsight(val title: String, val detail: String, val kind: Kind) {
    enum class Kind { TRAINING, HYDRATION, RHYTHM, DISCIPLINE, MOVEMENT }
}

object PatternLearner {

    /** Epoch millis -> local hour. */
    private fun hourOf(millis: Long, zone: ZoneId): Int =
        Instant.ofEpochMilli(millis).atZone(zone).hour

    /** Epoch millis -> local minute of day. */
    private fun minuteOfDayOf(millis: Long, zone: ZoneId): Int =
        Instant.ofEpochMilli(millis).atZone(zone).run { hour * 60 + minute }

    /** Learns at most 5 high-confidence patterns; fewer when the history is thin. */
    fun learn(input: PatternInput): List<PatternInsight> {
        val out = mutableListOf<PatternInsight>()

        // 1. Preferred training window (needs >= 4 workouts).
        val hours = input.workoutAt.map { hourOf(it, input.zone) }
        if (hours.size >= 4) {
            val band = bandOf(hours)
            out += PatternInsight(
                "You train best ${band.label}",
                "${band.count} of ${hours.size} workouts landed there — protect that window; it is already yours.",
                PatternInsight.Kind.TRAINING,
            )
        }

        // 2. Morning hydration share (needs >= 6 water logs).
        if (input.waterAt.size >= 6) {
            val morning = input.waterAt.count { hourOf(it, input.zone) < 13 }
            val pct = morning * 100 / input.waterAt.size
            if (pct >= 60) {
                out += PatternInsight(
                    "Morning-dominant drinker",
                    "$pct% of your water lands before 1 pm. Front-load a big glass at wake-up and evenings never catch you out.",
                    PatternInsight.Kind.HYDRATION,
                )
            } else if (pct <= 35) {
                out += PatternInsight(
                    "Late-day drinker",
                    "Only $pct% of your water lands before 1 pm — you are running dry through your most alert hours. Fix it with a full bottle at breakfast.",
                    PatternInsight.Kind.HYDRATION,
                )
            }
        }

        // 3. Check-in rhythm consistency (needs >= 5 check-ins).
        if (input.checkInAt.size >= 5) {
            val mins = input.checkInAt.map { minuteOfDayOf(it, input.zone) }
            val mean = mins.map { it.toDouble() }.average()
            val spread = kotlin.math.sqrt(mins.sumOf { (it - mean) * (it - mean) } / mins.size)
            if (spread <= 45) {
                out += PatternInsight(
                    "Clockwork check-ins",
                    "You check in within ±${spread.toInt()} minutes of ${label(mins.sum() / mins.size)} — that consistency is the spine of the streak.",
                    PatternInsight.Kind.RHYTHM,
                )
            }
        }

        // 4. Focus habit depth (needs >= 4 sessions).
        if (input.focusAt.size >= 4) {
            val evening = input.focusAt.count { hourOf(it, input.zone) >= 18 }
            if (evening * 100 / input.focusAt.size >= 60) {
                out += PatternInsight(
                    "Night-worker",
                    "Most of your deep focus lands after 6 pm. Fine — but guard the last hour before bed so recovery does not pay for it.",
                    PatternInsight.Kind.RHYTHM,
                )
            } else {
                out += PatternInsight(
                    "Deep work logged",
                    "${input.focusAt.size} focus sessions on record. Depth is compounding — keep stacking.",
                    PatternInsight.Kind.RHYTHM,
                )
            }
        }

        // 5. Best movement weekday (needs >= 3 distinct days of steps).
        if (input.stepCounts.size >= 3) {
            val best = input.stepCounts.maxByOrNull { it.value }
            if (best != null && best.value > 0) {
                val dayName = runCatching {
                    LocalDate.parse(best.key).dayOfWeek.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                }.getOrDefault("your best day")
                out += PatternInsight(
                    "${dayName} is your strongest day",
                    "${best.value} steps — proof the machine works. Aim to repeat it weekly.",
                    PatternInsight.Kind.MOVEMENT,
                )
            }
        }

        return out
    }

    private data class Band(val label: String, val count: Int)

    private fun bandOf(hours: List<Int>): Band {
        val morning = hours.count { it in 5..11 }
        val noon = hours.count { it in 12..16 }
        val evening = hours.count { it in 17..21 }
        val night = hours.count { it >= 22 || it < 5 }
        return listOf(
            "in the morning (5–11)" to morning,
            "around midday (12–16)" to noon,
            "in the evening (17–21)" to evening,
            "at night (22–5)" to night,
        ).maxByOrNull { it.second }!!.let { Band(it.first, it.second) }
    }

    private fun label(minuteOfDay: Int): String = "%d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)
}
