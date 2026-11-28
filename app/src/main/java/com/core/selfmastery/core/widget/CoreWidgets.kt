package com.core.selfmastery.core.widget

import android.content.ComponentName
import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.core.selfmastery.CoreApp
import com.core.selfmastery.MainActivity
import com.core.selfmastery.navigation.Destinations

/**
 * Home-screen widgets (spec §12). Every number shown comes from the real
 * database via [WidgetData]; nothing is hardcoded. Widgets refresh:
 *  - when the app opens or returns to the foreground (MainActivity),
 *  - after every widget action (quick add / complete / check-in),
 *  - after boot and schedule restores (BootReceiver),
 *  - on a low-frequency periodic worker as a safety net.
 * There is no ticking clock: Glance has no TextClock, so the Next-alarm
 * widget shows the alarm time instead of a stale clock (honesty rule).
 *
 * Colors mirror the app palette (Color.kt) with day/night variants, so the
 * widgets look native in both themes.
 */

internal val ROUTE_KEY = ActionParameters.Key<String>("route")
internal val TASK_ID_KEY = ActionParameters.Key<Long>("task_id")
internal val AMOUNT_KEY = ActionParameters.Key<Int>("amount_ml")

// App palette (mirrors core/design/theme/Color.kt). Day/night text colors are
// built through the PUBLIC glance-material3 ColorProviders factory, which
// constructs proper day/night providers under the hood; the restricted
// DayNightColorProvider / ColorProvider(resId) APIs are never called.
private val WidgetBgDay = Color(0xFFFAF7EF)
private val WidgetBgNight = Color(0xFF171A20)
private val WidgetColors = ColorProviders(
    lightColorScheme(
        onSurface = Color(0xFF17181C),
        onSurfaceVariant = Color(0xFF5D5F66),
        surfaceVariant = Color(0xFFD9D3C2),
    ),
    darkColorScheme(
        onSurface = Color(0xFFF5F1E7),
        onSurfaceVariant = Color(0xFFB7B3A6),
        surfaceVariant = Color(0xFF3A3F4C),
    ),
)
private val WidgetTextPrimary = WidgetColors.onSurface
private val WidgetTextSecondary = WidgetColors.onSurfaceVariant
private val WidgetTrack = WidgetColors.surfaceVariant

private fun GlanceModifier.widgetContainer(): GlanceModifier = this
    .fillMaxSize()
    .background(day = WidgetBgDay, night = WidgetBgNight)
    .cornerRadius(18.dp)
    .padding(14.dp)

/** Opens MainActivity and lets it navigate to [route] (singleTop + onNewIntent). */
internal fun openApp(context: Context, route: String) = actionStartActivity(
    ComponentName(context, MainActivity::class.java),
    actionParametersOf(ROUTE_KEY to route),
)

/** Resolves the owner's chosen accent for widget highlights. */
internal fun accentOf(hex: String): ColorProvider = ColorProvider(
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFFF5C542)),
)

// ---------------------------------------------------------------------------
// Widget 1 — Next alarm
// ---------------------------------------------------------------------------

class NextAlarmWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load((context.applicationContext as CoreApp).container)
        val openAlarms = openApp(context, Destinations.ALARMS)
        val accent = accentOf(snapshot.accentHex)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .widgetContainer()
                    .clickable(openAlarms),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "NEXT ALARM",
                    style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
                val alarm = snapshot.nextAlarm
                if (alarm == null) {
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        "No alarm set",
                        style = TextStyle(color = WidgetTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        "Tap to create one",
                        style = TextStyle(color = WidgetTextSecondary, fontSize = 12.sp),
                    )
                } else {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        alarm.timeLabel,
                        style = TextStyle(color = WidgetTextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        alarm.label,
                        style = TextStyle(color = WidgetTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        alarm.dayLabel,
                        style = TextStyle(color = WidgetTextSecondary, fontSize = 12.sp),
                    )
                }
            }
        }
    }
}

class NextAlarmWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextAlarmWidget()
}

// ---------------------------------------------------------------------------
// Widget 2 — Today's tasks (tap a row to complete it)
// ---------------------------------------------------------------------------

class TasksWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load((context.applicationContext as CoreApp).container)
        val openTasks = openApp(context, Destinations.TASKS)
        val accent = accentOf(snapshot.accentHex)

        provideContent {
            Column(modifier = GlanceModifier.widgetContainer()) {
                Text(
                    "TODAY'S TASKS",
                    style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.fillMaxWidth().clickable(openTasks),
                )
                Spacer(GlanceModifier.height(6.dp))
                if (snapshot.tasks.isEmpty()) {
                    Text(
                        "No open tasks",
                        style = TextStyle(color = WidgetTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        "Tap to plan your day",
                        style = TextStyle(color = WidgetTextSecondary, fontSize = 12.sp),
                    )
                } else {
                    snapshot.tasks.forEach { task ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable(
                                    actionRunCallback<CompleteTaskAction>(
                                        actionParametersOf(TASK_ID_KEY to task.id),
                                    )
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "▢  ",
                                style = TextStyle(color = accent, fontSize = 15.sp),
                            )
                            Text(
                                task.title,
                                style = TextStyle(color = WidgetTextPrimary, fontSize = 13.sp),
                            )
                        }
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    "Open tasks →",
                    style = TextStyle(color = WidgetTextSecondary, fontSize = 11.sp),
                    modifier = GlanceModifier.fillMaxWidth().clickable(openTasks),
                )
            }
        }
    }
}

class TasksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasksWidget()
}

// ---------------------------------------------------------------------------
// Widget 3 — Hydration with quick add
// ---------------------------------------------------------------------------

class HydrationWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load((context.applicationContext as CoreApp).container)
        val openHydration = openApp(context, Destinations.HYDRATION)
        val accent = accentOf(snapshot.accentHex)
        val fraction = if (snapshot.waterTargetMl > 0) {
            (snapshot.waterMl.toFloat() / snapshot.waterTargetMl).coerceIn(0f, 1f)
        } else 0f

        provideContent {
            Column(modifier = GlanceModifier.widgetContainer()) {
                Text(
                    "HYDRATION",
                    style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.fillMaxWidth().clickable(openHydration),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    String.format(
                        java.util.Locale.US,
                        "%.1f L of %.1f L",
                        snapshot.waterMl / 1000f,
                        snapshot.waterTargetMl / 1000f,
                    ),
                    style = TextStyle(color = WidgetTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.fillMaxWidth().clickable(openHydration),
                )
                Spacer(GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = fraction,
                    modifier = GlanceModifier.fillMaxWidth(),
                    color = accent,
                    backgroundColor = WidgetTrack,
                )
                Spacer(GlanceModifier.height(8.dp))
                Text(
                    "+250 ml",
                    style = TextStyle(color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(
                            actionRunCallback<QuickAddWaterAction>(
                                actionParametersOf(AMOUNT_KEY to 250),
                            )
                        ),
                )
            }
        }
    }
}

class HydrationWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HydrationWidget()
}

// ---------------------------------------------------------------------------
// Widget 4 — Discipline streak
// ---------------------------------------------------------------------------

class StreakWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load((context.applicationContext as CoreApp).container)
        val openDiscipline = openApp(context, Destinations.DISCIPLINE)
        val accent = accentOf(snapshot.accentHex)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .widgetContainer()
                    .clickable(openDiscipline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "STREAK",
                    style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    "${snapshot.streakDays}",
                    style = TextStyle(color = WidgetTextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    "day${if (snapshot.streakDays == 1) "" else "s"}",
                    style = TextStyle(color = WidgetTextSecondary, fontSize = 12.sp),
                )
                Spacer(GlanceModifier.height(4.dp))
                if (snapshot.checkedInToday) {
                    Text(
                        "Checked in ✓",
                        style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    )
                } else {
                    Text(
                        "✓ Check in now",
                        style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionRunCallback<CheckInAction>()),
                    )
                }
            }
        }
    }
}

class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()
}

// ---------------------------------------------------------------------------
// Actions — real, verified side effects (spec: "Widgets must display real
// persisted data" and completion actions must work from the widget).
// ---------------------------------------------------------------------------

/** Completes a task from the tasks widget, then refreshes that widget. */
class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TASK_ID_KEY] ?: return
        val container = (context.applicationContext as CoreApp).container
        container.taskRepository.setCompleted(taskId, true)
        TasksWidget().update(context, glanceId)
    }
}

/** Adds water from the hydration widget, then refreshes that widget. */
class QuickAddWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ml = parameters[AMOUNT_KEY] ?: 250
        val container = (context.applicationContext as CoreApp).container
        container.waterRepository.add(ml)
        HydrationWidget().update(context, glanceId)
    }
}

/** Runs the daily discipline check-in from the streak widget. */
class CheckInAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val container = (context.applicationContext as CoreApp).container
        container.disciplineRepository.checkInToday()
        StreakWidget().update(context, glanceId)
    }
}
