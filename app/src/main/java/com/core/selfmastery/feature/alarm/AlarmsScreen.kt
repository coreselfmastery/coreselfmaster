package com.core.selfmastery.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.database.entity.AlarmChallenge
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.core.util.WeekDays
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.alarmRepository
    private val scheduler = container.alarmScheduler

    val alarms: StateFlow<List<AlarmEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(alarm: AlarmEntity) = viewModelScope.launch {
        val id = repo.save(alarm)
        scheduler.scheduleAlarm(alarm.copy(id = id))
    }

    fun toggle(alarm: AlarmEntity, enabled: Boolean) = viewModelScope.launch {
        repo.setEnabled(alarm.id, enabled)
        if (enabled) scheduler.scheduleAlarm(alarm) else scheduler.cancelAlarm(alarm.id)
    }

    fun delete(alarm: AlarmEntity) = viewModelScope.launch {
        repo.delete(alarm.id)
        scheduler.cancelAlarm(alarm.id)
    }

    /** Fires the real alarm path in 10 seconds so the owner can trust it. */
    fun test(alarm: AlarmEntity) = scheduler.scheduleAlarmTest(alarm.id, seconds = 10)

    companion object {
        val Factory = VM.factory { AlarmsViewModel(it) }
    }
}

@Composable
fun AlarmsScreen(onNavigate: (String) -> Unit) {
    val vm: AlarmsViewModel = viewModel(factory = AlarmsViewModel.Factory)
    val alarms by vm.alarms.collectAsStateWithLifecycle()

    var editing by rememberSaveable { mutableStateOf<AlarmEntity?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Alarms",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                subtitle = "Reliable wake-up with a challenge — and always a way out.",
                trailing = {
                    IconButton(onClick = { showEditor = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add alarm")
                    }
                },
            )
        }

        if (alarms.isEmpty()) {
            CoreCard(Modifier.padding(16.dp)) {
                EmptyState(
                    Icons.Outlined.Alarm,
                    "No alarms yet",
                    "Create your first wake-up alarm. Challenges keep you honest; " +
                        "the emergency stop keeps you safe.",
                )
            }
            CoreCard(Modifier.padding(horizontal = 16.dp)) {
                Text("Custom reminders", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Gentle informational nudges for meals, study, journaling and more.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.REMINDERS) }) {
                    Text("Open reminders")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, bottom = 24.dp,
                ),
            ) {
                items(alarms.size, key = { alarms[it].id }) { index ->
                    val alarm = alarms[index]
                    AlarmRow(
                        alarm = alarm,
                        onToggle = { vm.toggle(alarm, it) },
                        onEdit = { editing = alarm; showEditor = true },
                        onDelete = { vm.delete(alarm) },
                        onTest = { vm.test(alarm) },
                    )
                }
                item {
                    Text(
                        "Tap the bell on an alarm to hear it in 10 seconds. " +
                            "Alarms ring for up to 15 minutes by default and stop on their own. " +
                            "The emergency stop always works immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                item {
                    CoreCard(Modifier.padding(vertical = 6.dp)) {
                        Text("Custom reminders", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Gentle informational nudges for meals, study, journaling and more.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.REMINDERS) }) {
                            Text("Open reminders")
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { alarm ->
                vm.save(alarm)
                showEditor = false
                editing = null
            },
        )
    }
}

