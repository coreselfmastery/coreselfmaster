package com.core.selfmastery.core.util

import java.time.LocalDate

/**
 * Stoic wisdom for the daily quote card. Classic, widely-attributed passages
 * from Marcus Aurelius, Seneca and Epictetus — a fit for a men's discipline app.
 */
object StoicQuotes {

    data class Quote(val text: String, val author: String)

    val ALL = listOf(
        Quote("You have power over your mind — not outside events. Realize this, and you will find strength.", "Marcus Aurelius"),
        Quote("No man is free who is not master of himself.", "Epictetus"),
        Quote("We suffer more often in imagination than in reality.", "Seneca"),
        Quote("Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius"),
        Quote("First say to yourself what you would be; and then do what you have to do.", "Epictetus"),
        Quote("He who is brave is free.", "Seneca"),
        Quote("Difficulties strengthen the mind, as labor does the body.", "Seneca"),
        Quote("The soul becomes dyed with the color of its thoughts.", "Marcus Aurelius"),
        Quote("Rule your mind or it will rule you.", "Horace"),
        Quote("He suffers more than necessary, who suffers before it is necessary.", "Seneca"),
        Quote("Know the true character of a man: watch what he does when he thinks no one is watching.", "Epictetus"),
        Quote("The impediment to action advances action. What stands in the way becomes the way.", "Marcus Aurelius"),
        Quote("A man's worth is no greater than the worth of his ambitions.", "Marcus Aurelius"),
        Quote("Begin at once to live, and count each separate day as a separate life.", "Seneca"),
    )

    /** Deterministic quote of the day — no randomness, no storage needed. */
    fun forDate(date: LocalDate = LocalDate.now()): Quote =
        ALL[Math.floorMod(date.toEpochDay().toInt(), ALL.size)]
}
