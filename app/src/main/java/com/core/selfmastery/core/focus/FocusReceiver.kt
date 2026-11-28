package com.core.selfmastery.core.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.core.selfmastery.CoreApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Owns the completion path when the app is not visible. The store is the single
 * source of truth, so only one of this receiver and the view-model logs a block.
 */
class FocusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != FocusTimerScheduler.ACTION_FOCUS_COMPLETE) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as CoreApp).container
                val snapshot = container.focusTimerStore.takeFinished() ?: return@launch
                if (!snapshot.onBreak) {
                    container.focusRepository.log(
                        startedAt = snapshot.startedAt,
                        plannedMin = snapshot.plannedMin,
                        actualMin = snapshot.plannedMin,
                        taskId = snapshot.taskId,
                        completed = true,
                    )
                }
                container.notificationHelper.showFocusComplete(
                    onBreak = snapshot.onBreak,
                    plannedMin = snapshot.plannedMin,
                )
            } catch (_: Throwable) {
                // The next app open restores the still-running snapshot.
            } finally {
                pending.finish()
            }
        }
    }
}
