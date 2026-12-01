package com.core.selfmastery.core.nudge

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.core.selfmastery.CoreApp
import java.util.concurrent.TimeUnit

/**
 * The time-aware automation heartbeat. Two periodic jobs:
 *  - "core-chrono"  every 3 hours  → the chrono nudge
 *  - "core-limits"  every 20 min   → app-limit enforcement (social-media control)
 *
 * Both no-op instantly unless their settings are enabled, so battery cost
 * stays near zero on the owner's 3 GB phone.
 */
class ChronoNudgeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { TimeAwareNudges.chronoNudge(applicationContext) }
        runCatching { TimeAwareNudges.enforceAppLimits(applicationContext) }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.enqueueUniquePeriodicWork(
                "core-chrono",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ChronoNudgeWorker>(3, TimeUnit.HOURS).build(),
            )
            wm.enqueueUniquePeriodicWork(
                "core-limits",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ChronoNudgeWorker>(20, TimeUnit.MINUTES).build(),
            )
        }
    }
}
