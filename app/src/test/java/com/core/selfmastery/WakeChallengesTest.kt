package com.core.selfmastery

import com.core.selfmastery.core.alarm.WakeChallenges
import com.core.selfmastery.core.database.entity.AlarmChallenge
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeChallengesTest {

    @Test
    fun `math challenge has a checkable answer`() {
        repeat(30) { seed ->
            val challenge = WakeChallenges.generate(AlarmChallenge.MATH, 2, Random(seed))
            assertTrue(challenge.prompt.isNotBlank())
            assertTrue(WakeChallenges.matches(challenge.answer, challenge.answer))
            assertFalse(WakeChallenges.matches(challenge.answer, "definitely-wrong"))
        }
    }

    @Test
    fun `phrase ignores case and spaces`() {
        val challenge = WakeChallenges.generate(AlarmChallenge.PHRASE, 1, Random(3))
        assertTrue(WakeChallenges.matches(challenge.answer, challenge.answer.uppercase()))
        assertTrue(WakeChallenges.matches(challenge.answer, "  ${challenge.answer}  "))
    }

    @Test
    fun `sequence length follows difficulty`() {
        assertEquals(4, WakeChallenges.generate(AlarmChallenge.SEQUENCE, 1, Random(1)).answer.length)
        assertEquals(5, WakeChallenges.generate(AlarmChallenge.SEQUENCE, 2, Random(1)).answer.length)
        assertEquals(6, WakeChallenges.generate(AlarmChallenge.SEQUENCE, 3, Random(1)).answer.length)
    }

    @Test
    fun `sequence is revealed first and accepts spaced digits`() {
        val challenge = WakeChallenges.generate(AlarmChallenge.SEQUENCE, 1, Random(9))
        assertNotNull(challenge.reveal)
        assertTrue(challenge.revealSeconds > 0)
        val spaced = challenge.answer.toList().joinToString(" ")
        assertTrue(WakeChallenges.matches(challenge.answer, spaced))
    }

    @Test
    fun `none produces no challenge`() {
        val challenge = WakeChallenges.generate(AlarmChallenge.NONE, 1, Random(1))
        assertTrue(challenge.answer.isBlank())
        assertFalse(WakeChallenges.matches(challenge.answer, ""))
    }
}
