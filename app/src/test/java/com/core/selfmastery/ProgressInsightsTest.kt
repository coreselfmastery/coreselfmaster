package com.core.selfmastery

import com.core.selfmastery.core.data.ProgressInsights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressInsightsTest {

    private fun week(
        water: List<Int> = listOf(2000, 2100, 1900, 2200, 1800, 2000, 2000),
        committed: Int = 5,
        workouts: Int = 3,
        practice: Int = 40,
        focus: Int = 0,
        focusBlocks: Int = 0,
        tasks: Int = 4,
        urges: Int = 0,
        resisted: Float = 0f,
        trigger: String? = null,
    ) = ProgressInsights.weekly(
        waterTotals = water,
        committedDays = committed,
        workouts = workouts,
        practiceMinutes = practice,
        focusMinutes = focus,
        focusBlocks = focusBlocks,
        tasksCompleted = tasks,
        urgesLogged = urges,
        resistedRate = resisted,
        topTrigger = trigger,
    )

    @Test
    fun `empty hydration points to the smallest win`() {
        val insights = week(water = emptyList(), committed = 0, workouts = 0, practice = 0, tasks = 0)
        assertEquals("Hydration is the lever", insights.first().title)
    }

    @Test
    fun `strong week names consistency without inventing data`() {
        val insights = week(committed = 7)
        assertTrue(insights.any { it.title == "Consistency is compounding" })
        assertTrue(insights.any { it.body.contains("averaging 2.0 L") })
    }

    @Test
    fun `urge insight includes trigger and resisted rate`() {
        val insights = week(urges = 6, resisted = 0.66f, trigger = "stress")
        val urge = insights.firstOrNull { it.title == "Urge control" }
        assertTrue(urge != null)
        assertTrue(urge!!.body.contains("66%"))
        assertTrue(urge.body.contains("Stress"))
    }

    @Test
    fun `focus appears inside body and mind when present`() {
        val insights = week(focus = 120, focusBlocks = 4)
        val body = insights.firstOrNull { it.title == "Body and mind" }
        assertTrue(body != null)
        assertTrue(body!!.body.contains("120 focus minutes across 4 blocks"))
    }

    @Test
    fun `insight list stays short even with every signal present`() {
        val insights = week(urges = 2, resisted = 0.5f, trigger = "boredom")
        assertTrue(insights.size in 1..4)
    }
}
