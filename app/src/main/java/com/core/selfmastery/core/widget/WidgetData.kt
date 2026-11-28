package com.core.selfmastery.core.widget

import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.util.WeekDays
import com.core.selfmastery.di.AppContainer
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first

/**
 * Immutable snapshot of everything the home-screen widgets display. Assembled
 * with one read per source — Room flows read once via [first] — so a widget
 * refresh costs a handful of small queries and zero standing observers
 * (spec: "no constant polling").
 */
data class WidgetSnapshot(
    val nextAlarm: NextAlarm? = null,
    val tasks: List<TaskEntity> = emptyList(),
    val waterMl: Int = 0,
    val waterTargetMl: Int = 2500,
    val streakDays: Int = 0,
    val checkedInToday: Boolean = false,
    val accentHex: String = "#F5C542",
) {
    data class NextAlarm(
        val label: String,
        val timeLabel: String,
        val dayLabel: String,
    )
}

object WidgetData {

    suspend fun load(container: AppContainer): WidgetSnapshot {
        val settings: AppSettings = container.settingsRepository.settingsFlow.first()
        val alarms = container.alarmRepository.observeEnabled().first()
        val tasks = container.taskRepository.observeActive().first()
        val waterMl = container.waterRepository.observeTodayTotal().first()
        val dashboard = container.disciplineRepository.observeDashboard().first()

        return WidgetSnapshot(
            nextAlarm = alarms.mapNextAlarm(),
            tasks = tasks.take(3),
            waterMl = waterMl,
            waterTargetMl = settings.waterTargetMl,
            streakDays = dashboard.currentStreak,
            checkedInToday = dashboard.checkedInToday,
            accentHex = settings.accentHex,
        )
    }
}

/** Pure helper: earliest next occurrence across enabled alarms. */
internal fun List<AlarmEntity>.mapNextAlarm(
    now: LocalDateTime = LocalDateTime.now(),
): WidgetSnapshot.NextAlarm? {
    if (isEmpty()) return null
    val next = minByOrNull { alarm ->
        WeekDays.nextOccurrence(now, alarm.hour * 60 + alarm.minute, alarm.daysMask)
    } ?: return null
    return WidgetSnapshot.NextAlarm(
        label = next.label,
        timeLabel = com.core.selfmastery.core.util.TimeUtils.formatHourMinute(next.hour, next.minute),
        dayLabel = if (next.daysMask == 0) "Once" else WeekDays.label(next.daysMask),
    )
}
