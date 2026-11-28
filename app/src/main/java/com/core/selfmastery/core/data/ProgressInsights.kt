package com.core.selfmastery.core.data

/** One plain-language reading of the week. No scores, no shame. */
data class ProgressInsight(
    val title: String,
    val body: String,
)

/**
 * Pure weekly interpretation shared by the Progress screen and tests. It reads
 * only real counters; it never invents a trend from missing data.
 */
object ProgressInsights {

    fun weekly(
        waterTotals: List<Int>,
        committedDays: Int,
        workouts: Int,
        practiceMinutes: Int,
        focusMinutes: Int = 0,
        focusBlocks: Int = 0,
        tasksCompleted: Int,
        urgesLogged: Int,
        resistedRate: Float,
        topTrigger: String?,
    ): List<ProgressInsight> {
        val insights = mutableListOf<ProgressInsight>()

        val hydratedDays = waterTotals.count { it > 0 }
        val averageWater = if (waterTotals.isEmpty()) 0 else waterTotals.average().toInt()
        insights += when {
            waterTotals.isEmpty() || hydratedDays == 0 -> ProgressInsight(
                "Hydration is the lever",
                "No water was logged this week. One glass after waking is the cheapest win available.",
            )
            hydratedDays >= 5 -> {
                val tenths = (averageWater + 50) / 100
                ProgressInsight(
                    "Hydration held",
                    "You logged water on $hydratedDays of 7 days, averaging ${tenths / 10}.${tenths % 10} L. Keep the bottle in sight.",
                )
            }
            else -> ProgressInsight(
                "Hydration needs a cue",
                "Water appeared on $hydratedDays of 7 days. Pair it with a habit you already do, like meals or work breaks.",
            )
        }

        insights += when {
            committedDays >= 6 -> ProgressInsight(
                "Consistency is compounding",
                "$committedDays of 7 days checked in. This is the kind of week that changes identity, not just a streak.",
            )
            committedDays >= 3 -> ProgressInsight(
                "The middle matters",
                "$committedDays of 7 days checked in. Protect the next two days; they decide the shape of the week.",
            )
            else -> ProgressInsight(
                "Start smaller",
                "$committedDays of 7 days checked in. Choose one non-negotiable action and repeat it tomorrow.",
            )
        }

        val movement = when {
            workouts >= 3 -> "You trained $workouts times this week."
            workouts == 0 -> "No workout logged this week."
            else -> "$workouts workout${if (workouts == 1) "" else "s"} logged this week."
        }
        val mind = if (practiceMinutes > 0) {
            " $practiceMinutes mindful minutes."
        } else {
            " No mindful minutes logged."
        }
        val focus = if (focusMinutes > 0) {
            " $focusMinutes focus minutes across $focusBlocks block${if (focusBlocks == 1) "" else "s"}."
        } else {
            ""
        }
        insights += ProgressInsight("Body and mind", movement + mind + focus)

        if (urgesLogged > 0) {
            val rate = (resistedRate * 100).toInt().coerceIn(0, 100)
            val trigger = topTrigger?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
            insights += ProgressInsight(
                "Urge control",
                if (trigger != null) {
                    "You logged $urgesLogged urges and resisted $rate%. Most common trigger: $trigger."
                } else {
                    "You logged $urgesLogged urges and resisted $rate%."
                },
            )
        } else if (tasksCompleted > 0) {
            insights += ProgressInsight(
                "Promises kept",
                "$tasksCompleted task${if (tasksCompleted == 1) "" else "s"} closed this week. Small finished things beat big intentions.",
            )
        }

        return insights.take(4)
    }
}
