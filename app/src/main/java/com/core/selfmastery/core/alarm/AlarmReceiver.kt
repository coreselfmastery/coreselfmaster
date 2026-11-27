package com.core.selfmastery.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fires when a scheduled reminder triggers: posts the notification and
 * schedules the next occurrence of the same reminder.
 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.core.selfmastery.action.FIRE_REMINDER"
        const val EXTRA_TYPE = "reminder_type"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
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
                    )
                }

                // Schedule the next occurrence.
                AlarmScheduler.rescheduleAll(appContext, settings)
            } catch (t: Throwable) {
                // Never crash from a broadcast; the next app open reschedules.
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Restores reminders after device reboot or app update.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings: AppSettings = (appContext as CoreApp).container
                    .settingsRepository.settingsFlow.first()
                AlarmScheduler.rescheduleAll(appContext, settings)
            } catch (t: Throwable) {
                // Settings will be rescheduled on next app open.
            } finally {
                pending.finish()
            }
        }
    }
}
