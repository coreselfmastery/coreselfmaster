package com.core.selfmastery.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.core.selfmastery.core.data.AppSettings
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Central place that talks to AlarmManager. Uses exact alarms when the user
 * has granted the SCHEDULE_EXACT_ALARM permission and silently degrades to
 * inexact windowed alarms otherwise — it never claims more than Android allows.
 */
class AlarmScheduler(private val context: Context) {

    val canScheduleExact: Boolean
        get() {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            return if (Build.VERSION.SDK_INT >= 31) am.canScheduleExactAlarms() else true
        }

    private fun pendingIntent(type: ReminderType): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(AlarmReceiver.EXTRA_TYPE, type.name)
        }
        return PendingIntent.getBroadcast(
            context,
            type.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun schedule(type: ReminderType, triggerAt: LocalDateTime, title: String, text: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val millis = triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = pendingIntent(type)
        am.cancel(pi)
        if (Build.VERSION.SDK_INT >= 23 && canScheduleExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            // Windowed fallback: still fires, just less precisely.
            am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, pi)
        }
    }

    fun cancel(type: ReminderType) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(type))
    }

    companion object {
        /**
         * (Re)schedules every enabled recurring reminder from settings.
         * Called at boot, after app updates and whenever settings change.
         */
        fun rescheduleAll(context: Context, settings: AppSettings) {
            val scheduler = AlarmScheduler(context)
            val now = LocalDateTime.now()

            if (settings.waterReminderEnabled) {
                val next = ReminderPlanner.nextWaterReminder(
                    now = now,
                    startMin = settings.waterReminderStartMin,
                    endMin = settings.waterReminderEndMin,
                    intervalMin = settings.waterReminderIntervalMin,
                )
                scheduler.schedule(
                    ReminderType.WATER,
                    next,
                    "Hydration check",
                    "Time for a glass of water. Keep your streak alive.",
                )
            } else {
                scheduler.cancel(ReminderType.WATER)
            }

            if (settings.bedtimeReminderEnabled) {
                val next = ReminderPlanner.nextBedtimeReminder(
                    now = now,
                    bedtimeMin = settings.bedtimeMin,
                    leadMin = settings.windDownLeadMin,
                )
                scheduler.schedule(
                    ReminderType.BEDTIME,
                    next,
                    "Wind down for sleep",
                    "Bedtime is approaching. Start your wind-down routine.",
                )
            } else {
                scheduler.cancel(ReminderType.BEDTIME)
            }

            if (settings.checkInReminderEnabled) {
                val next = ReminderPlanner.nextDailyOccurrence(now, settings.checkInReminderMin)
                scheduler.schedule(
                    ReminderType.CHECK_IN,
                    next,
                    "Daily discipline check-in",
                    "Close the day strong — confirm your commitment.",
                )
            } else {
                scheduler.cancel(ReminderType.CHECK_IN)
            }
        }
    }
}

enum class ReminderType(val requestCode: Int) {
    WATER(1001),
    BEDTIME(1002),
    CHECK_IN(1003),
}
