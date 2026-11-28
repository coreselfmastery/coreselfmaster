package com.core.selfmastery

import com.core.selfmastery.core.ai.AiIntent
import com.core.selfmastery.core.ai.IntentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentParserTest {

    // --- water ------------------------------------------------------------

    @Test
    fun `logs water with explicit ml`() {
        val intent = IntentParser.parse("log 500 ml water")
        assertTrue(intent is AiIntent.LogWater)
        assertEquals(500, (intent as AiIntent.LogWater).ml)
    }

    @Test
    fun `logs water default glass`() {
        val intent = IntentParser.parse("I drank a glass of water")
        assertTrue(intent is AiIntent.LogWater)
        assertEquals(250, (intent as AiIntent.LogWater).ml)
    }

    @Test
    fun `logs water by liters`() {
        val intent = IntentParser.parse("drank 1.5 liters of water")
        assertTrue(intent is AiIntent.LogWater)
        assertEquals(1500, (intent as AiIntent.LogWater).ml)
    }

    // --- meals ------------------------------------------------------------

    @Test
    fun `logs meal with calories`() {
        val intent = IntentParser.parse("I ate chicken and rice, 650 kcal")
        assertTrue(intent is AiIntent.LogMeal)
        val meal = intent as AiIntent.LogMeal
        assertEquals(650, meal.calories)
        assertTrue(meal.description.contains("Chicken"))
    }

    // --- tasks and reminders -----------------------------------------------

    @Test
    fun `creates a task`() {
        val intent = IntentParser.parse("add task write 500 words")
        assertTrue(intent is AiIntent.AddTask)
        assertEquals("Write 500 words", (intent as AiIntent.AddTask).title)
    }

    @Test
    fun `reminder with clock time`() {
        val intent = IntentParser.parse("remind me to stretch at 9 pm")
        assertTrue(intent is AiIntent.AddReminder)
        val reminder = intent as AiIntent.AddReminder
        assertEquals(21 * 60, reminder.minuteOfDay)
        assertEquals("stretch", reminder.label.lowercase().trim())
    }

    @Test
    fun `reminder with hh mm time`() {
        val intent = IntentParser.parse("remind me to take vitamins at 7:30")
        val reminder = intent as AiIntent.AddReminder
        assertEquals(7 * 60 + 30, reminder.minuteOfDay)
    }

    @Test
    fun `reminder without time falls back to task`() {
        val intent = IntentParser.parse("remind me to call the bank")
        assertTrue(intent is AiIntent.AddTask)
    }

    // --- focus --------------------------------------------------------------

    @Test
    fun `starts focus with minutes`() {
        val intent = IntentParser.parse("start a 45 minute focus session")
        assertTrue(intent is AiIntent.StartFocus)
        assertEquals(45, (intent as AiIntent.StartFocus).minutes)
    }

    @Test
    fun `focus defaults to null minutes`() {
        val intent = IntentParser.parse("start focus")
        assertTrue(intent is AiIntent.StartFocus)
        assertNull((intent as AiIntent.StartFocus).minutes)
    }

    // --- navigation ------------------------------------------------------------

    @Test
    fun `opens a screen by keyword`() {
        val intent = IntentParser.parse("open my tasks")
        assertTrue(intent is AiIntent.OpenScreen)
        assertEquals("tasks", (intent as AiIntent.OpenScreen).route)
    }

    @Test
    fun `opens workout`() {
        val intent = IntentParser.parse("let's do a workout")
        assertTrue(intent is AiIntent.OpenScreen || intent is AiIntent.WorkoutSuggestion)
    }

    // --- info ------------------------------------------------------------------

    @Test
    fun `briefing variants`() {
        assertTrue(IntentParser.parse("plan my day") is AiIntent.DailyBriefing)
        assertTrue(IntentParser.parse("morning briefing") is AiIntent.DailyBriefing)
    }

    @Test
    fun `progress variants`() {
        assertTrue(IntentParser.parse("how am I doing?") is AiIntent.ProgressReport)
        assertTrue(IntentParser.parse("show my stats") is AiIntent.ProgressReport)
    }

    @Test
    fun `counsel variants`() {
        assertTrue(IntentParser.parse("I need motivation") is AiIntent.Counsel)
        assertTrue(IntentParser.parse("I'm tired and want to give up") is AiIntent.Counsel)
    }

    // --- parser utilities ---------------------------------------------------

    @Test
    fun `extract time of day formats`() {
        assertEquals(10 * 60 + 30, IntentParser.extractTimeOfDay("at 10:30"))
        assertEquals(22 * 60, IntentParser.extractTimeOfDay("10pm"))
        assertEquals(0, IntentParser.extractTimeOfDay("12 am"))
        assertEquals(15 * 60, IntentParser.extractTimeOfDay("at 3 pm"))
        assertNull(IntentParser.extractTimeOfDay("no time here"))
    }

    @Test
    fun `unknown stays unknown`() {
        assertTrue(IntentParser.parse("the weather on mars") is AiIntent.Unknown)
    }

    @Test
    fun `empty input is unknown`() {
        assertTrue(IntentParser.parse("   ") is AiIntent.Unknown)
    }
}