@Composable
private fun AlarmRow(
    alarm: AlarmEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
) {
    CoreCard(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    com.core.selfmastery.core.util.TimeUtils.formatHourMinute(alarm.hour, alarm.minute),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline,
                )
                Text(
                    buildString {
                        append(alarm.label)
                        append("  ·  ")
                        append(WeekDays.label(alarm.daysMask))
                        if (alarm.challenge != AlarmChallenge.NONE) {
                            append("  ·  ")
                            append(
                                when (alarm.challenge) {
                                    AlarmChallenge.MATH -> "math challenge"
                                    AlarmChallenge.PHRASE -> "phrase challenge"
                                    AlarmChallenge.SEQUENCE -> "sequence challenge"
                                    else -> ""
                                }
                            )
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onTest) {
                Icon(Icons.Outlined.Alarm, contentDescription = "Test this alarm in 10 seconds")
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit alarm")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete alarm")
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: AlarmEntity?,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit,
) {
    val isEdit = initial != null
    var label by rememberSaveable(initial) { mutableStateOf(initial?.label ?: "Wake up") }
    var hour by rememberSaveable(initial) { mutableStateOf(initial?.hour ?: 6) }
    var minute by rememberSaveable(initial) { mutableStateOf(initial?.minute ?: 30) }
    var daysMask by rememberSaveable(initial) { mutableStateOf(initial?.daysMask ?: WeekDays.WEEKDAYS) }
    var challenge by rememberSaveable(initial) { mutableStateOf(initial?.challenge ?: AlarmChallenge.NONE) }
    var level by rememberSaveable(initial) { mutableStateOf(initial?.challengeLevel ?: 1) }
    var snooze by rememberSaveable(initial) { mutableStateOf(initial?.snoozeMinutes ?: 9) }
    var ringMinutes by rememberSaveable(initial) { mutableStateOf(initial?.ringMinutes ?: 15) }
    var vibrate by rememberSaveable(initial) { mutableStateOf(initial?.vibrate ?: true) }
    var gradual by rememberSaveable(initial) { mutableStateOf(initial?.gradualVolume ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit alarm" else "New alarm") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                // Time picker: simple hour/minute steppers work on every screen size.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    TimeStepper(value = hour, min = 0, max = 23, onValue = { hour = it })
                    Text(":", style = MaterialTheme.typography.headlineMedium)
                    TimeStepper(value = minute, min = 0, max = 55, step = 5, onValue = { minute = it })
                }
                Spacer(Modifier.height(10.dp))

                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val dayBits = listOf(
                        WeekDays.MON to "M", WeekDays.TUE to "T", WeekDays.WED to "W",
                        WeekDays.THU to "T", WeekDays.FRI to "F", WeekDays.SAT to "S", WeekDays.SUN to "S",
                    )
                    dayBits.forEach { (bit, letter) ->
                        FilterChip(
                            selected = (daysMask and bit) != 0,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(letter) },
                        )
                    }
                }
                Text(
                    WeekDays.label(daysMask) + if (daysMask == 0) " — fires next occurrence, then turns off" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                Text("Wake-up challenge", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = challenge == AlarmChallenge.NONE,
                        onClick = { challenge = AlarmChallenge.NONE },
                        label = { Text("None") },
                    )
                    FilterChip(
                        selected = challenge == AlarmChallenge.MATH,
                        onClick = { challenge = AlarmChallenge.MATH },
                        label = { Text("Math") },
                    )
                    FilterChip(
                        selected = challenge == AlarmChallenge.PHRASE,
                        onClick = { challenge = AlarmChallenge.PHRASE },
                        label = { Text("Phrase") },
                    )
                    FilterChip(
                        selected = challenge == AlarmChallenge.SEQUENCE,
                        onClick = { challenge = AlarmChallenge.SEQUENCE },
                        label = { Text("Sequence") },
                    )
                }
                if (challenge == AlarmChallenge.MATH) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "Easy", 2 to "Medium", 3 to "Hard").forEach { (lv, name) ->
                            FilterChip(
                                selected = level == lv,
                                onClick = { level = lv },
                                label = { Text(name) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibrate", Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Gradual volume", Modifier.weight(1f))
                    Switch(checked = gradual, onCheckedChange = { gradual = it })
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Snooze: $snooze min   ·   Ring limit: $ringMinutes min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { if (snooze > 1) snooze-- }) { Text("− snooze") }
                    TextButton(onClick = { if (snooze < 30) snooze++ }) { Text("+ snooze") }
                    TextButton(onClick = { if (ringMinutes > 1) ringMinutes = (ringMinutes - 5).coerceAtLeast(1) }) { Text("− ring") }
                    TextButton(onClick = { if (ringMinutes < 60) ringMinutes += 5 }) { Text("+ ring") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val masked = if (daysMask == 0) 0 else daysMask
                onSave(
                    (initial ?: AlarmEntity(hour = hour, minute = minute)).copy(
                        label = label.ifBlank { "Alarm" },
                        hour = hour.coerceIn(0, 23),
                        minute = minute.coerceIn(0, 59),
                        daysMask = masked,
                        challenge = challenge,
                        challengeLevel = level,
                        snoozeMinutes = snooze.coerceIn(1, 30),
                        ringMinutes = ringMinutes.coerceIn(1, 60),
                        vibrate = vibrate,
                        gradualVolume = gradual,
                        enabled = true,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TimeStepper(value: Int, min: Int, max: Int, step: Int = 1, onValue: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { onValue(if (value + step > max) min else value + step) }) { Text("▲") }
        Text(
            "%02d".format(value),
            style = MaterialTheme.typography.headlineMedium,
        )
        TextButton(onClick = { onValue(if (value - step < min) max else value - step) }) { Text("▼") }
    }
}
