package com.core.selfmastery.core.ai

import com.core.selfmastery.core.util.StoicQuotes
import java.time.LocalDateTime

/**
 * THE TINY MODEL — CORE's honest offline conversational brain.
 *
 * Not a large language model and it never pretends to be one: it is a compact
 * on-device generator that composes direct, masculine, data-aware replies from
 * templates, the real AiContext numbers and the stoic corpus. It runs with
 * zero network access, instantly, on a 3 GB phone — which is exactly what the
 * owner asked for when there is no network.
 *
 * Pure Kotlin: no Android imports, fully unit-testable.
 */
object TinyModel {

    fun reply(raw: String, ctx: AiContext, agent: AiAgent = AiAgent.GENERAL): String {
        val input = raw.trim()
        val lower = input.lowercase()
        val now = LocalDateTime.now()
        val partOfDay = partOfDay(now.hour)
        val pick = pickFor(input) // stable variation seed from the message itself

        return when {
            lower == "hi" || lower == "hello" || lower == "hey core" || lower == "yo" ->
                greet(ctx, partOfDay, pick)

            listOf("who are you", "what are you", "are you ai", "are you real", "what model").any { lower.contains(it) } ->
                "I am CORE — the assistant living inside your phone. Right now I am running as the " +
                    "tiny on-device model: zero network, zero cloud, everything happens on this device. " +
                    "Direct answers, real numbers from your data, no theater."

            listOf("thank", "thanks", "appreciate").any { lower.contains(it) } ->
                arrayOf(
                    "Don't thank me — bank it. ${streakLine(ctx)}",
                    "Save the thanks for the version of you that shows up tomorrow. ${streakLine(ctx)}",
                    "Acknowledged. Now ${nextMove(ctx, partOfDay, pick)}.",
                )[pick]

            listOf("what can you do", "help me", "commands", "how do you work").any { lower.contains(it) } ->
                "Talk to me like a man talks to his coach. Say:\n" +
                    "• \u201Clog 500 ml water\u201D\n" +
                    "• \u201Cadd task 20 push-ups\u201D\n" +
                    "• \u201Cremind me to stretch at 7 pm\u201D\n" +
                    "• \u201Cstart focus 25 minutes\u201D\n" +
                    "• \u201Cplay something heavy\u201D\n" +
                    "• \u201Cbrief me\u201D — the plan for the rest of today\n" +
                    "Everything else — questions, advice, thinking out loud — I answer myself, offline."

            listOf("tired", "exhausted", "no energy", "drained").any { lower.contains(it) } ->
                "Tired is data, not identity. ${waterLine(ctx)} ${sleepLine(ctx)} " +
                    "Ten minutes of slow breathing drops the nervous system — do that first, then decide. Decide, don't drift."

            listOf("want to give up", "give up", "quit", "can't do this", "cant do this", "too hard", "relapse", "relapsed").any { lower.contains(it) } ->
                quoteLine(pick) + " You have resisted ${ctx.urgesResistedTotal} urges before this one. " +
                    "One bad hour never costs the war unless you sign the paperwork. What is the smallest next right action?"

            listOf("motivate", "motivation", "inspire", "lazy", "procrastinat").any { lower.contains(it) } ->
                "${quoteLine(pick)} Discipline does not wait for motivation — motion creates it. " +
                    "${streakLine(ctx)} ${nextMove(ctx, partOfDay, pick)}"

            lower.contains("water") || lower.contains("hydrat") ->
                waterLine(ctx) + " Sip now, don't chug later. Small, steady, boring — that is how targets get hit."

            lower.contains("workout") || lower.contains("train") || lower.contains("gym") || lower.contains("exercise") ->
                workoutLine(ctx) + " If you are asking instead of doing — start with the smallest set: " +
                    "one warm round, then decide. Momentum is a decision away."

            lower.contains("sleep") || lower.contains("bed") || lower.contains("insomnia") ->
                sleepLine(ctx) + " Wind down now: lights low, phone charging outside arm's reach, breathe slow. " +
                    "The man who protects his sleep protects everything else."

            lower.contains("streak") || lower.contains("discipline") || lower.contains("check in") ->
                streakLine(ctx) + " Chains are built one link at a time — today is just one link."

            lower.contains("focus") || lower.contains("distract") || lower.contains("phone addict") ->
                "Focus is subtraction. One tab, one task, one timer — say \u201Cstart focus 25 minutes\u201D and I will hold the door shut. " +
                    "This week you banked ${ctx.focusMinutesThisWeek} focus minutes."

            lower.contains("time") || lower.contains("what day") || lower.contains("what date") ->
                "It is ${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')} " +
                    "on a ${now.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} — $partOfDay. " +
                    "${nextMove(ctx, partOfDay, pick)}"

            lower.contains("sad") || lower.contains("down") || lower.contains("stress") || lower.contains("anxious") || lower.contains("angry") ->
                "Feel it fully — then put it to work. ${quoteLine(pick)} " +
                    "Breathing first: ${ctx.meditationMinutesThisWeek} minutes of breathwork this week so far. Add five now and the pressure valve opens."

            lower.contains("good") || lower.contains("great") || lower.contains("strong") || lower.contains("done") ->
                "Good. Log it and protect the streak — ${ctx.streakDays} days and counting. ${nextMove(ctx, partOfDay, pick)}"

            else -> {
                // Reflective default: acknowledge, ground in real data, move forward.
                "Here is my honest on-device take: I do not have a cloud brain right now, so I will not invent one. " +
                    "${streakLine(ctx)} ${waterLine(ctx)} ${nextMove(ctx, partOfDay, pick)} " +
                    "Give me an action (\u201Clog\u2026\u201D, \u201Cadd task\u2026\u201D, \u201Cremind me\u2026\u201D) and I execute it exactly."
            }
        }
    }

