package com.core.selfmastery

import com.core.selfmastery.core.data.JournalPrompts
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPromptsTest {

    @Test
    fun sameDayGetsSamePrompt() {
        val date = LocalDate.of(2026, 11, 28)
        assertEquals(JournalPrompts.forDate(date), JournalPrompts.forDate(date))
    }

    @Test
    fun consecutiveDaysRotatePrompts() {
        val first = JournalPrompts.forDate(LocalDate.of(2026, 11, 28))
        val second = JournalPrompts.forDate(LocalDate.of(2026, 11, 29))
        assertNotEquals(first, second)
    }

    @Test
    fun promptsAreUsableOfflineText() {
        val prompt = JournalPrompts.forDate(LocalDate.of(2026, 1, 1))
        assertTrue(prompt.title.isNotBlank())
        assertTrue(prompt.question.endsWith("?"))
    }
}
