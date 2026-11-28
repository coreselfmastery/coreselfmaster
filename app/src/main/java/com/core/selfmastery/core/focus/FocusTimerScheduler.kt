package com.core.selfmastery.core.focus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * One exact wall-clock alarm for the end of a focus block. It is not a wake
 * alarm: it uses the normal exact-alarm path and falls back to a window when
 * the owner has not granted exact-alarm access.
 */
object FocusTimerScheduler {

    const val ACTION_FOCUS_COMPLETE = "com.core.selfmastery.action.FOCUS_COMPLETE"
    private const val REQUEST_CODE = 7301

    fun schedule(context: Context, endsAt: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context)
        manager.cancel(pending)
        val exact = if (Build.VERSION.SDK_INT >= 31) manager.canScheduleExactAlarms() else true
        runCatching {
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
            }
        }.onFailure {
            // Some OEMs reject exact alarms even after the capability check.
            runCatching { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending) }
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context.applicationContext,
            REQUEST_CODE,
            Intent(context.applicationContext, FocusReceiver::class.java)
                .setAction(ACTION_FOCUS_COMPLETE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
