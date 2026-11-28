package com.core.selfmastery

import com.core.selfmastery.core.util.StoicQuotes
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoicQuotesTest {

    @Test
    fun quoteOfTheDayIsDeterministic() {
        val date = LocalDate.of(2026, 1, 15)
        assertEquals(StoicQuotes.forDate(date), StoicQuotes.forDate(date))
    }

    @Test
    fun seasonalPoolsOnlyReturnTheirSeason() {
        listOf("foundation", "forge", "mastery", "sovereignty", "legend").forEach { season ->
            repeat(10) { offset ->
                val quote = StoicQuotes.forSeason(season, LocalDate.of(2026, 1, 1).plusDays(offset.toLong()))
                assertEquals(season, quote.season)
            }
        }
    }

    @Test
    fun everyQuoteHasTextAndAuthor() {
        StoicQuotes.ALL.forEach {
            assertTrue(it.text.isNotBlank())
            assertTrue(it.author.isNotBlank())
        }
    }
}
