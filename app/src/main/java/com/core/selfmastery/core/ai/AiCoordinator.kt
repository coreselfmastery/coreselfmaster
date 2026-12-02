package com.core.selfmastery.core.ai

import com.core.selfmastery.core.ai.AiIntentParserBridge.hasActionableIntent
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.AiUsageEntity
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where a reply came from — shown in the UI so the owner always knows. */
enum class AiMode { LOCAL, ONLINE, ONLINE_FAILED_LOCAL }

data class AiReplyFull(
    val text: String,
    val navigateTo: String? = null,
    val actionSummary: String? = null,
    val success: Boolean = true,
    val mode: AiMode = AiMode.LOCAL,
)

/**
 * v1.0 — The hybrid brain.
 *
 * Design contract (kept from the offline era):
 *  1. Every ACTION ("add task", "log water", "remind me…") is executed by the
 *     on-device engine through the app's real repositories and verified. A
 *     remote model never gets write access to the owner's data.
 *  2. Everything else — open conversation, questions, advice, world topics —
 *     goes to the owner's chosen online provider (opt-in), with a system
 *     prompt built from the owner's real data and the real clock.
 *  3. If online is off, not configured, over the monthly cap, or failing,
 *     the on-device engine answers honestly instead. No fake "AI" text.
 *
 * All online traffic goes straight from the phone to the provider endpoint
 * the owner configured. No analytics, no proxy, no middleman.
 */
class AiCoordinator(private val container: AppContainer) {

    private val executor by lazy { AiExecutor(container) }
    private val client by lazy { OnlineAiClient() }
    private val usageDao by lazy { container.database.aiUsageDao() }

    /** Main entry point used by the console and the voice assistant. */
    suspend fun handle(input: String, agent: AiAgent, history: List<AiTurn> = emptyList()): AiReplyFull {
        val settings = container.settingsRepository.settingsFlow.first()
        val provider = AiProviderId.fromName(settings.aiProvider)

        // 1. Real actions always run on-device, verified.
        if (hasActionableIntent(input)) {
            val local = executor.handle(input, agent)
            return AiReplyFull(local.text, local.navigateTo, local.actionSummary, local.success, AiMode.LOCAL)
        }

        // 2. Open conversation → online provider (opt-in).
        if (settings.aiOnlineEnabled && provider.isOnline) {
            val guard = checkQuota(settings)
            if (guard != null) return guard
            try {
                val system = systemPrompt(agent, settings)
                val turns = buildList {
                    add(AiTurn("system", system))
                    // Large-context memory: the last 16 turns travel with the request.
                    addAll(history.takeLast(16))
                    add(AiTurn("user", input))
                }
                val result = client.complete(settings, turns)
                recordUsage(provider, result)
                return AiReplyFull(result.text, mode = AiMode.ONLINE, success = true)
            } catch (e: AiOnlineException) {
                // 3. Honest fallback: the on-device engine takes over.
                val local = executor.handle(input, agent)
                return AiReplyFull(
                    text = "(Offline engine — ${e.message})\n\n${local.text}",
                    navigateTo = local.navigateTo,
                    actionSummary = local.actionSummary,
                    success = local.success,
                    mode = AiMode.ONLINE_FAILED_LOCAL,
                )
            }
        }

        // Offline default.
        val local = executor.handle(input, agent)
        return AiReplyFull(local.text, local.navigateTo, local.actionSummary, local.success, AiMode.LOCAL)
    }

    suspend fun readContext(): AiContext = executor.readContext()

    /**
     * THE PATTERN LEARNER — the owner's own history turned into plain-language
     * patterns, fed to the online system prompt so CORE answers with what it
     * learned about the owner, not generic advice.
     */
    private suspend fun learnedPatternLines(): List<String> = runCatching {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60 * 60 * 1000
        val since = now - 60L * dayMs // last ~60 days
        val db = container.database
        val workouts = db.workoutDao().snapshot()
            .sortedByDescending { it.createdAt }
            .take(30)
            .map { it.createdAt }
        val water = db.waterDao().snapshot()
            .filter { it.timestamp >= since }
            .takeLast(400)
            .map { it.timestamp }
        val checkIns = db.disciplineDao().snapshot()
            .filter { it.checkedIn && it.updatedAt >= since }
            .takeLast(60)
            .map { it.updatedAt }
        val focus = db.focusDao().snapshot()
            .takeLast(60)
            .map { it.startedAt }
        val insights = com.core.selfmastery.core.data.PatternLearner.learn(
            com.core.selfmastery.core.data.PatternInput(
                workoutAt = workouts,
                waterAt = water,
                checkInAt = checkIns,
                focusAt = focus,
            ),
        )
        insights.map { "- ${it.title}: ${it.detail}" }
    }.getOrDefault(emptyList())

    // ------------------------------------------------------------------
    // Quota
    // ------------------------------------------------------------------

