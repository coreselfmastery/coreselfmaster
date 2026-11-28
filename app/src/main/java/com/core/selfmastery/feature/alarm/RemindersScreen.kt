package com.core.selfmastery.feature.alarm

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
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
import com.core.selfmastery.core.database.entity.ReminderEntity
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

/**
 * Management UI for custom informational reminders (spec §8). Until now these
 * could only be created through the CORE AI console — this screen gives them
 * first-class create/edit/toggle/delete like every other system.
 */
class RemindersViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.reminderRepository
    private val scheduler = container.alarmScheduler

    val reminders: StateFlow<List<ReminderEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(reminder: ReminderEntity) = viewModelScope.launch {
        val id = repo.save(reminder)
        val saved = if (reminder.id == 0L) reminder.copy(id = id) else reminder
        if (saved.enabled) scheduler.scheduleReminder(saved) else scheduler.cancelReminder(saved.id)
    }

    fun toggle(reminder: ReminderEntity, enabled: Boolean) = viewModelScope.launch {
        repo.setEnabled(reminder.id, enabled)
        if (enabled) scheduler.scheduleReminder(reminder) else scheduler.cancelReminder(reminder.id)
    }

    fun delete(reminder: ReminderEntity) = viewModelScope.launch {
        repo.delete(reminder.id)
        scheduler.cancelReminder(reminder.id)
    }

    companion object {
        val Factory = VM.factory { RemindersViewModel(it) }
    }
}

@Composable
fun RemindersScreen(onNavigate: (String) -> Unit) {
    val vm: RemindersViewModel = viewModel(factory = RemindersViewModel.Factory)
    val reminders by vm.reminders.collectAsStateWithLifecycle()

    var editing by rememberSaveable { mutableStateOf<ReminderEntity?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Reminders",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                subtitle = "Informational nudges — separate from your alarms.",
                trailing = {
                    Row {
                        IconButton(onClick = { showEditor = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add reminder")
                        }
                    }
                },
            )
        }

        if (reminders.isEmpty()) {
            CoreCard(Modifier.padding(16.dp)) {
                EmptyState(
                    Icons.Outlined.NotificationsActive,
                    "No custom reminders",
                    "Create reminders for meals, study, journaling — anything that " +
                        "deserves a gentle nudge at the right time.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                items(reminders.size, key = { reminders[it].id }) { index ->
                    val reminder = reminders[index]
                    ReminderRow(
                        reminder = reminder,
                        onToggle = { vm.toggle(reminder, it) },
                        onEdit = { editing = reminder; showEditor = true },
                        onDelete = { vm.delete(reminder) },
                    )
                }
                item {
                    Text(
                        "Reminders post a notification with a snooze action; they never " +
                            "take over the screen like alarms do.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (showEditor) {
        ReminderEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { reminder ->
                vm.save(reminder)
                showEditor = false
                editing = null
            },
        )
    }
}

@Composable
private fun ReminderRow(
    reminder: ReminderEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    CoreCard(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    com.core.selfmastery.core.util.TimeUtils.minutesOfDayToLabel(reminder.minuteOfDay),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (reminder.enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline,
                )
                Text(
                    "${reminder.label}  ·  ${reminder.category}  ·  ${WeekDays.label(reminder.daysMask)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit reminder")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete reminder")
            }
            Switch(checked = reminder.enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun ReminderEditorDialog(
    initial: ReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit,
) {
    val isEdit = initial != null
    var label by rememberSaveable(initial) { mutableStateOf(initial?.label ?: "") }
    var category by rememberSaveable(initial) { mutableStateOf(initial?.category ?: "Custom") }
    var hour by rememberSaveable(initial) { mutableStateOf((initial?.minuteOfDay ?: 9 * 60) / 60) }
    var minute by rememberSaveable(initial) { mutableStateOf(((initial?.minuteOfDay ?: 9 * 60) % 60 / 5) * 5) }
    var daysMask by rememberSaveable(initial) { mutableStateOf(initial?.daysMask ?: WeekDays.EVERY_DAY) }
    var snooze by rememberSaveable(initial) { mutableStateOf(initial?.snoozeMinutes ?: 5) }
    var vibrate by rememberSaveable(initial) { mutableStateOf(initial?.vibrate ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit reminder" else "New reminder") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("What should it say?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ReminderTimeStepper(value = hour, min = 0, max = 23, onValue = { hour = it })
                    Text(":", style = MaterialTheme.typography.headlineMedium)
                    ReminderTimeStepper(value = minute, min = 0, max = 55, step = 5, onValue = { minute = it })
                }
                Spacer(Modifier.height(10.dp))

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ReminderEntity.CATEGORIES.forEach { candidate ->
                        FilterChip(
                            selected = category == candidate,
                            onClick = { category = candidate },
                            label = { Text(candidate) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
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
                    WeekDays.label(daysMask) + if (daysMask == 0) " — fires once, then turns off" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibrate", Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
                Text(
                    "Snooze: $snooze min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { if (snooze > 1) snooze-- }) { Text("− snooze") }
                    TextButton(onClick = { if (snooze < 30) snooze++ }) { Text("+ snooze") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val base = initial ?: ReminderEntity(
                    label = "",
                    minuteOfDay = hour * 60 + minute,
                )
                onSave(
                    base.copy(
                        label = label.ifBlank { category },
                        category = category,
                        minuteOfDay = (hour * 60 + minute).coerceIn(0, 1439),
                        daysMask = daysMask,
                        snoozeMinutes = snooze.coerceIn(0, 30),
                        vibrate = vibrate,
                        enabled = true,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ReminderTimeStepper(value: Int, min: Int, max: Int, step: Int = 1, onValue: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { onValue(if (value + step > max) min else value + step) }) { Text("▲") }
        Text(
            "%02d".format(value),
            style = MaterialTheme.typography.headlineMedium,
        )
        TextButton(onClick = { onValue(if (value - step < min) max else value - step) }) { Text("▼") }
    }
}
