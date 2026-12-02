package com.core.selfmastery.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.core.selfmastery.CoreApp
import com.core.selfmastery.MainActivity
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

    private fun set(pi: PendingIntent, triggerAt: LocalDateTime, asAlarmClock: Boolean = false) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val millis = triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.cancel(pi)
        when {
            canScheduleExact && asAlarmClock && Build.VERSION.SDK_INT >= 21 -> {
                // AlarmClockInfo makes the system treat this as a real alarm:
                // it survives Doze better, shows the alarm icon and is allowed
                // to use the full-screen alarm path on Android 14+.
                val showIntent = PendingIntent.getActivity(
                    context,
                    42,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, showIntent), pi)
            }
            canScheduleExact -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            else -> am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, pi)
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
        set(alarmPendingIntent(alarm.id), next, asAlarmClock = true)
    }

    fun cancelAlarm(alarmId: Long) = cancel(alarmPendingIntent(alarmId))

    /** One-shot snooze: fires the same alarm again in [minutes]. */
    fun scheduleAlarmSnooze(alarmId: Long, minutes: Int) {
        set(alarmPendingIntent(alarmId), LocalDateTime.now().plusMinutes(minutes.toLong()), asAlarmClock = true)
    }

    /** Distinct PendingIntent so a test can never consume a one-time alarm. */
    private fun testAlarmPendingIntent(alarmId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            (200_000 + alarmId).toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmReceiver.ACTION_FIRE_ALARM)
                .setData(Uri.parse("core://test-alarm/$alarmId"))
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
                .putExtra(AlarmReceiver.EXTRA_TEST_ALARM, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Fires an existing alarm entity after [seconds]; used by "Test alarm". */
    fun scheduleAlarmTest(alarmId: Long, seconds: Int = 10) {
        val pi = testAlarmPendingIntent(alarmId)
        if (canScheduleExact) {
            set(pi, LocalDateTime.now().plusSeconds(seconds.toLong()), asAlarmClock = true)
        } else {
            // Without exact-alarm permission an inexact alarm is still the
            // closest thing to a real test; it usually fires within seconds.
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pi)
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + seconds * 1_000L, pi)
        }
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

            if (settings.morningQuoteEnabled) {
                scheduler.schedule(
                    ReminderType.MORNING_QUOTE,
                    ReminderPlanner.nextDailyOccurrence(now, settings.morningQuoteMin),
                    "Morning standard",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.MORNING_QUOTE)
            }

            if (settings.eveningQuoteEnabled) {
                scheduler.schedule(
                    ReminderType.EVENING_QUOTE,
                    ReminderPlanner.nextDailyOccurrence(now, settings.eveningQuoteMin),
                    "Evening review",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.EVENING_QUOTE)
            }

            // Two five-minute deep-breathing prompts.
            if (settings.breathingReminderEnabled) {
                scheduler.schedule(
                    ReminderType.BREATH_AM,
                    ReminderPlanner.nextDailyOccurrence(now, settings.breathingReminder1Min),
                    "Five-minute deep breathing",
                    "",
                )
                scheduler.schedule(
                    ReminderType.BREATH_PM,
                    ReminderPlanner.nextDailyOccurrence(now, settings.breathingReminder2Min),
                    "Five-minute deep breathing",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.BREATH_AM)
                scheduler.cancel(ReminderType.BREATH_PM)
            }

            if (settings.mealReminderEnabled) {
                scheduler.schedule(
                    ReminderType.MEAL_BREAKFAST,
                    ReminderPlanner.nextDailyOccurrence(now, settings.breakfastMin),
                    "Breakfast",
                    "",
                )
                scheduler.schedule(
                    ReminderType.MEAL_LUNCH,
                    ReminderPlanner.nextDailyOccurrence(now, settings.lunchMin),
                    "Lunch",
                    "",
                )
                scheduler.schedule(
                    ReminderType.MEAL_DINNER,
                    ReminderPlanner.nextDailyOccurrence(now, settings.dinnerMin),
                    "Dinner",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.MEAL_BREAKFAST)
                scheduler.cancel(ReminderType.MEAL_LUNCH)
                scheduler.cancel(ReminderType.MEAL_DINNER)
            }

            if (settings.photoReminderEnabled) {
                scheduler.schedule(
                    ReminderType.MORNING_PHOTO,
                    ReminderPlanner.nextDailyOccurrence(now, settings.morningPhotoMin),
                    "Morning progress photo",
                    "",
                )
                scheduler.schedule(
                    ReminderType.POST_WORKOUT_PHOTO,
                    ReminderPlanner.nextDailyOccurrence(now, settings.postWorkoutPhotoMin),
                    "After-workout photo",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.MORNING_PHOTO)
                scheduler.cancel(ReminderType.POST_WORKOUT_PHOTO)
            }

            // v1.1: nightly goals check with make-up-day enforcement.
            if (settings.goalsReminderEnabled) {
                scheduler.schedule(
                    ReminderType.GOALS_CHECK,
                    ReminderPlanner.nextDailyOccurrence(now, settings.goalsReminderMin),
                    "Goals check",
                    "",
                )
            } else {
                scheduler.cancel(ReminderType.GOALS_CHECK)
            }
        }
    }
}

enum class ReminderType(val requestCode: Int) {
    WATER(1001),
    BEDTIME(1002),
    CHECK_IN(1003),
    MORNING_QUOTE(1004),
    EVENING_QUOTE(1005),
    BREATH_AM(1006),
    BREATH_PM(1007),
    MEAL_BREAKFAST(1008),
    MEAL_LUNCH(1009),
    MEAL_DINNER(1010),
    MORNING_PHOTO(1011),
    POST_WORKOUT_PHOTO(1012),
    GOALS_CHECK(1013),
}
