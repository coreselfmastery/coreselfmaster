package com.core.selfmastery.feature.sleep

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.JournalRepository
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.launch

class SleepViewModel(container: AppContainer) : ViewModel() {
    val settingsRepo: SettingsRepository = container.settingsRepository
    private val journalRepo: JournalRepository = container.journalRepository

    val settings = settingsRepo.settingsFlow

    fun setChecklist(mask: Int) = viewModelScope.launch {
        settingsRepo.setSleepChecklist(TimeUtils.todayIso(), mask)
    }

    fun logSleepJournal(text: String) = viewModelScope.launch {
        if (text.isNotBlank()) {
            journalRepo.add(
                title = "Sleep journal",
                text = text,
                mood = null,
                tags = "sleep",
                kind = com.core.selfmastery.core.database.entity.JournalEntry.KIND_SLEEP,
            )
        }
    }

    companion object {
        val Factory = VM.factory { SleepViewModel(it) }
    }
}

@Composable
fun SleepScreen(onNavigate: (String) -> Unit) {
    val vm: SleepViewModel = viewModel(factory = SleepViewModel.Factory)
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())

    var journalText by rememberSaveable { mutableStateOf("") }
    val today = TimeUtils.todayIso()
    val checklistMask = if (settings.sleepChecklistDate == today) settings.sleepChecklistMask else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "SLEEP",
                title = "Sleep & recovery",
                subtitle = "Discipline is built at night.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.WELLNESS) },
            )
        }

        item {
            CoreCard(Modifier.padding(top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Bedtime ${TimeUtils.minutesOfDayToLabel(settings.bedtimeMin)}  •  Wake ${TimeUtils.minutesOfDayToLabel(settings.waketimeMin)}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            windDownSummary(settings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.SETTINGS) }) {
                    Text("Adjust schedule in settings")
                }
            }
        }

        item { SectionHeader("Wind-down routine") }
        item {
            CoreCard {
                WindDownChecklist(
                    checkedMask = checklistMask,
                    onToggle = { vm.setChecklist(it) },
                )
                Text(
                    "Resets each day. Tick what you actually did.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        item { SectionHeader("Fall asleep to") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.SOUNDCAPES) },
                    modifier = Modifier.weight(1f),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Outlined.NightsStay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text("Soundscapes", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Rain-like noise mixes with a sleep timer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.breathing("bedtime")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Outlined.SelfImprovement, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text("Bedtime breathing", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "4-in, 8-out to downshift",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            com.core.selfmastery.feature.music.ContextMusicSection(
                title = "Sleep music",
                categoryName = "Sleep",
            )
        }

        item { SectionHeader("Sleep journal") }
        item {
            CoreCard {
                Column {
                    androidx.compose.material3.OutlinedTextField(
                        value = journalText,
                        onValueChange = { journalText = it },
                        placeholder = { Text("How did you sleep? What's on your mind?") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.logSleepJournal(journalText)
                            journalText = ""
                        },
                        enabled = journalText.isNotBlank(),
                    ) { Text("Save entry") }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Note: this app does not measure sleep stages. It prepares the night and records how you felt — " +
                    "for measured sleep data, pair with a device that has sensors.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun windDownSummary(settings: AppSettings): String {
    val lead = settings.windDownLeadMin
    val windDownAt = ((settings.bedtimeMin - lead) % 1440 + 1440) % 1440
    return if (settings.bedtimeReminderEnabled) {
        "Reminder fires at ${TimeUtils.minutesOfDayToLabel(windDownAt)}, $lead min before lights out."
    } else {
        "Wind-down reminder is off. Enable it in settings."
    }
}

@Composable
private fun WindDownChecklist(checkedMask: Int, onToggle: (Int) -> Unit) {
    val items = listOf(
        "Screens off, lights low",
        "Tomorrow's top 3 tasks written",
        "Phone out of reach",
        "Teeth, face, stretch",
        "Slow breathing, 10 cycles",
    )
    Column {
        items.forEachIndexed { index, label ->
            val bit = 1 shl index
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 2.dp),
            ) {
                androidx.compose.material3.Checkbox(
                    checked = checkedMask and bit != 0,
                    onCheckedChange = { onToggle(checkedMask xor bit) },
                )
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
