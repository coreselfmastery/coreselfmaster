package com.core.selfmastery.core.data

import java.time.LocalDate

data class JournalPrompt(
    val title: String,
    val question: String,
)

/**
 * A small deterministic prompt rotation: the same day always offers the same
 * question, and every question works offline. No remote content, no account.
 */
object JournalPrompts {

    private val prompts = listOf(
        JournalPrompt(
            "The honest mirror",
            "What did I avoid today, and what was the avoidance protecting?",
        ),
        JournalPrompt(
            "Kept promises",
            "Where did I keep my word today, even when it was inconvenient?",
        ),
        JournalPrompt(
            "Tomorrow's thanks",
            "What would tomorrow's version of me thank me for doing tonight?",
        ),
        JournalPrompt(
            "The urge underneath",
            "What urge showed up today, and what did it actually want?",
        ),
        JournalPrompt(
            "Within my control",
            "What is one thing I can control tomorrow, no matter how the day goes?",
        ),
        JournalPrompt(
            "Who I showed up for",
            "Who did I show up for today, and how did it feel?",
        ),
        JournalPrompt(
            "The lesson",
            "What did the last 24 hours teach me about myself?",
        ),
        JournalPrompt(
            "Energy audit",
            "What gave me energy today, and what quietly drained it?",
        ),
    )

    fun forDate(date: LocalDate = LocalDate.now()): JournalPrompt {
        val index = Math.floorMod(date.toEpochDay(), prompts.size.toLong()).toInt()
        return prompts[index]
    }
}
