package com.core.selfmastery.core.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.core.selfmastery.CoreApp
import com.core.selfmastery.MainActivity
import com.core.selfmastery.R
import com.core.selfmastery.core.database.entity.NotificationLogEntity
import com.core.selfmastery.feature.alarm.AlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_FOCUS = "focus"
        const val CHANNEL_ALARM = "alarms"
        /** v2 exists because Android channel sound cannot be changed after creation. */
        const val CHANNEL_ALARM_V2 = "alarms_v2"
        private const val CHANNEL_GROUP = "core_notifications"
        const val ALARM_NOTIFICATION_PREFIX = "alarm_"
    }

    /** Own scope for the audit log — never blocks the caller, never leaks. */
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Hydration, wind-down, discipline and custom reminders"
        }
        val focus = NotificationChannel(
            CHANNEL_FOCUS,
            "Focus blocks",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "End-of-block and break notifications"
            enableVibration(true)
        }
        val alarms = NotificationChannel(
            CHANNEL_ALARM_V2,
            "Wake alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "High-priority wake alarms with sound and vibration"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 1600)
            setSound(
                alarmSoundUri(),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(focus)
        manager.createNotificationChannel(alarms)
    }

    fun notificationsEnabled(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Android 14+ can withhold full-screen alarms from non-clock apps. */
    fun canUseFullScreen(): Boolean =
        if (Build.VERSION.SDK_INT >= 34) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent()
        } else {
            true
        }

    private fun alarmSoundUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            notificationsEnabled()
        }
    }

    fun show(
        id: Int,
        channel: String,
        title: String,
        text: String,
        snoozeMinutes: Int? = null,
        snoozeReminderId: Long? = null,
        tapRoute: String? = null,
        actionLabel: String? = null,
        actionIntent: PendingIntent? = null,
    ) {
        if (!canPostNotifications()) return
        val tap = Intent(context, MainActivity::class.java).apply {
            if (tapRoute != null) putExtra(MainActivity.EXTRA_ROUTE, tapRoute)
        }
        val tapIntent = PendingIntent.getActivity(
            context,
            id,
            tap,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_core)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tapIntent)
            .setAutoCancel(true)
            .setGroup(CHANNEL_GROUP)

        if (snoozeMinutes != null && snoozeReminderId != null) {
            val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SNOOZE_CUSTOM_REMINDER
                putExtra(AlarmReceiver.EXTRA_REMINDER_ID, snoozeReminderId)
                putExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                5000 + snoozeReminderId.toInt(),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Snooze $snoozeMinutes min", snoozePi)
        }
        if (actionLabel != null && actionIntent != null) {
            builder.addAction(0, actionLabel, actionIntent)
        }

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
            logPosted(channel, title, text)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify — ignore.
        }
    }

    fun showFocusComplete(onBreak: Boolean, plannedMin: Int) {
        if (!canPostNotifications()) return
        val tapIntent = PendingIntent.getActivity(
            context,
            7310,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ROUTE, "focus"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (onBreak) "Break finished" else "Focus block complete"
        val text = if (onBreak) {
            "Five minutes of recovery done. Return when you are ready."
        } else {
            "$plannedMin minutes of deep work done. Stand up, breathe, log the win."
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_core)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tapIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
        try {
            NotificationManagerCompat.from(context).notify(7310, builder.build())
            logPosted(CHANNEL_FOCUS, title, text)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify.
        }
    }

    /** Writes the posted notification to the audit trail (best effort). */
    private fun logPosted(channel: String, title: String, text: String) {
        logScope.launch {
            try {
                (context.applicationContext as CoreApp).container.database
                    .notificationLogDao()
                    .insert(
                        NotificationLogEntity(
                            timestamp = System.currentTimeMillis(),
                            channel = channel,
                            title = title,
                            text = text,
                        )
                    )
            } catch (_: Throwable) {
                // The audit trail must never break notification delivery.
            }
        }
    }

    /**
     * Posts the high-priority alarm notification whose full-screen intent
     * launches [AlarmActivity] (full-screen when the device is locked,
     * heads-up otherwise). The activity takes over ringing from there.
     */
    fun showAlarmRing(alarmId: Long, label: String, snoozeMinutes: Int) {
        if (!canPostNotifications()) return

        val fullScreenIntent = PendingIntent.getActivity(
            context,
            (6000 + alarmId).toInt(),
            Intent(context, AlarmActivity::class.java).apply {
                putExtra(AlarmActivity.EXTRA_ALARM_ID, alarmId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            (7000 + alarmId).toInt(),
            Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_DISMISS_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            (8000 + alarmId).toInt(),
            Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SNOOZE_ALARM
                putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALARM_V2)
            .setSmallIcon(R.drawable.ic_stat_core)
            .setContentTitle(label)
            .setContentText("Wake up — tap to open")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(alarmSoundUri())
            .setVibrate(longArrayOf(0, 800, 400, 800, 1600))
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setDeleteIntent(dismissIntent)
            .setTimeoutAfter(30 * 60_000L)
            .setFullScreenIntent(fullScreenIntent, true)
            .setContentIntent(fullScreenIntent)
            .addAction(0, "Snooze $snoozeMinutes min", snoozeIntent)
            .addAction(0, "Stop", dismissIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(alarmNotificationId(alarmId), notification)
            logPosted(CHANNEL_ALARM_V2, label, "Wake up — tap to open")
        } catch (_: SecurityException) {
            // Permission revoked — the activity (if foreground) still rings.
        }
    }

    fun cancelAlarmRing(alarmId: Long) = cancel(alarmNotificationId(alarmId))

    fun cancelAllAlarms() {
        val manager = NotificationManagerCompat.from(context)
        manager.activeNotifications
            .filter { it.tag?.startsWith(ALARM_NOTIFICATION_PREFIX) == true }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    private fun alarmNotificationId(alarmId: Long): Int = (9000 + alarmId).toInt()

    fun cancel(id: Int) = NotificationManagerCompat.from(context).cancel(id)
}
