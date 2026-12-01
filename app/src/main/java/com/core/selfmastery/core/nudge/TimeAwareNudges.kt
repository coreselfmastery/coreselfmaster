package com.core.selfmastery.core.nudge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.ai.AiContext
import com.core.selfmastery.core.alarm.NotificationHelper
import com.core.selfmastery.core.voice.CoreVoice
import com.core.selfmastery.core.voice.VoicePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * TIME-AWARE AUTOMATION — the owner asked for an assistant that knows the
 * hour and acts on it. Three quiet engines run on WorkManager + system
 * broadcasts, each respecting the master battery/noise switches:
 *
 *  1. CHRONO NUDGES — every 3 hours a short, time-appropriate coaching line
 *     (built from the owner's real numbers), spoken when voice is allowed.
 *  2. APP LIMITS (social-media control) — every 20 minutes the foreground
 *     app is checked against the owner's per-app daily limits; a crossed
 *     limit gets one firm nudge per app per day.
 *  3. CHARGING MONITOR — plug in / full battery announcements so the phone
 *     battery is protected without a settings app.
 */
object TimeAwareNudges {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** All notification channels used by the nudges. */
    const val CHANNEL_NUDGES = "chrono_nudges"
    private const val NUDGE_ID = 6200
    private const val CHARGE_ID = 6210
    private const val LIMIT_ID_BASE = 6300

    // ------------------------------------------------------------------
    // 1. Chrono nudges + app limits (called from ChronoNudgeWorker)
    // ------------------------------------------------------------------

    suspend fun chronoNudge(context: Context) {
        val container = (context.applicationContext as CoreApp).container
        val settings = container.settingsRepository.settingsFlow.first()
        if (!settings.chronoNudgesEnabled) return
        val helper = container.notificationHelper
        if (!helper.canPostNotifications()) return

        val ctx: AiContext = runCatching { container.aiCoordinator.readContext() }
            .getOrDefault(AiContext())
        val smokeLine = runCatching {
            val entries = container.database.smokeFreeDao().snapshot()
            if (entries.isEmpty()) return@runCatching null
            val streak = com.core.selfmastery.core.data.SmokeFreeProgram.streak(
                entries, java.time.LocalDate.now(),
            )
            val fact = com.core.selfmastery.core.data.SmokeFreeProgram.factFor(
                System.currentTimeMillis(),
            )
            "$streak smoke-free day${if (streak == 1) "" else "s"}. $fact"
        }.getOrNull()
        val line = buildString {
            append(chronoLine(ctx))
            if (smokeLine != null) {
                append("\n\n")
                append(smokeLine)
            }
        }
        helper.ensureChannels()
        helper.show(
            id = NUDGE_ID,
            channel = NotificationHelper.CHANNEL_REMINDERS,
            title = "CORE — ${partLabel()}",
            text = line,
        )
        if (settings.voiceEnabled && settings.speakNotifications) {
            speak(container, smokeLine ?: line)
        }
    }

    suspend fun enforceAppLimits(context: Context) {
        val container = (context.applicationContext as CoreApp).container
        val settings = container.settingsRepository.settingsFlow.first()
        val helper = container.notificationHelper
        if (!helper.canPostNotifications()) return
        val limits = runCatching { container.appLimitRepository.all() }.getOrDefault(emptyList())
        if (limits.isEmpty()) return

        val todayIso = com.core.selfmastery.core.util.TimeUtils.todayIso()
        val current = runCatching { container.appUsageRepository.currentForegroundApp() }.getOrNull()
        val todayMinutes = runCatching {
            container.appUsageRepository.minutesUsedToday(current)
        }.getOrNull() ?: 0

        val limit = limits.firstOrNull { it.packageName == current } ?: return
        if (todayMinutes < limit.minutesPerDay) return
        if (limit.lastNudgeDate == todayIso) return

        runCatching { container.appLimitRepository.markNudged(limit.packageName, todayIso) }
        helper.ensureChannels()
        helper.show(
            id = LIMIT_ID_BASE + (limit.packageName.hashCode() and 0xFFFF),
            channel = NotificationHelper.CHANNEL_REMINDERS,
            title = "Time's up — ${limit.label}",
            text = "You are past ${limit.minutesPerDay} minutes today. Close it. You set this rule; CORE enforces it.",
        )
        if (settings.voiceEnabled && settings.speakNotifications) {
            speak(
                container,
                "Time is up on ${limit.label}. You are past your daily limit. Close it.",
            )
        }
    }

    /** Time-of-day coaching built from the owner's real numbers. */
    fun chronoLine(ctx: AiContext): String {
        val hour = LocalDateTime.now().hour
        return when (hour) {
            in 0..4 -> "Middle of the night. Whatever it is can wait until morning — sleep is the discipline that funds all others."
            in 5..8 -> if (ctx.checkedInToday) {
                "Checked in. Attack the hardest task while the mind is fresh — water: ${ctx.waterMlToday} ml so far."
            } else {
                "Morning. Check in and set the one task that makes today a win."
            }
            in 9..11 -> "Deep-work window. ${ctx.activeTaskCount} open task(s) — pick one, start a focus block."
            in 12..14 -> if (ctx.waterPct < 50) {
                "Afternoon slump forming — you are at ${ctx.waterPct}% of water. Big glass now, then move."
            } else {
                "Midday. Refuel with real food, then a ten-minute walk before the next block."
            }
            in 15..17 -> "Prime training window for most bodies. Gym, calisthenics or a hard walk — then log it."
            in 18..20 -> if (ctx.activeTaskCount > 0) {
                "Evening. Close the loop — finish one open task and clear the mind before wind-down."
            } else {
                "Evening. Move your body if you have not, then start slowing down."
            }
            else -> "Wind down. Bedtime target ${com.core.selfmastery.core.ai.AiText.minuteToLabel(ctx.bedtimeMin)} — lights low, phone down, breathe slow."
        }
    }

    private fun partLabel(): String = when (LocalDateTime.now().hour) {
        in 0..4 -> "night watch"
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "late evening"
    }

    // ------------------------------------------------------------------
    // 3. Charging monitor (registered from CoreApp)
    // ------------------------------------------------------------------

    fun registerChargingMonitor(context: Context) {
        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_POWER_CONNECTED -> announce(
                        appContext,
                        "Charging",
                        "Phone charging. Unplug at full to protect the battery.",
                    )
                    Intent.ACTION_POWER_DISCONNECTED -> announce(
                        appContext,
                        "Unplugged",
                        "Charger out. Ride the battery — no top-ups before twenty percent.",
                    )
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(receiver, filter)
        }
    }

    private var fullAnnouncedThisCycle = false

    /** Full-battery announcement driven by the sticky battery state. */
    fun maybeAnnounceFull(context: Context, level: Int, charging: Boolean) {
        if (charging && level >= 97 && !fullAnnouncedThisCycle) {
            fullAnnouncedThisCycle = true
            announce(context, "Battery full", "Battery full — unplug now. Full cycles live longer.")
        }
        if (!charging) fullAnnouncedThisCycle = false
    }

    private fun announce(context: Context, title: String, text: String) {
        scope.launch {
            val container = (context.applicationContext as CoreApp).container
            val settings = container.settingsRepository.settingsFlow.first()
            if (!settings.chargeAlertsEnabled) return@launch
            val helper = container.notificationHelper
            if (!helper.canPostNotifications()) return@launch
            helper.ensureChannels()
            helper.show(
                id = CHARGE_ID,
                channel = NotificationHelper.CHANNEL_REMINDERS,
                title = title,
                text = text,
            )
            if (settings.voiceEnabled && settings.speakNotifications) {
                speak(container, text)
            }
        }
    }

    private fun speak(container: com.core.selfmastery.di.AppContainer, text: String) {
        runCatching {
            val voice: CoreVoice = container.coreVoice
            voice.configure(true, VoicePreset.DEEP, "")
            voice.speakCue(text)
        }
    }
}

/** Reads the battery now (used once at startup for the sticky state). */
fun currentBatteryState(context: Context): Pair<Int, Boolean> {
    val intent = context.registerReceiver(
        null,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
    )
    val level = intent?.let {
        val lv = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (lv >= 0 && scale > 0) lv * 100 / scale else -1
    } ?: -1
    val charging = intent?.let {
        when (it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING,
            BatteryManager.BATTERY_STATUS_FULL,
            -> true
            else -> false
        }
    } ?: false
    return level to charging
}