    // ------------------------------------------------------------------
    // Data lines — always real numbers, never invented
    // ------------------------------------------------------------------

    private fun streakLine(ctx: AiContext): String =
        "Streak: ${ctx.streakDays} days (best ${ctx.bestStreak})."

    private fun waterLine(ctx: AiContext): String =
        if (ctx.waterMlToday >= ctx.waterTargetMl) {
            "Hydration is banked: ${ctx.waterMlToday} ml today. Solid."
        } else {
            "Water: ${ctx.waterMlToday} of ${ctx.waterTargetMl} ml (${ctx.waterPct}%) — ${ctx.waterTargetMl - ctx.waterMlToday} ml to go."
        }

    private fun sleepLine(ctx: AiContext): String =
        "Bedtime target is ${AiText.minuteToLabel(ctx.bedtimeMin)}."

    private fun workoutLine(ctx: AiContext): String =
        if (ctx.lastWorkoutName != null) {
            "You have logged ${ctx.workoutCountTotal} workouts — last one: ${ctx.lastWorkoutName}."
        } else {
            "No workouts logged yet. The first entry is the hardest one."
        }

    private fun quoteLine(seed: Int): String {
        val all = StoicQuotes.ALL
        if (all.isEmpty()) return "No excuses; just the work."
        val q = all[((seed % all.size) + all.size) % all.size]
        return "\u201C${q.text}\u201D — ${q.author}"
    }

    private fun nextMove(ctx: AiContext, partOfDay: String, seed: Int): String = when (partOfDay) {
        "morning" ->
            if (ctx.checkedInToday) "Checked in already — attack the first task now."
            else "Start with the check-in, then the hardest task while the mind is fresh."
        "afternoon" ->
            if (ctx.waterPct < 50) "Afternoon slump — water first, then a short walk before the next block."
            else "Afternoon slump — one more block before you eat."
        "evening" ->
            if (ctx.activeTaskCount > 0) "Evening: close the loop — $ctx.activeTaskCount open task(s). Finish one."
            else "Evening: train or move, then wind down on time."
        else -> when (seed % 3) {
            0 -> "Next move: ${if (ctx.activeTaskCount > 0) "one task from your list." else "write tomorrow's one big task."}"
            1 -> "Next move: move your body, even for ten minutes."
            else -> "Next move: log today's numbers so tomorrow's you has data."
        }
    }

    private fun greet(ctx: AiContext, partOfDay: String, seed: Int): String = when (seed % 3) {
        0 -> "Good $partOfDay, ${ctx.name}. ${streakLine(ctx)}"
        1 -> "${ctx.name}. Present and accounted for. ${nextMove(ctx, partOfDay, seed)}"
        else -> "CORE online. ${ctx.name}, ${nextMove(ctx, partOfDay, seed)}"
    }

    private fun partOfDay(hour: Int): String = when (hour) {
        in 0..4 -> "middle of the night"
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "late evening"
    }

    /** Stable per-message variation seed so the same question never loops identical answers. */
    private fun pickFor(input: String): Int {
        var h = 7
        for (c in input) h = h * 31 + c.code
        return (h and 0x7FFFFFFF)
    }
}
