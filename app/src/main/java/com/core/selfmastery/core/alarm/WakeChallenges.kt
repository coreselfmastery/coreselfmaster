package com.core.selfmastery.core.alarm

import com.core.selfmastery.core.database.entity.AlarmChallenge
import kotlin.random.Random

/**
 * A wake-up challenge is deliberately pure data: the UI decides how long to
 * reveal it and how to collect the answer. Keeping generation here makes the
 * difficulty rules testable without an Activity.
 */
data class WakeChallenge(
    val prompt: String,
    val answer: String,
    /** When set, show this for [revealSeconds] before asking for [prompt]. */
    val reveal: String? = null,
    val revealSeconds: Int = 0,
)

object WakeChallenges {

    fun generate(
        kind: String,
        level: Int,
        random: Random = Random.Default,
    ): WakeChallenge = when (kind) {
        AlarmChallenge.MATH -> math(level, random)
        AlarmChallenge.PHRASE -> phrase(random)
        AlarmChallenge.SEQUENCE -> sequence(level, random)
        else -> WakeChallenge("", "")
    }

    fun matches(expected: String, typed: String): Boolean =
        normalize(expected) == normalize(typed) && normalize(expected).isNotEmpty()

    private fun math(level: Int, random: Random): WakeChallenge {
        val bound = when {
            level >= 3 -> 99
            level == 2 -> 49
            else -> 19
        }
        val a = random.nextInt(bound) + 1
        val b = random.nextInt(bound) + 1
        return when {
            level >= 3 && random.nextBoolean() -> WakeChallenge("$a × $b", (a * b).toString())
            level >= 2 && random.nextBoolean() -> WakeChallenge("$a + $b", (a + b).toString())
            else -> WakeChallenge("${a + b} − $b", a.toString())
        }
    }

    private fun phrase(random: Random): WakeChallenge {
        val phrases = listOf("I am awake", "discipline", "own the day", "no excuses", "rise now")
        val phrase = phrases[random.nextInt(phrases.size)]
        return WakeChallenge("Type: \"$phrase\"", phrase)
    }

    private fun sequence(level: Int, random: Random): WakeChallenge {
        val length = when {
            level >= 3 -> 6
            level == 2 -> 5
            else -> 4
        }
        val sequence = (0 until length).joinToString(" ") { (random.nextInt(9) + 1).toString() }
        return WakeChallenge(
            prompt = "Type the sequence you saw",
            answer = sequence.filter { it.isDigit() },
            reveal = sequence,
            revealSeconds = 5,
        )
    }

    private fun normalize(value: String): String =
        value.filter { it.isLetterOrDigit() }.lowercase()
}
