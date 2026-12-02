package com.core.selfmastery.core.ai

import com.core.selfmastery.core.util.StoicQuotes
import java.time.LocalDateTime
import java.time.LocalDate

/**
 * CORE AI — the honest assistant.
 *
 * This is a deterministic, on-device, rule-based engine. It does NOT pretend
 * to be a large language model and never fabricates actions: every intent it
 * recognizes is executed through the app's real repositories, verified, and
 * written to the `ai_actions` history table. When it cannot do something, it
 * says so plainly.
 *
 * The intent parser is pure (no Android, no I/O) so it stays unit-testable.
 */

// ---------------------------------------------------------------------------
// Intents
// ---------------------------------------------------------------------------

sealed interface AiIntent {
    data class AddTask(val title: String, val priority: Int) : AiIntent
    data class AddReminder(val label: String, val minuteOfDay: Int, val daysMask: Int) : AiIntent
    data class LogWater(val ml: Int) : AiIntent
    data class LogMeal(val description: String, val calories: Int?) : AiIntent
    data class StartFocus(val minutes: Int?) : AiIntent
    data class JournalNote(val text: String) : AiIntent
    object CheckIn : AiIntent
    data class OpenScreen(val route: String, val label: String) : AiIntent
    data class PlayMusic(val query: String?) : AiIntent
    object DailyBriefing : AiIntent
    object WhatNow : AiIntent
    object WaterStatus : AiIntent
    object ProgressReport : AiIntent
    data class WorkoutSuggestion(val keyword: String?) : AiIntent
    object Counsel : AiIntent
    object Help : AiIntent
    object Unknown : AiIntent
}

// ---------------------------------------------------------------------------
// Parser (pure)
// ---------------------------------------------------------------------------

object IntentParser {

    /** Every-day bit mask for daily reminders (matches WeekDays.EVERY_DAY). */
    const val EVERY_DAY_MASK = 127

