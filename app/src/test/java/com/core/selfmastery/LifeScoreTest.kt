package com.core.selfmastery

import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.life.StepState
import com.core.selfmastery.feature.life.LifeUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeScoreTest {

    @Test
    fun `empty day scores zero`() {
        assertEquals(0f, LifeUi().score, 0.0001f)
    }

    @Test
    fun `a complete day reaches full score`() {
        val now = System.currentTimeMillis()
        val ui = LifeUi(
            waterTodayMl = 2500,
            waterTargetMl = 2500,
            breathingTodayMin = 10,
            mealsToday = listOf(MealEntry(timestamp = now, mealType = "LUNCH", description = "Dal")),
            photos = listOf(ProgressPhotoEntity(timestamp = now, filePath = "/tmp/a.jpg")),
            routinesToday = setOf("a", "b", "c", "d", "e"),
            settings = AppSettings(breathingTargetMin = 5, stepsGoal = 8000, waterTargetMl = 2500),
            steps = StepState(steps = 8000, available = true, granted = true),
        )
        assertEquals(1f, ui.score, 0.0001f)
    }

    @Test
    fun `progress values clamp instead of overflowing`() {
        val ui = LifeUi(
            waterTodayMl = 9000,
            waterTargetMl = 2000,
            breathingTodayMin = 60,
            settings = AppSettings(breathingTargetMin = 5, stepsGoal = 1000),
            steps = StepState(steps = 9000, available = true, granted = true),
        )
        assertEquals(1f, ui.waterProgress, 0.0001f)
        assertEquals(1f, ui.stepProgress, 0.0001f)
        assertEquals(1f, ui.breathingProgress, 0.0001f)
        assertTrue(ui.score <= 1f)
    }
}
