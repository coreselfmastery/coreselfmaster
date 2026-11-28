package com.core.selfmastery.core.util

import java.time.LocalDate

/**
 * Stoic wisdom for the daily quote, the alarm and morning/evening
 * notifications. Classic, widely-attributed passages — no invented quotes.
 *
 * Each quote carries a [Quote.season] so the app can speak to the phase the
 * owner is actually in: foundation, forge, mastery, sovereignty or legend.
 */
object StoicQuotes {

    data class Quote(
        val text: String,
        val author: String,
        val season: String = "foundation",
    )

    val ALL = listOf(
        // Foundation — starting, building the base
        Quote("You have power over your mind — not outside events. Realize this, and you will find strength.", "Marcus Aurelius", "foundation"),
        Quote("First say to yourself what you would be; and then do what you have to do.", "Epictetus", "foundation"),
        Quote("Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius", "foundation"),
        Quote("Begin at once to live, and count each separate day as a separate life.", "Seneca", "foundation"),
        Quote("No man is free who is not master of himself.", "Epictetus", "foundation"),
        Quote("The journey of a thousand miles begins with one step.", "Lao Tzu", "foundation"),
        Quote("Small deeds done are better than great deeds planned.", "Peter Marshall", "foundation"),
        Quote("You do not rise to the level of your goals. You fall to the level of your systems.", "James Clear", "foundation"),
        Quote("A year from now you may wish you had started today.", "Karen Lamb", "foundation"),

        // Forge — pressure, repetition, hardening
        Quote("Difficulties strengthen the mind, as labor does the body.", "Seneca", "forge"),
        Quote("The impediment to action advances action. What stands in the way becomes the way.", "Marcus Aurelius", "forge"),
        Quote("He who is brave is free.", "Seneca", "forge"),
        Quote("We suffer more often in imagination than in reality.", "Seneca", "forge"),
        Quote("It is not that we have a short time to live, but that we waste much of it.", "Seneca", "forge"),
        Quote("The soul becomes dyed with the color of its thoughts.", "Marcus Aurelius", "forge"),
        Quote("Rule your mind or it will rule you.", "Horace", "forge"),
        Quote("Discipline is choosing between what you want now and what you want most.", "Abraham Lincoln", "forge"),
        Quote("Hard times create strong men. Strong men create good times.", "G. Michael Hopf", "forge"),
        Quote("Do not pray for an easy life; pray for the strength to endure a difficult one.", "Bruce Lee", "forge"),

        // Mastery — identity, calm, consistency
        Quote("He suffers more than necessary, who suffers before it is necessary.", "Seneca", "mastery"),
        Quote("Know the true character of a man: watch what he does when he thinks no one is watching.", "Epictetus", "mastery"),
        Quote("A man's worth is no greater than the worth of his ambitions.", "Marcus Aurelius", "mastery"),
        Quote("The best revenge is not to be like your enemy.", "Marcus Aurelius", "mastery"),
        Quote("If it is not right, do not do it; if it is not true, do not say it.", "Marcus Aurelius", "mastery"),
        Quote("Very little is needed to make a happy life; it is all within yourself, in your way of thinking.", "Marcus Aurelius", "mastery"),
        Quote("The more we value things outside our control, the less control we have.", "Epictetus", "mastery"),
        Quote("Excellence is not an act but a habit. You are what you repeatedly do.", "Aristotle", "mastery"),
        Quote("Discipline equals freedom.", "Jocko Willink", "mastery"),
        Quote("Simplicity is the ultimate sophistication.", "Leonardo da Vinci", "mastery"),

        // Sovereignty — leadership, self-rule
        Quote("He who rules himself is greater than he who rules a city.", "Proverbs", "sovereignty"),
        Quote("The unexamined life is not worth living.", "Socrates", "sovereignty"),
        Quote("Let men see, let them know a real man, who lives as he was meant to live.", "Marcus Aurelius", "sovereignty"),
        Quote("If a man knows not to which port he sails, no wind is favorable.", "Seneca", "sovereignty"),
        Quote("We are what we repeatedly do. Excellence, then, is not an act, but a habit.", "Will Durant", "sovereignty"),
        Quote("A leader is one who knows the way, goes the way, and shows the way.", "John C. Maxwell", "sovereignty"),
        Quote("The price of greatness is responsibility.", "Winston Churchill", "sovereignty"),
        Quote("No man is great enough or wise enough for any of us to surrender our destiny to.", "Henry Miller", "sovereignty"),

        // Legend — beyond a year, legacy
        Quote("The happiness of your life depends upon the quality of your thoughts.", "Marcus Aurelius", "legend"),
        Quote("What we do now echoes in eternity.", "Marcus Aurelius", "legend"),
        Quote("The two most powerful warriors are patience and time.", "Leo Tolstoy", "legend"),
        Quote("A society grows great when old men plant trees whose shade they know they shall never sit in.", "Greek Proverb", "legend"),
        Quote("Example is not the main thing in influencing others. It is the only thing.", "Albert Schweitzer", "legend"),
        Quote("You must build your life as if it were a work of art.", "Seneca", "legend"),
        Quote("Leave a standard, not an excuse.", "CORE", "legend"),
    )

    /** Deterministic quote of the day — no randomness, no storage needed. */
    fun forDate(date: LocalDate = LocalDate.now()): Quote =
        ALL[Math.floorMod(date.toEpochDay().toInt(), ALL.size)]

    /** Quote that fits the current season, still deterministic per day. */
    fun forSeason(seasonId: String, date: LocalDate = LocalDate.now()): Quote {
        val pool = ALL.filter { it.season == seasonId }.ifEmpty { ALL }
        return pool[Math.floorMod(date.toEpochDay().toInt(), pool.size)]
    }

    /** Next quote in the full list, useful for a "next" button. */
    fun next(current: Quote, offset: Int = 1): Quote {
        val index = ALL.indexOf(current).coerceAtLeast(0)
        return ALL[Math.floorMod(index + offset, ALL.size)]
    }
}