    fun parse(raw: String): AiIntent {
        val input = raw.trim()
        val lower = input.lowercase()

        if (input.isEmpty()) return AiIntent.Unknown

        // --- help ---------------------------------------------------------
        if (lower == "help" || lower.contains("what can you do")) return AiIntent.Help

        // --- briefing / day plan ------------------------------------------
        if (listOf("briefing", "brief me", "plan my day", "plan the day", "how does today look",
                "what should i do today", "start my day", "morning briefing").any { lower.contains(it) }
        ) return AiIntent.DailyBriefing

        // --- progress -----------------------------------------------------
        if (listOf("my progress", "how am i doing", "progress report", "show my stats",
                "my stats", "how's my streak", "hows my streak", "my streak").any { lower.contains(it) }
        ) return AiIntent.ProgressReport

        // --- status queries (checked BEFORE log verbs so questions are
        //     never mistaken for logging actions) -------------------------
        if (lower.contains("how much water") ||
            (lower.contains("water") && (lower.contains("have i") || lower.contains("did i")))
        ) return AiIntent.WaterStatus

        if (listOf("what should i do now", "what now", "what's next", "whats next",
                "next activity", "am i behind", "behind schedule").any { lower.contains(it) }
        ) return AiIntent.WhatNow

        // --- water --------------------------------------------------------
        if (lower.contains("water") && logVerbs(lower)) {
            return AiIntent.LogWater(extractMl(lower) ?: 250)
        }

        // --- meal ---------------------------------------------------------
        val mealKeywords = listOf("meal", "food", "i ate", "breakfast", "lunch", "dinner", "snack")
        if (mealKeywords.any { lower.contains(it) } && logVerbs(lower)) {
            val kcal = extractCalories(lower)
            return AiIntent.LogMeal(cleanMealDescription(input), kcal)
        }

        // --- focus --------------------------------------------------------
        if ((lower.contains("focus") || lower.contains("deep work") || lower.contains("pomodoro")) &&
            startVerbs(lower)
        ) {
            return AiIntent.StartFocus(extractMinutes(lower))
        }

        // --- check-in -----------------------------------------------------
        if (lower.contains("check in") || lower.contains("checkin") || lower.contains("check-in")) {
            return AiIntent.CheckIn
        }

        // --- journal ------------------------------------------------------
        if ((lower.startsWith("journal") || lower.startsWith("dear journal") || lower.startsWith("write")) &&
            input.length > 6
        ) {
            val note = input.removePrefix("journal").removePrefix("dear journal")
                .removePrefix("write").trim(' ', ':', '-', ',')
            if (note.isNotBlank()) return AiIntent.JournalNote(note)
        }

        // --- reminders / tasks (order matters: "remind me" first) ----------
        if (lower.startsWith("remind me")) {
            val time = extractTimeOfDay(lower)
            val label = cleanReminderLabel(input)
            if (time != null && label.isNotBlank()) {
                return AiIntent.AddReminder(label, time, EVERY_DAY_MASK)
            }
            // No parseable time: fall back to a task so nothing is lost.
            val taskTitle = input.removePrefix("remind me").trim(' ', 't', 'o', ' ')
            if (taskTitle.isNotBlank()) return AiIntent.AddTask(taskTitle.replaceFirstChar { it.uppercase() }, 2)
        }

        val taskTriggers = listOf("add task", "create task", "new task", "add to my list", "todo:", "to-do:")
        taskTriggers.firstOrNull { lower.contains(it) }?.let { trigger ->
            val title = input.substringAfter(trigger).trim(' ', ':', '-', ',')
            if (title.isNotBlank()) return AiIntent.AddTask(title.replaceFirstChar { it.uppercase() }, 1)
        }
        if (lower.startsWith("add ") && !lower.contains("ml")) {
            val title = input.removePrefix("add").trim()
            if (title.isNotBlank()) return AiIntent.AddTask(title.replaceFirstChar { it.uppercase() }, 1)
        }

        // --- workout ------------------------------------------------------
        if (listOf("workout", "exercise", "training", "train", "wod").any { lower.contains(it) }) {
            if (startVerbs(lower) || lower.contains("suggest") || lower.contains("recommend") ||
                lower.contains("what should") || lower.endsWith("workout")
            ) {
                val goal = listOf("strength", "cardio", "hiit", "core", "legs", "stretch", "mobility", "recovery", "yoga", "combat")
                    .firstOrNull { lower.contains(it) }
                return AiIntent.WorkoutSuggestion(goal)
            }
        }

        // --- play music (voice song requests) ---------------------------
        if (lower.startsWith("play") && !startVerbs(lower)) {
            val q = input.removePrefix("play").trim(' ', '.', '-', 't', 'h', 'e')
                .replace(Regex("(?i)\bsome\b"), "").trim()
            return AiIntent.PlayMusic(q.ifBlank { null })
        }

        // --- open screens ---------------------------------------------------
        if (startVerbs(lower) || lower.startsWith("go to") || lower.startsWith("take me")) {
            ScreenRoute.forQuery(lower)?.let { return AiIntent.OpenScreen(it.first, it.second) }
        }

        // --- counsel --------------------------------------------------------
        if (listOf("motivate", "motivation", "quote", "i feel", "i'm tired", "im tired", "urge",
                "want to give up", "give up", "struggling", "discouraged", "inspire").any { lower.contains(it) }
        ) return AiIntent.Counsel

        return AiIntent.Unknown
    }

    private fun logVerbs(lower: String): Boolean =
        listOf("log", "logged", "add", "added", "drank", "drink", "had", "record", "ate", "eaten").any { lower.contains(it) }

    private fun startVerbs(lower: String): Boolean =
        listOf("start", "open", "begin", "launch", "show", "go to", "let's do", "lets do").any { lower.contains(it) }

    /** "500ml", "500 ml", "a liter" -> ml. */
    fun extractMl(lower: String): Int? {
        Regex("(\\d{2,4})\\s?ml").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        if (lower.contains("liter") || lower.contains("litre")) {
            Regex("(\\d+(?:\\.\\d+)?)\\s?li").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { return (it * 1000).toInt() }
            return 1000
        }
        if (lower.contains("glass")) {
            Regex("(\\d+)\\s?glass").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let { return it * 250 }
            return 250
        }
        return null
    }

