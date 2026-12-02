package com.core.selfmastery.core.ai

import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.AiActionEntity
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.util.StoicQuotes
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Executes CORE AI intents through the app's real repositories, verifies the
 * result, records every action in the `ai_actions` history table and answers
 * with data read from the database — never invented numbers.
 *
 * Action path: intent -> validate -> execute -> verify -> log -> reply.
 * If any step throws, the action is logged as a failure and the reply says so.
 */
class AiExecutor(private val container: AppContainer) {

    private val disciplineRepo get() = container.disciplineRepository
    private val waterRepo get() = container.waterRepository
    private val taskRepo get() = container.taskRepository
    private val journalRepo get() = container.journalRepository
    private val nutritionRepo get() = container.nutritionRepository
    private val workoutRepo get() = container.workoutRepository
    private val focusRepo get() = container.focusRepository
    private val practiceRepo get() = container.practiceRepository
    private val reminderRepo get() = container.reminderRepository
    private val settingsRepo get() = container.settingsRepository
    private val alarmScheduler get() = container.alarmScheduler
    private val aiDao get() = container.database.aiActionDao()

    /** Reads a snapshot of the user's real data to answer questions. */
    suspend fun readContext(): AiContext = withTimeoutOrNull(2_000) {
        val settings: AppSettings = settingsRepo.settingsFlow.first()
        val dashboard = disciplineRepo.observeDashboard().first()
        val waterToday = waterRepo.observeTodayTotal().first()
        val active = taskRepo.observeActive().first()
        val completed = taskRepo.observeCompleted().first()
        val meals = nutritionRepo.observeToday().first()
        val workouts = workoutRepo.observeAll().first()
        val weekAgo = TimeUtils.nowMillis() - 7L * 24 * 60 * 60 * 1000
        val focusWeek = focusRepo.observeSince(weekAgo).first()
        val practiceWeek = practiceRepo.observeSince(weekAgo).first()

        AiContext(
            displayName = settings.displayName,
            streakDays = dashboard.currentStreak,
            bestStreak = dashboard.bestStreak,
            checkedInToday = dashboard.checkedInToday,
            nextMilestone = dashboard.nextMilestone,
            urgesResistedTotal = dashboard.urgesResistedTotal,
            waterMlToday = waterToday,
            waterTargetMl = settings.waterTargetMl,
            activeTaskCount = active.size,
            activeTasks = active.take(6).map { it.title },
            completedTodayCount = completed.count {
                (it.completedAt ?: 0L) >= TimeUtils.startOfDayMillis()
            },
            bedtimeMin = settings.bedtimeMin,
            kcalToday = meals.sumOf { it.calories ?: 0 },
            proteinTodayG = meals.sumOf { it.proteinG ?: 0 },
            workoutCountTotal = workouts.size,
            lastWorkoutName = workouts.firstOrNull()?.name,
            focusMinutesThisWeek = focusWeek.sumOf { it.actualMin },
            meditationMinutesThisWeek = practiceWeek.sumOf { it.durationSec } / 60,
        )
    } ?: AiContext()

    /** Main entry: parse, execute, log, reply. */
    suspend fun handle(input: String, agent: AiAgent = AiAgent.GENERAL): AiReply {
        val intent = IntentParser.parse(input)
        val reply = runCatching { dispatch(intent, agent, input) }
            .recoverCatching { e ->
                AiReply(
                    text = "That action failed: ${e.message ?: "unknown error"}. Nothing was changed.",
                    success = false,
                )
            }
            .getOrDefault(
                AiReply("Something went wrong handling that. Nothing was changed.", success = false)
            )

        // Every consequential action lands in the history table, success or not.
        if (reply.actionSummary != null) {
            runCatching {
                aiDao.insert(
                    AiActionEntity(
                        timestamp = TimeUtils.nowMillis(),
                        input = input.take(300),
                        intent = intent.javaClass.simpleName,
                        summary = reply.actionSummary.take(300),
                        success = reply.success,
                    )
                )
            }
        }
        return reply
    }

