package com.core.selfmastery.core.alarm

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.util.StoicQuotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Entry point for every scheduled fire: built-in reminders, wake-up alarms
 * and custom reminders. Each branch keeps its own rescheduling logic so the
 * three systems stay independent.
 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.core.selfmastery.action.FIRE_REMINDER"
        const val EXTRA_TYPE = "reminder_type"
        const val ACTION_FIRE_ALARM = "com.core.selfmastery.action.FIRE_ALARM"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val ACTION_FIRE_CUSTOM_REMINDER = "com.core.selfmastery.action.FIRE_CUSTOM_REMINDER"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val ACTION_SNOOZE_ALARM = "com.core.selfmastery.action.SNOOZE_ALARM"
        const val ACTION_DISMISS_ALARM = "com.core.selfmastery.action.DISMISS_ALARM"
        const val ACTION_SNOOZE_CUSTOM_REMINDER = "com.core.selfmastery.action.SNOOZE_CUSTOM_REMINDER"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
        const val EXTRA_TEST_ALARM = "test_alarm"
        const val ACTION_QUICK_WATER = "com.core.selfmastery.action.QUICK_WATER"
        const val ACTION_QUICK_CHECK_IN = "com.core.selfmastery.action.QUICK_CHECK_IN"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FIRE -> fireBuiltIn(context, intent)
            ACTION_FIRE_ALARM -> fireAlarm(context, intent)
            ACTION_FIRE_CUSTOM_REMINDER -> fireCustomReminder(context, intent)
            ACTION_SNOOZE_ALARM -> snoozeAlarm(context, intent)
            ACTION_DISMISS_ALARM -> dismissAlarm(context)
            ACTION_SNOOZE_CUSTOM_REMINDER -> snoozeCustomReminder(context, intent)
            ACTION_QUICK_WATER -> quickWater(context)
            ACTION_QUICK_CHECK_IN -> quickCheckIn(context)
        }
    }

    private fun fireBuiltIn(context: Context, intent: Intent) {
        val typeName = intent.getStringExtra(EXTRA_TYPE) ?: return
        val type = runCatching { ReminderType.valueOf(typeName) }.getOrNull() ?: return

        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                val helper = container.notificationHelper
                val settings = container.settingsRepository.settingsFlow.first()

                when (type) {
                    ReminderType.WATER -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Hydration check",
                        text = "Time for a glass of water. Keep your streak alive.",
                        tapRoute = "hydration",
                        actionLabel = "Log 250 ml",
                        actionIntent = quickAction(
                            appContext,
                            ACTION_QUICK_WATER,
                            requestCode = 7101,
                        ),
                    )
                    ReminderType.BEDTIME -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Wind down for sleep",
                        text = "Bedtime is approaching. Start your wind-down routine.",
                    )
                    ReminderType.CHECK_IN -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Daily discipline check-in",
                        text = "Close the day strong — confirm your commitment.",
                        tapRoute = "discipline",
                        actionLabel = "Check in now",
                        actionIntent = quickAction(
                            appContext,
                            ACTION_QUICK_CHECK_IN,
                            requestCode = 7102,
                        ),
                    )
                    ReminderType.MORNING_QUOTE -> {
                        val quote = StoicQuotes.forDate()
                        helper.show(
                            id = type.requestCode,
                            channel = NotificationHelper.CHANNEL_REMINDERS,
                            title = "Morning standard",
                            text = "\"${quote.text}\" — ${quote.author}",
                        )
                    }
                    ReminderType.EVENING_QUOTE -> {
                        val quote = StoicQuotes.forDate()
                        helper.show(
                            id = type.requestCode,
                            channel = NotificationHelper.CHANNEL_REMINDERS,
                            title = "Evening review",
                            text = "Did today match your standard? \"${quote.text}\" — ${quote.author}",
                        )
                    }
                    ReminderType.BREATH_AM, ReminderType.BREATH_PM -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Five-minute deep breathing",
                        text = "Give yourself five quiet minutes. Slow inhale, longer exhale.",
                        tapRoute = "breathing?technique=box",
                    )
                    ReminderType.MEAL_BREAKFAST -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Breakfast time",
                        text = "Fuel the morning. Log your meal and a photo if you want.",
                        tapRoute = "nutrition",
                    )
                    ReminderType.MEAL_LUNCH -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Lunch time",
                        text = "Eat slowly, drink water, and step away from the screen.",
                        tapRoute = "nutrition",
                    )
                    ReminderType.MEAL_DINNER -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Dinner time",
                        text = "Finish eating early enough to wind down well.",
                        tapRoute = "nutrition",
                    )
                    ReminderType.MORNING_PHOTO -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "Morning progress photo",
                        text = "Take today's morning photo and log your weight.",
                        tapRoute = "gallery",
                    )
                    ReminderType.POST_WORKOUT_PHOTO -> helper.show(
                        id = type.requestCode,
                        channel = NotificationHelper.CHANNEL_REMINDERS,
                        title = "After-workout photo",
                        text = "Capture the work you just did. Progress is proof.",
                        tapRoute = "gallery",
                    )
                    ReminderType.GOALS_CHECK -> {
                        // v1.1: goals + make-up-day enforcement in one line.
                        val summary = runCatching {
                            container.goalRepository.dailySummary()
                        }.getOrDefault("")
                        if (summary.isNotBlank()) {
                            helper.show(
                                id = type.requestCode,
                                channel = NotificationHelper.CHANNEL_REMINDERS,
                                title = "Goals check — targets & streaks",
                                text = summary,
                                tapRoute = "goals",
                            )
                        }
                    }
                }

                if (settings.speakNotifications && settings.voiceEnabled) {
                    val spoken = when (type) {
                        ReminderType.WATER -> "Hydration check. Time for water."
                        ReminderType.BEDTIME -> "Bedtime is coming. Start winding down."
                        ReminderType.CHECK_IN -> "Daily discipline check-in."
                        ReminderType.MORNING_QUOTE -> "Morning standard. ${StoicQuotes.forDate().text}"
                        ReminderType.EVENING_QUOTE -> "Evening review. ${StoicQuotes.forDate().text}"
                        ReminderType.BREATH_AM, ReminderType.BREATH_PM ->
                            "Five-minute deep breathing. Slow inhale, long exhale."
                        ReminderType.MEAL_BREAKFAST -> "Breakfast time."
                        ReminderType.MEAL_LUNCH -> "Lunch time."
                        ReminderType.MEAL_DINNER -> "Dinner time."
                        ReminderType.MORNING_PHOTO -> "Morning progress photo."
                        ReminderType.POST_WORKOUT_PHOTO -> "After-workout progress photo."
                        ReminderType.GOALS_CHECK -> runCatching {
                            container.goalRepository.dailySummary()
                        }.getOrDefault("Goals check.").ifBlank { "Goals check." }
                    }
                    container.coreVoice.configure(
                        enabled = true,
                        rate = settings.voiceRate,
                        pitch = settings.voicePitch,
                    )
                    container.coreVoice.speakCue(spoken)
                }

                AlarmScheduler.rescheduleBuiltIns(appContext, settings)
            } catch (t: Throwable) {
                // Never crash from a broadcast; the next app open reschedules.
            } finally {
                pending.finish()
            }
        }
    }

    private fun quickAction(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun quickWater(context: Context) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                container.waterRepository.add(250)
                container.notificationHelper.cancel(ReminderType.WATER.requestCode)
                com.core.selfmastery.core.widget.WidgetUpdater.refreshAll(appContext)
            } catch (_: Throwable) {
                // The notification remains tappable; nothing else is safe to do.
            } finally {
                pending.finish()
            }
        }
    }

    private fun quickCheckIn(context: Context) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                container.disciplineRepository.checkInToday()
                container.notificationHelper.cancel(ReminderType.CHECK_IN.requestCode)
                com.core.selfmastery.core.widget.WidgetUpdater.refreshAll(appContext)
            } catch (_: Throwable) {
                // The notification remains tappable; nothing else is safe to do.
            } finally {
                pending.finish()
            }
        }
    }

    private fun fireAlarm(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0) return

        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                val alarm = container.alarmRepository.findById(alarmId) ?: return@launch
                val isTest = intent.getBooleanExtra(EXTRA_TEST_ALARM, false)

                // One-time alarm: disable after firing so it never repeats.
                // A test run must never consume the real alarm.
                if (!isTest && alarm.daysMask == 0) {
                    container.alarmRepository.setEnabled(alarmId, false)
                }

                container.notificationHelper.showAlarmRing(
                    alarmId = alarmId,
                    label = alarm.label,
                    snoozeMinutes = alarm.snoozeMinutes,
                )
            } catch (t: Throwable) {
                // Alarm data unavailable — nothing safe to ring.
            } finally {
                pending.finish()
            }
        }
    }

    private fun fireCustomReminder(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0) return

        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                val reminders = container.reminderRepository.observeAll().first()
                val reminder = reminders.firstOrNull { it.id == reminderId } ?: return@launch

                container.notificationHelper.show(
                    id = 4000 + reminderId.toInt(),
                    channel = NotificationHelper.CHANNEL_REMINDERS,
                    title = reminder.label,
                    text = reminder.category,
                    snoozeMinutes = if (reminder.snoozeMinutes > 0) reminder.snoozeMinutes else null,
                    snoozeReminderId = reminderId,
                )

                if (reminder.daysMask == 0) {
                    container.reminderRepository.setEnabled(reminderId, false)
                } else {
                    // Re-arm the next scheduled occurrence.
                    AlarmScheduler(appContext).scheduleReminder(reminder)
                }
            } catch (t: Throwable) {
                // Next app open reschedules everything.
            } finally {
                pending.finish()
            }
        }
    }

    private fun snoozeAlarm(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 9)
        if (alarmId <= 0) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                container.notificationHelper.cancelAlarmRing(alarmId)
                container.alarmScheduler.scheduleAlarmSnooze(alarmId, minutes)
            } catch (t: Throwable) {
                // ignore
            } finally {
                pending.finish()
            }
        }
    }

    private fun dismissAlarm(context: Context) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Cancel any ringing notification; AlarmActivity stops its own sound.
                (appContext as CoreApp).container.notificationHelper.cancelAllAlarms()
            } catch (t: Throwable) {
                // ignore
            } finally {
                pending.finish()
            }
        }
    }

    private fun snoozeCustomReminder(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 5)
        if (reminderId <= 0) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                container.notificationHelper.cancel(4000 + reminderId.toInt())
                container.alarmScheduler.scheduleReminderSnooze(reminderId, minutes)
            } catch (t: Throwable) {
                // ignore
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Restores all schedules after device reboot, app update, manual clock
 * changes and time-zone changes (spec sections 9 and 10), then refreshes
 * the home-screen widgets so they show correct state after reboot.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val restoreActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
        if (action !in restoreActions) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                val settings: AppSettings = container.settingsRepository.settingsFlow.first()
                AlarmScheduler.rescheduleAll(appContext, settings)
                container.focusTimerStore.snapshot()?.let { focus ->
                    // Re-arm the focus block; a past end time is processed immediately.
                    val triggerAt = maxOf(focus.endsAt, System.currentTimeMillis() + 1_000L)
                    com.core.selfmastery.core.focus.FocusTimerScheduler.schedule(appContext, triggerAt)
                }
                com.core.selfmastery.core.widget.WidgetUpdater.refreshAll(appContext)
            } catch (t: Throwable) {
                // Settings will be rescheduled on next app open.
            } finally {
                pending.finish()
            }
        }
    }
}
