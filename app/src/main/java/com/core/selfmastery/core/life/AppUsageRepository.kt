package com.core.selfmastery.core.life

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.core.selfmastery.core.util.TimeUtils
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppUsageItem(
    val packageName: String,
    val label: String,
    val minutes: Int,
)

data class AppUsageSummary(
    val available: Boolean = false,
    val todayMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val todayApps: List<AppUsageItem> = emptyList(),
    val weekApps: List<AppUsageItem> = emptyList(),
    val dailyMinutes: List<Int> = emptyList(), // oldest -> newest, 7 days
)

/**
 * Reads Android's on-device Usage Access data. The user must grant the
 * special access in system settings; without it the summary is empty and
 * the UI shows a permission card instead of invented numbers.
 */
class AppUsageRepository(private val context: Context) {

    private val usageManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun hasAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val op = AppOpsManager.OPSTR_GET_USAGE_STATS
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(op, Process.myUid(), context.packageName)
        } else {
            appOps.checkOpNoThrow(op, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun load(): AppUsageSummary = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext AppUsageSummary()
        val today = LocalDate.now()
        val daily = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val start = TimeUtils.startOfDayMillis(date)
            val end = TimeUtils.endOfDayMillis(date)
            query(start, end)
        }
        val todayStats = daily.lastOrNull()?.second.orEmpty()
        val weekTotals = mutableMapOf<String, Pair<String, Int>>()
        daily.forEach { (_, stats) ->
            stats.forEach { item ->
                val old = weekTotals[item.packageName]
                weekTotals[item.packageName] =
                    item.label to ((old?.second ?: 0) + item.minutes)
            }
        }
        AppUsageSummary(
            available = true,
            todayMinutes = todayStats.sumOf { it.minutes },
            weekMinutes = weekTotals.values.sumOf { it.second },
            todayApps = todayStats.sortedByDescending { it.minutes }.take(6),
            weekApps = weekTotals.map { (pkg, pair) ->
                AppUsageItem(pkg, pair.first, pair.second)
            }.sortedByDescending { it.minutes }.take(6),
            dailyMinutes = daily.map { (_, stats) -> stats.sumOf { it.minutes } },
        )
    }

    private fun query(start: Long, end: Long): Pair<Long, List<AppUsageItem>> {
        val raw = usageManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            start,
            end,
        ).orEmpty()
        val grouped = mutableMapOf<String, Long>()
        raw.forEach { stat ->
            if (stat.totalTimeInForeground > 0) {
                grouped[stat.packageName] =
                    (grouped[stat.packageName] ?: 0L) + stat.totalTimeInForeground
            }
        }
        val items = grouped.mapNotNull { (pkg, millis) ->
            if (pkg == context.packageName) return@mapNotNull null
            val minutes = (millis / 60_000L).toInt()
            if (minutes <= 0) return@mapNotNull null
            AppUsageItem(pkg, labelFor(pkg), minutes)
        }
        return start to items
    }

    private fun labelFor(packageName: String): String = runCatching {
        val pm = context.packageManager
        val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
            pm.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }
        pm.getApplicationLabel(info).toString()
    }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() })

    // ------------------------------------------------------------------
    // v1.1 — App limits (social-media control)
    // ------------------------------------------------------------------

    /** Package currently in the foreground, or null. Used by the limit enforcer. */
    suspend fun currentForegroundApp(): String? = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext null
        runCatching {
            val now = System.currentTimeMillis()
            val events = usageManager.queryEvents(now - 120_000L, now)
            val event = android.app.usage.UsageEvents.Event()
            var current: String? = null
            while (events.hasNextEvent() && events.getNextEvent(event)) {
                if (event.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) {
                    current = event.packageName
                }
            }
            current?.takeIf { it != context.packageName }
        }.getOrNull()
    }

    /** Minutes a package has been used today. */
    suspend fun minutesUsedToday(packageName: String?): Int = withContext(Dispatchers.IO) {
        if (packageName == null || !hasAccess()) return@withContext 0
        val start = TimeUtils.startOfDayMillis(LocalDate.now())
        val items = query(start, System.currentTimeMillis()).second
        items.firstOrNull { it.packageName == packageName }?.minutes ?: 0
    }
}