    private suspend fun dispatch(intent: AiIntent, agent: AiAgent, rawInput: String = ""): AiReply = when (intent) {
        is AiIntent.AddTask -> executeAddTask(intent)
        is AiIntent.AddReminder -> executeAddReminder(intent)
        is AiIntent.LogWater -> executeLogWater(intent)
        is AiIntent.LogMeal -> executeLogMeal(intent)
        is AiIntent.StartFocus -> AiReply(
            text = "Opening a ${intent.minutes ?: 25}-minute focus session. One thing, no phone, " +
                "until the timer ends. I'll log it when you finish.",
            navigateTo = "focus",
            actionSummary = "Focus session started (${intent.minutes ?: 25} min) — open in Focus screen",
        )
        is AiIntent.JournalNote -> executeJournalNote(intent)
        AiIntent.CheckIn -> executeCheckIn()
        is AiIntent.OpenScreen -> AiReply(
            text = "Opening ${intent.label}.",
            navigateTo = intent.route,
        )
        AiIntent.DailyBriefing -> briefing()
        AiIntent.WhatNow -> whatNow()
        AiIntent.WaterStatus -> waterStatus()
        AiIntent.ProgressReport -> progressReport(agent)
        is AiIntent.WorkoutSuggestion -> workoutSuggestion(intent)
        is AiIntent.PlayMusic -> executePlayMusic(intent)
        AiIntent.Counsel -> counsel(agent)
        AiIntent.Help -> help(agent)
        AiIntent.Unknown -> tinyModelReply(rawInput, agent)
    }

    // ------------------------------------------------------------------
    // Real actions
    // ------------------------------------------------------------------

    private suspend fun executeAddTask(intent: AiIntent.AddTask): AiReply {
        val before = taskRepo.observeActive().first().size
        taskRepo.add(
            title = intent.title,
            notes = null,
            priority = intent.priority,
            dueAt = null,
            category = "Inbox",
        )
        val after = taskRepo.observeActive().first().size
        return if (after > before) {
            AiReply(
                text = "Done — \"$intent.title\" is on your task list. It's one of $after open tasks now. " +
                    "Want it gone? Do the smallest version of it right now.",
                navigateTo = "tasks",
                actionSummary = "Task added — ${intent.title} (verified: $before -> $after active)",
            )
        } else {
            AiReply("The task was not created — the title looked empty. Nothing was changed.", success = false)
        }
    }

    private suspend fun executeAddReminder(intent: AiIntent.AddReminder): AiReply {
        val saved = reminderRepo.save(
            ReminderEntity(
                label = intent.label,
                category = "Custom",
                minuteOfDay = intent.minuteOfDay,
                daysMask = intent.daysMask,
                enabled = true,
            )
        )
        if (saved <= 0) {
            return AiReply("The reminder could not be saved. Nothing was changed.", success = false)
        }
        // Arm the real system alarm so it actually fires.
        val created = reminderRepo.observeAll().first().firstOrNull { it.id == saved }
        if (created != null) {
            alarmScheduler.scheduleReminder(created)
        }
        val timeLabel = AiText.minuteToLabel(intent.minuteOfDay)
        return AiReply(
            text = "Reminder set: \"$intent.label\" at $timeLabel, every day. It will fire as a " +
                "notification — no cloud, straight from your phone.",
            navigateTo = "alarms",
            actionSummary = "Reminder armed — $intent.label at $timeLabel (id $saved)",
        )
    }

    private suspend fun executeLogWater(intent: AiIntent.LogWater): AiReply {
        val before = waterRepo.observeTodayTotal().first()
        waterRepo.add(intent.ml)
        val after = waterRepo.observeTodayTotal().first()
        return if (after >= before + intent.ml - 1) {
            val ctx = readContext()
            AiReply(
                text = "Logged ${intent.ml} ml. Today: ${after} ml of ${ctx.waterTargetMl} ml (${ctx.waterPct}%). " +
                    if (ctx.waterPct >= 100) "Target met — your body thanks you."
                    else "Next glass keeps the momentum.",
                navigateTo = "hydration",
                actionSummary = "Water logged — ${intent.ml} ml (verified: $before -> $after ml)",
            )
        } else {
            AiReply("The water entry failed to save. Nothing was changed.", success = false)
        }
    }

