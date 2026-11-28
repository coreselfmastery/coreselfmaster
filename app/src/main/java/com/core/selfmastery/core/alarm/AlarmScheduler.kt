package com.core.selfmastery.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.util.WeekDays
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/**
 * Talks to AlarmManager for three independent systems (see docs/ARCHITECTURE notes):
 *  1. built-in settings reminders (water / wind-down / check-in),
 *  2. wake-up alarms ([AlarmEntity]),
 *  3. custom informational reminders ([ReminderEntity]).
 *
 * Each has its own PendingIntent request-code space so cancellation never
 * touches another system. Exact alarms are used when the OS allows and the
 * call silently degrades to windowed alarms otherwise.
 */
class AlarmScheduler(private val context: Context) {

    val canScheduleExact: Boolean
        get() {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            return if (Build.VERSION.SDK_INT >= 31) am.canScheduleExactAlarms() else true
        }

    private fun set(pi: PendingIntent, triggerAt: LocalDateTime) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val millis = triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.cancel(pi)
        if (Build.VERSION.SDK_INT >= 23 && canScheduleExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, pi)
        }
    }

    private fun cancel(pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
    }

    // --- Built-in settings reminders -----------------------------------------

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
        set(pendingIntent(type), triggerAt)
    }

    fun cancel(type: ReminderType) = cancel(pendingIntent(type))

    // --- Wake-up alarms --------------------------------------------------------

    fun scheduleAlarm(alarm: AlarmEntity) {
        if (!alarm.enabled) {
            cancelAlarm(alarm.id)
            return
        }
        val now = LocalDateTime.now()
        val next = WeekDays.nextOccurrence(now, alarm.hour * 60 + alarm.minute, alarm.daysMask)
        set(alarmPendingIntent(alarm.id), next)
    }

    fun cancelAlarm(alarmId: Long) = cancel(alarmPendingIntent(alarmId))

    /** One-shot snooze: fires the same alarm again in [minutes]. */
    fun scheduleAlarmSnooze(alarmId: Long, minutes: Int) {
        set(alarmPendingIntent(alarmId), LocalDateTime.now().plusMinutes(minutes.toLong()))
    }

    private fun alarmPendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_RC_BASE + alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    // --- Custom reminders --------------------------------------------------------

    fun scheduleReminder(reminder: ReminderEntity) {
        if (!reminder.enabled) {
            cancelReminder(reminder.id)
            return
        }
        val now = LocalDateTime.now()
        val next = WeekDays.nextOccurrence(now, reminder.minuteOfDay, reminder.daysMask)
        set(reminderPendingIntent(reminder.id), next)
    }

    fun cancelReminder(reminderId: Long) = cancel(reminderPendingIntent(reminderId))

    fun scheduleReminderSnooze(reminderId: Long, minutes: Int) {
        set(reminderPendingIntent(reminderId), LocalDateTime.now().plusMinutes(minutes.toLong()))
    }

    private fun reminderPendingIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_CUSTOM_REMINDER
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            REMINDER_RC_BASE + reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val ALARM_RC_BASE = 2000
        private const val REMINDER_RC_BASE = 3000

        /**
         * (Re)schedules everything: built-in settings reminders, all enabled
         * wake-up alarms and all enabled custom reminders. Called at boot,
         * after app updates, after clock/time-zone changes and whenever the
         * underlying data changes.
         */
        suspend fun rescheduleAll(context: Context, settings: AppSettings) {
            val scheduler = AlarmScheduler(context)
            scheduleBuiltIns(scheduler, settings)

            val container = (context.applicationContext as CoreApp).container
            container.alarmRepository.observeEnabled().first().forEach { scheduler.scheduleAlarm(it) }
            container.reminderRepository.observeEnabled().first().forEach { scheduler.scheduleReminder(it) }
        }

        /** Built-in reminders only (used when settings change). */
        fun rescheduleBuiltIns(context: Context, settings: AppSettings) {
            scheduleBuiltIns(AlarmScheduler(context), settings)
        }

        private fun scheduleBuiltIns(scheduler: AlarmScheduler, settings: AppSettings) {
            val now = LocalDateTime.now()

            if (settings.waterReminderEnabled) {
                val next = ReminderPlanner.nextWaterReminder(
                    now = now,
                    startMin = settings.waterReminderStartMin,
                    endMin = settings.waterReminderEndMin,
                    intervalMin = settings.waterReminderIntervalMin,
                )
                scheduler.schedule(ReminderType.WATER, next, "Hydration check", "")
            } else {
                scheduler.cancel(ReminderType.WATER)
            }

            if (settings.bedtimeReminderEnabled) {
                val next = ReminderPlanner.nextBedtimeReminder(
                    now = now,
                    bedtimeMin = settings.bedtimeMin,
                    leadMin = settings.windDownLeadMin,
                )
                scheduler.schedule(ReminderType.BEDTIME, next, "Wind down for sleep", "")
            } else {
                scheduler.cancel(ReminderType.BEDTIME)
            }

            if (settings.checkInReminderEnabled) {
                val next = ReminderPlanner.nextDailyOccurrence(now, settings.checkInReminderMin)
                scheduler.schedule(ReminderType.CHECK_IN, next, "Daily discipline check-in", "")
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
