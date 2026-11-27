package com.core.selfmastery.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.alarm.AlarmScheduler
import com.core.selfmastery.core.alarm.NotificationHelper
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.theme.AccentChoices
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.launch

class SettingsViewModel(container: AppContainer) : ViewModel() {
    val repo: SettingsRepository = container.settingsRepository
    private val alarmScheduler: AlarmScheduler = container.alarmScheduler
    val notificationHelper: NotificationHelper = container.notificationHelper

    val settings = repo.settingsFlow

    /** Whether Android currently allows exact alarms for this app. */
    val exactAlarmsAllowed: Boolean get() = alarmScheduler.canScheduleExact

    /** Applies a change and immediately re-arms reminders so they never drift. */
    private fun apply(block: suspend (SettingsRepository) -> Unit) = viewModelScope.launch {
        block(repo)
    }

    fun setName(v: String) = apply { it.setDisplayName(v) }
    fun setTheme(v: ThemeMode) = apply { it.setThemeMode(v) }
    fun setAccent(v: String) = apply { it.setAccentHex(v) }
    fun setWaterTarget(v: Int) = apply { it.setWaterTargetMl(v) }
    fun setWaterReminder(v: Boolean) = apply { it.setWaterReminderEnabled(v) }
    fun setWaterStart(v: Int) = apply { it.setWaterReminderStartMin(v) }
    fun setWaterEnd(v: Int) = apply { it.setWaterReminderEndMin(v) }
    fun setWaterInterval(v: Int) = apply { it.setWaterReminderIntervalMin(v) }
    fun setBedtime(v: Int) = apply { it.setBedtimeMin(v) }
    fun setWaketime(v: Int) = apply { it.setWaketimeMin(v) }
    fun setBedtimeReminder(v: Boolean) = apply { it.setBedtimeReminderEnabled(v) }
    fun setWindDownLead(v: Int) = apply { it.setWindDownLeadMin(v) }
    fun setCheckInReminder(v: Boolean) = apply { it.setCheckInReminderEnabled(v) }
    fun setCheckInTime(v: Int) = apply { it.setCheckInReminderMin(v) }

    companion object {
        val Factory = VM.factory { SettingsViewModel(it) }
    }
}

@Composable
fun SettingsScreen(onNavigate: (String) -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val s = settings

    var nameDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val name = nameDraft ?: s.displayName

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                subtitle = "Set it up once; let it serve you daily.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }

        item { SectionHeader("Profile") }
        item {
            CoreCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        nameDraft = it
                        vm.setName(it)
                    },
                    label = { Text("Your name (for greetings)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item { SectionHeader("Appearance") }
        item {
            CoreCard {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to "Auto",
                            ThemeMode.DARK to "Dark",
                            ThemeMode.LIGHT to "Light",
                        ).forEach { (mode, label) ->
                            PillChip(
                                text = label,
                                selected = s.themeMode == mode,
                                onClick = { vm.setTheme(mode) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Accent color", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentChoices.forEach { (color, label) ->
                            val selected = s.accentHex.equals("#" + color.hexCode(), ignoreCase = true)
                            androidx.compose.material3.Surface(
                                onClick = { vm.setAccent("#" + color.hexCode()) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = color,
                                border = if (selected)
                                    androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
                                else null,
                                modifier = Modifier
                                    .height(44.dp)
                                    .padding(4.dp),
                            ) {}
                        }
                    }
                }
            }
        }

        item { SectionHeader("Hydration") }
        item {
            CoreCard {
                Column {
                    Text(
                        "Daily water target: ${"%.1f".format(s.waterTargetMl / 1000f)} L",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1500, 2000, 2500, 3000, 3500).forEach { target ->
                            PillChip(
                                text = "%.1f".format(target / 1000f),
                                selected = s.waterTargetMl == target,
                                onClick = { vm.setWaterTarget(target) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitch(
                        title = "Hydration reminders",
                        subtitle = "Repeat every ${s.waterReminderIntervalMin} min between " +
                            minLabel(s.waterReminderStartMin) + " and " + minLabel(s.waterReminderEndMin),
                        checked = s.waterReminderEnabled,
                        onChecked = { vm.setWaterReminder(it) },
                    )
                    if (s.waterReminderEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(60, 90, 120).forEach { interval ->
                                PillChip(
                                    text = "${interval}m",
                                    selected = s.waterReminderIntervalMin == interval,
                                    onClick = { vm.setWaterInterval(interval) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SectionHeader("Sleep") }
        item {
            CoreCard {
                Column {
                    Text(
                        "Bedtime ${minLabel(s.bedtimeMin)} • Wake ${minLabel(s.waketimeMin)}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(22 * 60, 22*60+30, 23 * 60, 23*60+30).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.bedtimeMin == time,
                                onClick = { vm.setBedtime(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5 * 60, 5*60+30, 6 * 60, 6*60+30).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.waketimeMin == time,
                                onClick = { vm.setWaketime(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitch(
                        title = "Wind-down reminder",
                        subtitle = "Fires ${s.windDownLeadMin} min before bedtime",
                        checked = s.bedtimeReminderEnabled,
                        onChecked = { vm.setBedtimeReminder(it) },
                    )
                }
            }
        }

        item { SectionHeader("Discipline") }
        item {
            CoreCard {
                SettingSwitch(
                    title = "Daily check-in reminder",
                    subtitle = "Every evening at ${minLabel(s.checkInReminderMin)}",
                    checked = s.checkInReminderEnabled,
                    onChecked = { vm.setCheckInReminder(it) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20 * 60, 21 * 60, 22 * 60).forEach { time ->
                        PillChip(
                            text = minLabel(time),
                            selected = s.checkInReminderMin == time,
                            onClick = { vm.setCheckInTime(time) },
                        )
                    }
                }
            }
        }

        item { SectionHeader("Notifications") }
        item {
            CoreCard {
                val canPost = vm.notificationHelper.canPostNotifications()
                val exact = vm.exactAlarmsAllowed
                Text(
                    if (canPost) "Notification permission: granted"
                    else "Notification permission: blocked — reminders are muted. Enable CORE in system settings.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Exact alarms: " + if (exact) "available" else
                        "restricted by system — reminders still fire, with up to a few minutes drift.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionHeader("About") }
        item {
            CoreCard {
                Text("CORE SELF MASTERY", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Build Discipline. Master Yourself.\n\nA private personal system: local-only storage, " +
                        "no accounts, no ads, no tracking, no network access.\n\nVersion 0.1.0",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

private fun minLabel(minutes: Int): String =
    String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

private fun Color.hexCode(): String =
    Integer.toHexString(toArgb()).uppercase().padStart(8, '0').takeLast(6)