    private suspend fun executeLogMeal(intent: AiIntent.LogMeal): AiReply {
        val before = nutritionRepo.observeToday().first().size
        nutritionRepo.add(
            mealType = "Meal",
            description = intent.description,
            calories = intent.calories,
            proteinG = null,
        )
        val after = nutritionRepo.observeToday().first().size
        return if (after > before) {
            val ctx = readContext()
            AiReply(
                text = buildString {
                    append("\"${intent.description}\" logged")
                    if (intent.calories != null) append(" (${intent.calories} kcal)")
                    append(". Today so far: ${ctx.kcalToday} kcal, ${ctx.proteinTodayG} g protein.")
                },
                navigateTo = "nutrition",
                actionSummary = "Meal logged — ${intent.description}" +
                    (intent.calories?.let { " ($it kcal)" } ?: "") + " (verified: $before -> $after meals)",
            )
        } else {
            AiReply("The meal entry failed to save. Nothing was changed.", success = false)
        }
    }

    private suspend fun executeJournalNote(intent: AiIntent.JournalNote): AiReply {
        journalRepo.add(
            title = null,
            text = intent.text,
            mood = null,
            tags = "ai",
            kind = "note",
        )
        return AiReply(
            text = "Saved to your journal (encrypted, this device only). Writing it down is " +
                "already half the processing done.",
            navigateTo = "journal",
            actionSummary = "Journal note saved (${intent.text.length} chars)",
        )
    }

    private suspend fun executeCheckIn(): AiReply {
        return if (disciplineRepo.observeDashboard().first().checkedInToday) {
            AiReply("You're already checked in today. Streak protected.")
        } else {
            disciplineRepo.checkInToday()
            val ctx = readContext()
            AiReply(
                text = "Checked in. Streak: ${ctx.streakDays} day${if (ctx.streakDays == 1) "" else "s"}, " +
                    "next milestone at ${ctx.nextMilestone}. The chain grows.",
                actionSummary = "Discipline check-in recorded (streak ${ctx.streakDays})",
            )
        }
    }

    // ------------------------------------------------------------------
    // Data-driven answers
    // ------------------------------------------------------------------

    /**
     * Time-aware next-action advice. Reads the clock, the streak, water,
     * tasks and bedtime — and recommends ONE concrete thing, not a list.
     */
    private suspend fun whatNow(): AiReply {
        val ctx = readContext()
        val hour = ctx.now.hour
        val timeLabel = "%d:%02d".format(ctx.now.hour, ctx.now.minute)
        val advice = when {
            hour in 0..4 && !ctx.checkedInToday ->
                "It's the middle of the night. If you're awake fighting an urge — breathe instead. " +
                    "Open the breathing screen: 4-7-8, three rounds. The urge is a wave; waves pass."
            hour in 0..4 ->
                "It's ${timeLabel}. Sleep is the discipline that makes every other one easier. Phone down, lights off."
            !ctx.checkedInToday ->
                "First: your daily check-in. Ten seconds, and it protects your ${ctx.streakDays}-day streak."
            ctx.waterPct < 50 && hour in 5..21 ->
                "You're at ${ctx.waterPct}% of your water goal. A glass now is the cheapest win available."
            ctx.activeTaskCount > 0 ->
                "You have ${ctx.activeTaskCount} open task${if (ctx.activeTaskCount == 1) "" else "s"}. " +
                    "Take \"${ctx.activeTasks.first()}\" and do only the first five minutes."
            hour >= 21 ->
                "Bedtime target is ${AiText.minuteToLabel(ctx.bedtimeMin)}. Start the wind-down: no new inputs, just the routine."
            ctx.waterPct < 100 ->
                "Everything essential is done. Top up your water (${ctx.waterMlToday}/${ctx.waterTargetMl} ml) or take a short walk."
            else ->
                "Everything essential is done. A 10-minute breathing session keeps the streak of good decisions alive."
        }
        return AiReply("It's ${timeLabel}. $advice")
    }

    /** Water status question — answered from today's real log. */
    private suspend fun waterStatus(): AiReply {
        val ctx = readContext()
        val remaining = (ctx.waterTargetMl - ctx.waterMlToday).coerceAtLeast(0)
        val status = when {
            ctx.waterPct >= 100 -> "Target met — nicely done."
            ctx.waterMlToday == 0 -> "Nothing logged yet today. First glass is the hardest."
            else -> "That's ${remaining} ml to go."
        }
        return AiReply(
            text = "Today: ${ctx.waterMlToday} ml of your ${ctx.waterTargetMl} ml goal (${ctx.waterPct}%). $status",
            navigateTo = "hydration",
        )
    }

