package com.core.selfmastery.core.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Central place for refreshing every widget instance. Called from:
 *  - MainActivity (app open / foreground),
 *  - BootReceiver (after schedule restore),
 *  - the periodic [WidgetRefreshWorker] safety net (every 6 h).
 *
 * Uses GlanceAppWidgetManager to enumerate live instances — no polling,
 * no standing observers, one short database read per widget.
 */
object WidgetUpdater {

    private val ALL_WIDGETS = listOf(
        NextAlarmWidget::class.java,
        TasksWidget::class.java,
        HydrationWidget::class.java,
        StreakWidget::class.java,
    )

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        ALL_WIDGETS.forEach { widgetClass ->
            runCatching {
                val ids = manager.getGlanceIds(widgetClass)
                val widget = widgetClass.getDeclaredConstructor().newInstance()
                ids.forEach { id -> widget.update(appContext, id) }
            }
        }
    }

    /** Enqueues (once) a low-frequency refresh worker as a safety net. */
    fun schedulePeriodicRefresh(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "core_widget_refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

/** Periodic widget refresh — belt-and-braces next to event-driven updates. */
class WidgetRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { WidgetUpdater.refreshAll(applicationContext) }
        return Result.success()
    }
}