    /** "600 kcal", "600 calories", "600 cal" -> kcal. */
    fun extractCalories(lower: String): Int? =
        Regex("(\\d{2,4})\\s?(kcal|calories|cal|cals)").find(lower)?.groupValues?.get(1)?.toIntOrNull()

    /** "45 minutes", "25 min", "1 hour" -> minutes. */
    fun extractMinutes(lower: String): Int? {
        Regex("(\\d{1,3})\\s?(minutes?|mins?|m\\b)").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        Regex("(\\d{1,2})\\s?(hours?|h\\b)").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let { return it * 60 }
        return null
    }

    /**
     * "at 10:30", "at 10", "10pm", "22:00", "at 9 am" -> minute of day.
     * Handles 12h am/pm and 24h; ambiguous hours are read on the 24h clock.
     */
    fun extractTimeOfDay(lower: String): Int? {
        Regex("(\\d{1,2}):(\\d{2})\\s?(am|pm)?").find(lower)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: return@let
            val minute = m.groupValues[2].toIntOrNull() ?: return@let
            val ampm = m.groupValues[3]
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) return hour * 60 + minute
        }
        Regex("(\\d{1,2})\\s?(am|pm)\\b").find(lower)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: return@let
            val ampm = m.groupValues[2]
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            if (hour in 0..23) return hour * 60
        }
        Regex("at (\\d{1,2})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let {
            if (it in 0..23) return it * 60
        }
        return null
    }

    /** Strips filler from a reminder request to get the label. */
    fun cleanReminderLabel(input: String): String =
        input.trim()
            .replace(Regex("(?i)\\bremind me to\\b"), "")
            .replace(Regex("(?i)\\bremind me\\b"), "")
            .replace(Regex("(?i)\\bat \\d{1,2}(:\\d{2})?\\s?(am|pm)?\\b"), "")
            .replace(Regex("(?i)\\bevery (day|morning|night|evening)\\b"), "")
            .trim(' ', ',', '.', '-', ':', 't', 'o')
            .trim()

    /** Strips verbs from a meal log to keep a clean description. */
    fun cleanMealDescription(input: String): String =
        input.trim()
            .replace(Regex("(?i)^\\s*(i\\s+)?(just\\s+)?(logged|log|added|add|had|ate|recorded)\\s+"), "")
            .replace(Regex("(?i)\\b\\d{2,4}\\s?(kcal|calories|cal|cals)\\b"), "")
            .replace(Regex("(?i)\\b(breakfast|lunch|dinner|snack|meal)\\s*[:\\-]?\\s*"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Meal" }
            .replaceFirstChar { it.uppercase() }
}

/** Screen routes the assistant can open, matched on keywords. */
object ScreenRoute {
    val MAP = listOf(
        "tasks" to ("tasks" to "Tasks"),
        "task" to ("tasks" to "Tasks"),
        "journal" to ("journal" to "Journal"),
        "workout" to ("workout" to "Workout"),
        "fitness" to ("fitness" to "Fitness"),
        "alarm" to ("alarms" to "Alarms"),
        "music" to ("music" to "Music"),
        "meditat" to ("meditation" to "Meditation"),
        "breath" to ("breathing" to "Breathing"),
        "water" to ("hydration" to "Hydration"),
        "hydration" to ("hydration" to "Hydration"),
        "nutrition" to ("nutrition" to "Nutrition"),
        "sleep" to ("sleep" to "Sleep"),
        "stats" to ("analytics" to "Analytics"),
        "analytic" to ("analytics" to "Analytics"),
        "settings" to ("settings" to "Settings"),
        "focus" to ("focus" to "Focus"),
        "map" to ("map" to "Map & world"),
        "world" to ("map" to "Map & world"),
        "goal" to ("goals" to "Goals"),
        "goals" to ("goals" to "Goals"),
        "target" to ("goals" to "Goals"),
        "vault" to ("vault" to "Secure Vault"),
        "browser" to ("browser" to "Browser"),
        "tools" to ("tools" to "Toolbox"),
    )

    fun forQuery(lower: String): Pair<String, String>? =
        MAP.firstOrNull { lower.contains(it.first) }?.second
}

// ---------------------------------------------------------------------------
// Specialist agents
// ---------------------------------------------------------------------------

enum class AiAgent(val displayName: String, val tagline: String) {
    GENERAL("CORE AI", "General assistant"),
    LIFE_COACH("Life Coach", "Goals, discipline, momentum"),
    FITNESS("Fitness AI", "Training and recovery"),
    NUTRITION("Nutrition AI", "Meals and fuel"),
    SLEEP("Sleep AI", "Bedtime and recovery"),
    MIND("Mind AI", "Calm, focus, reflection"),
    LEARNING("Learning AI", "Study plans and knowledge"),
    FINANCE("Finance AI", "Bills and budgeting"),
    SECURITY("Security AI", "Digital hygiene"),
    MAP("Map AI", "Places and journeys"),
    DOCUMENT("Document AI", "Notes and documents"),
    PLANNER("Daily Planner", "Schedule and tasks"),
    RESEARCH("Research AI", "Summaries and discovery"),
}

/**
 * Honest capability statements for agents whose domains cannot be fully
 * served on-device (no bank access, no offline map data, etc.). These agents
 * still create real tasks/reminders and give real guidance.
 */
object AgentCapabilities {
    val statements: Map<AiAgent, String> = mapOf(
        AiAgent.FINANCE to "I have no access to your bank or accounts — and I never pretend to. " +
            "What I can do: create bill reminders, budget-review tasks, and track spending you log yourself.",
        AiAgent.MAP to "I cannot see your location, and location tracking stays opt-in. I can save " +
            "place-related tasks and errand lists you describe in words.",
        AiAgent.DOCUMENT to "I cannot read files outside this app. I can turn what you type into " +
            "tasks, reminders and journal entries, all stored on this device.",
        AiAgent.SECURITY to "I never scan your SMS, calls or other apps — Android forbids it and " +
            "so do I. I can help you build security habits: audit reminders, password-rotation tasks, backup checklists.",
        AiAgent.RESEARCH to "I work fully offline, so I can't browse the web. I can structure a " +
            "research plan for you as tasks and capture your findings as journal entries.",
        AiAgent.LEARNING to "I can build study plans as recurring tasks and track your focus " +
            "sessions. I can't read your textbooks — what you log is what I know.",
    )
}

/** The data snapshot the engine reads to answer with real numbers. */
data class AiContext(
    val now: LocalDateTime = LocalDateTime.now(),
    val today: LocalDate = LocalDate.now(),
    val displayName: String = "",
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val checkedInToday: Boolean = false,
    val nextMilestone: Int = 7,
    val urgesResistedTotal: Int = 0,
    val waterMlToday: Int = 0,
    val waterTargetMl: Int = 2500,
    val activeTaskCount: Int = 0,
    val activeTasks: List<String> = emptyList(),
    val completedTodayCount: Int = 0,
    val bedtimeMin: Int = 22 * 60 + 30,
    val kcalToday: Int = 0,
    val proteinTodayG: Int = 0,
    val workoutCountTotal: Int = 0,
    val lastWorkoutName: String? = null,
    val focusMinutesThisWeek: Int = 0,
    val meditationMinutesThisWeek: Int = 0,
) {
    val name: String get() = displayName.ifBlank { "Champion" }
    val waterPct: Int get() = if (waterTargetMl > 0) waterMlToday * 100 / waterTargetMl else 0
}

/** A reply from the engine. */
data class AiReply(
    val text: String,
    val navigateTo: String? = null,
    /** What actually happened, e.g. "Task added — Buy milk". Null = no action. */
    val actionSummary: String? = null,
    val success: Boolean = true,
)

/** Time label shared by engine and UI. */
object AiText {
    fun minuteToLabel(minuteOfDay: Int): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return "%d:%02d".format(m / 60, m % 60)
    }
}