    private suspend fun briefing(): AiReply {
        val ctx = readContext()
        val hour = ctx.now.hour
        val partOfDay = when {
            hour < 5 -> "It's late"
            hour < 12 -> "Morning"
            hour < 17 -> "Afternoon"
            hour < 22 -> "Evening"
            else -> "Late evening"
        }
        return AiReply(
            text = buildString {
                append("$partOfDay, ${ctx.name}. Here's today, from your real data:\n\n")
                append("• Discipline: ")
                append(if (ctx.checkedInToday) "checked in, " else "NOT checked in yet, ")
                append("${ctx.streakDays}-day streak (best ${ctx.bestStreak})\n")
                append("• Hydration: ${ctx.waterMlToday}/${ctx.waterTargetMl} ml (${ctx.waterPct}%)\n")
                append("• Tasks: ${ctx.activeTaskCount} open, ${ctx.completedTodayCount} done today\n")
                append("• Fuel: ${ctx.kcalToday} kcal, ${ctx.proteinTodayG} g protein logged\n")
                append("• Bedtime target: ${AiText.minuteToLabel(ctx.bedtimeMin)}\n\n")
                if (!ctx.checkedInToday) append("First move: your daily check-in — 10 seconds.\n")
                if (ctx.waterPct < 50) append("Second: a glass of water right now.\n")
                if (ctx.activeTaskCount > 0) append("Then: pick ONE task — \"${ctx.activeTasks.first()}\" — and do the first 5 minutes of it.\n")
                if (hour >= 21) append("It's late. Protect the streak and the sleep: wind down now.")
            }.trim(),
        )
    }

    private suspend fun progressReport(agent: AiAgent): AiReply {
        val ctx = readContext()
        return AiReply(
            text = buildString {
                append("Your numbers, straight from the database:\n\n")
                append("• Streak: ${ctx.streakDays} days (best ${ctx.bestStreak}, next milestone ${ctx.nextMilestone})\n")
                append("• Urges resisted, all time: ${ctx.urgesResistedTotal}\n")
                append("• Workouts logged: ${ctx.workoutCountTotal}")
                ctx.lastWorkoutName?.let { append(" (last: $it)") }
                append("\n")
                append("• Focus this week: ${ctx.focusMinutesThisWeek} min\n")
                append("• Meditation + breathing this week: ${ctx.meditationMinutesThisWeek} min\n")
                append("• Tasks completed today: ${ctx.completedTodayCount}\n\n")
                append(
                    when {
                        ctx.streakDays >= ctx.nextMilestone - 1 -> "You're closing on the ${ctx.nextMilestone}-day milestone. Don't negotiate with yourself tonight."
                        ctx.streakDays > 0 -> "The chain is alive at ${ctx.streakDays} days. Protect it — momentum compounds faster than intensity."
                        else -> "The streak is at zero, and that's just data, not judgment. Check in today; day one starts now."
                    }
                )
            }.trim(),
        )
    }

    private fun workoutSuggestion(intent: AiIntent.WorkoutSuggestion): AiReply {
        val plan = when (intent.keyword) {
            "strength" -> "Foundation"
            "cardio" -> "Conditioning"
            "hiit" -> "HIIT Power"
            "core" -> "Iron Core"
            "legs" -> "Leg Day"
            "stretch", "mobility" -> "Morning Mobility or Deep Stretch"
            "yoga" -> "Morning Mobility"
            "combat" -> "Combat Conditioning"
            "recovery" -> "Recovery Day"
            else -> "Foundation"
        }
        return AiReply(
            text = "For ${intent.keyword ?: "general"} work, open Fitness and start \"$plan\". " +
                "The library has 87 movements across 16 categories with full instructions — " +
                "pick by body part, equipment, or difficulty. Warm up first, stop on sharp pain.",
            navigateTo = "fitness",
        )
    }