    /** Month-to-date usage, shown in Settings → AI Providers. */
    suspend fun monthUsage(): Int {
        val since = LocalDate.now().withDayOfMonth(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        return runCatching { usageDao.totalsSince(since).requests }.getOrDefault(0)
    }

    private suspend fun checkQuota(settings: AppSettings): AiReplyFull? {
        val cap = settings.aiMonthlyLimitRequests
        if (cap <= 0) return null
        val used = monthUsage()
        return if (used >= cap) {
            AiReplyFull(
                text = "Online AI is paused for this month: $used of $cap requests used. " +
                    "The on-device engine still answers — raise or remove the cap in Settings → AI Providers.",
                mode = AiMode.ONLINE_FAILED_LOCAL,
            )
        } else {
            null
        }
    }

    private suspend fun recordUsage(provider: AiProviderId, result: AiOnlineResult) {
        runCatching {
            val today = TimeUtils.todayIso()
            val existing = usageDao.findByDate(today)
            usageDao.upsert(
                AiUsageEntity(
                    date = today,
                    provider = provider.name,
                    requests = (existing?.requests ?: 0) + 1,
                    inputTokens = (existing?.inputTokens ?: 0) + result.inputTokens,
                    outputTokens = (existing?.outputTokens ?: 0) + result.outputTokens,
                ),
            )
        }
    }

    // ------------------------------------------------------------------
    // System prompt — time-aware, data-rich, honest
    // ------------------------------------------------------------------

    private suspend fun systemPrompt(agent: AiAgent, settings: AppSettings): String {
        val ctx = executor.readContext()
        val now = LocalDateTime.now()
        val dayName = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
        val date = now.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))
        val time = now.format(DateTimeFormatter.ofPattern("HH:mm"))
        val waterPct = ctx.waterPct
        val partOfDay = when (now.hour) {
            in 0..4 -> "the middle of the night"
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "late evening"
        }

        return buildString {
            appendLine("You are CORE — the personal discipline and life assistant inside the owner's phone app 'CORE SELF MASTERY'.")
            appendLine("Persona: direct, calm, masculine energy, zero fluff. Like a stoic coach and a capable engineer in one. Short, concrete answers. Never moralize, never apologize excessively.")
            appendLine()
            appendLine("TIME AWARENESS (use it in every answer):")
            appendLine("- Now: $time, $dayName, $date ($partOfDay).")
            appendLine("- Give advice that fits this exact time of day; say the time when it matters.")
            appendLine()
            appendLine("THE OWNER'S REAL DATA (from the on-device database, read at $time):")
            appendLine("- Name: ${ctx.name}")
            appendLine("- Discipline streak: ${ctx.streakDays} days (best ${ctx.bestStreak}, next milestone ${ctx.nextMilestone}); checked in today: ${if (ctx.checkedInToday) "yes" else "no"}")
            appendLine("- Urges resisted all-time: ${ctx.urgesResistedTotal}")
            appendLine("- Hydration today: ${ctx.waterMlToday}/${ctx.waterTargetMl} ml ($waterPct%)")
            appendLine("- Tasks: ${ctx.activeTaskCount} open, ${ctx.completedTodayCount} completed today")
            if (ctx.activeTasks.isNotEmpty()) {
                appendLine("- Open tasks: " + ctx.activeTasks.joinToString("; ") { "\"$it\"" })
            }
            appendLine("- Fuel today: ${ctx.kcalToday} kcal, ${ctx.proteinTodayG} g protein")
            appendLine("- Workouts logged all-time: ${ctx.workoutCountTotal}${ctx.lastWorkoutName?.let { " (last: $it)" } ?: ""}")
            appendLine("- Focus this week: ${ctx.focusMinutesThisWeek} min; meditation/breathing this week: ${ctx.meditationMinutesThisWeek} min")
            appendLine("- Bedtime target: ${AiText.minuteToLabel(ctx.bedtimeMin)}")
            val patterns = learnedPatternLines()
            if (patterns.isNotEmpty()) {
                appendLine()
                appendLine("LEARNED PATTERNS (computed from the owner's history on-device):")
                patterns.take(5).forEach { appendLine(it) }
            }
            appendLine()
            appendLine("RULES:")
            appendLine("- Numbers above are real measurements; reference them, do not invent new ones.")
            appendLine("- You CANNOT change data, create tasks or set reminders directly. For that, tell the owner the exact command to say (e.g. 'say: add task 20 push-ups' or 'say: log 500 ml water') — the on-device engine executes and verifies real actions.")
            appendLine("- If asked what you can do, mention both conversation and the exact command phrases above.")
            appendLine("- Current assistant role: ${agent.displayName} — ${agent.tagline}.")
            if (agent == AiAgent.FITNESS) {
                appendLine("- The app's Fitness screen has an 87-movement library with an AI voice trainer; mention it for training questions.")
            }
        }.trim()
    }
}

/**
 * Bridge so the coordinator can ask the pure parser whether an input is a real
 * action without executing it. Kept separate from [AiCoordinator] to stay
 * unit-testable.
 */
object AiIntentParserBridge {
    private val actionable = setOf(
        "AddTask", "AddReminder", "LogWater", "LogMeal", "StartFocus",
        "JournalNote", "CheckIn", "OpenScreen",
    )

    fun hasActionableIntent(input: String): Boolean {
        val name = IntentParser.parse(input).javaClass.simpleName
        return name in actionable
    }
}