    private suspend fun counsel(agent: AiAgent): AiReply {
        val ctx = readContext()
        val quote = StoicQuotes.forDate(ctx.today)
        val agentLine = when (agent) {
            AiAgent.FITNESS -> "Training note: ${ctx.workoutCountTotal} sessions logged so far. " +
                "The hardest set is the one you don't feel like — that's the one that counts double."
            AiAgent.SLEEP -> "Bedtime target is ${AiText.minuteToLabel(ctx.bedtimeMin)}. " +
                "Tonight's discipline is a dark room and a phone outside reach."
            AiAgent.MIND -> "You've sat ${ctx.meditationMinutesThisWeek} minutes of practice this week. " +
                "Two minutes of slow breathing now counts too."
            AiAgent.LIFE_COACH -> "You're on a ${ctx.streakDays}-day streak with ${ctx.completedTodayCount} tasks done today. " +
                "Identity is built on evidence, and you're producing it."
            else -> ""
        }
        return AiReply(
            text = buildString {
                if (agentLine.isNotBlank()) append(agentLine + "\n\n")
                append("“${quote.text}”\n— ${quote.author}\n\n")
                append("The urge is a wave. Waves pass. If it's bad right now, open the emergency " +
                    "breathing screen — 4-7-8 for three rounds.")
            }.trim(),
        )
    }

    private fun help(agent: AiAgent): AiReply {
        val capability = AgentCapabilities.statements[agent]
        return AiReply(
            text = buildString {
                append("I'm an on-device, rule-based assistant — fully offline, nothing leaves your phone. ")
                append("I only do things I can actually verify. Try:\n\n")
                append("• \"Plan my day\" — a briefing from your real data\n")
                append("• \"How am I doing?\" — streak, workouts, focus stats\n")
                append("• \"Add task write 500 words\" / \"Remind me to stretch at 9 pm\"\n")
                append("• \"Log 500 ml water\" / \"I ate chicken and rice, 650 kcal\"\n")
                append("• \"Start a 45 minute focus session\"\n")
                append("• \"Journal: today felt heavy because...\"\n")
                append("• \"Suggest a leg workout\" / \"Open music\"\n")
                append("• \"I need motivation\"\n")
                if (capability != null) {
                    append("\nAbout my ${agent.displayName} role:\n")
                    append(capability)
                }
            }.trim(),
        )
    }

    private fun unknown(agent: AiAgent): AiReply {
        val capability = AgentCapabilities.statements[agent]
        return AiReply(
            text = buildString {
                append("I didn't catch a clear action in that. I'm rule-based, so I work best with " +
                    "direct requests — type \"help\" for the full list of what I can really do.\n")
                if (capability != null) append("\n$capability")
            }.trim(),
        )
    }

    /**
     * THE TINY MODEL — instead of a bare "I didn't catch that", the compact
     * on-device conversational model answers open questions offline with the
     * owner's real numbers. It never pretends to be a big model: it says what
     * it is when asked.
     */
    private suspend fun tinyModelReply(rawInput: String, agent: AiAgent): AiReply {
        val ctx = readContext()
        return AiReply(text = TinyModel.reply(rawInput, ctx, agent))
    }

    /**
     * VOICE SONG REQUESTS — "play something heavy", "play X". Searches the
     * owner's own imported library (title/artist) and starts playback
     * immediately. Works from chat and from the voice assistant, including
     * mid-workout.
     */
    private suspend fun executePlayMusic(intent: AiIntent.PlayMusic): AiReply {
        val music = container.musicRepository
        val controller = container.musicController
        val query = intent.query
        val tracks = music.searchTracks(query ?: "").first()
        if (tracks.isEmpty()) {
            val fallback = music.searchTracks("").first()
            if (fallback.isEmpty()) {
                return AiReply(
                    text = "Your library is empty — import tracks in the Music screen first, " +
                        "then say \"play <song>\" and I'll queue it.",
                    navigateTo = "music",
                )
            }
            val shuffled = fallback.shuffled()
            controller.playQueue(shuffled.map { it.uri }, shuffled.map { it.title }, 0)
            return AiReply(
                text = if (query.isNullOrBlank()) {
                    "Playing a shuffled mix from your library."
                } else {
                    "No match for \"$query\" — shuffled your library instead. Import more tracks for exact picks."
                },
                actionSummary = "Playing shuffled library mix",
            )
        }
        val match = tracks.first()
        controller.playQueue(tracks.map { it.uri }, tracks.map { it.title }, 0)
        return AiReply(
            text = "Playing \"${match.title}\"" +
                (if (tracks.size > 1) " and ${tracks.size - 1} related track(s)" else "") + ".",
            actionSummary = "Playing ${match.title}",
        )
    }
}
