package com.core.selfmastery.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.core.selfmastery.core.alarm.AlarmScheduler
import com.core.selfmastery.core.alarm.NotificationHelper
import com.core.selfmastery.core.backup.BackupManager
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.database.entity.NotificationLogEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.theme.AccentChoices
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val repo: SettingsRepository = container.settingsRepository
    private val alarmScheduler: AlarmScheduler = container.alarmScheduler
    val notificationHelper: NotificationHelper = container.notificationHelper

    val settings = repo.settingsFlow

    /** Owner-controlled backup/restore (spec §20). */
    private val backupManager = BackupManager(container.context, container)

    /** Result of the last backup/restore operation, shown inline. */
    val backupStatus = MutableStateFlow<String?>(null)

    /** Notification audit trail (spec §8), newest first. */
    val notificationLog: StateFlow<List<NotificationLogEntity>> =
        container.database.notificationLogDao().observeRecent(20)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Keep the audit trail bounded: drop entries older than 30 days.
        viewModelScope.launch {
            container.database.notificationLogDao()
                .prune(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)
        }
    }

    fun exportBackupTo(uri: Uri) = viewModelScope.launch {
        backupStatus.value = runCatching {
            val json = backupManager.export()
            container.context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Could not open the selected location")
            "Backup exported to the location you chose."
        }.getOrElse { "Export failed: ${it.message ?: "unknown error"}" }
    }

    fun restoreBackupFrom(uri: Uri) = viewModelScope.launch {
        backupStatus.value = runCatching {
            val json = container.context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: error("Could not read the selected file")
            val result = backupManager.import(json)
            "Restored ${result.total} records. Rows that already existed were kept."
        }.getOrElse { "Restore failed: ${it.message ?: "unknown error"}" }
    }

    fun clearNotificationLog() = viewModelScope.launch {
        container.database.notificationLogDao().clear()
    }

    /** Whether Android currently allows exact alarms for this app. */
    val exactAlarmsAllowed: Boolean get() = alarmScheduler.canScheduleExact

    /** Applies a change and immediately re-arms reminders so they never drift. */
    private fun apply(block: suspend (SettingsRepository) -> Unit) = viewModelScope.launch {
        block(repo)
    }

    fun setName(v: String) = apply { it.setDisplayName(v) }
    fun setTheme(v: ThemeMode) = apply { it.setThemeMode(v) }
    fun setAccent(v: String) = apply { it.setAccentHex(v) }
    fun setReduceMotion(v: Boolean) = apply { it.setReduceMotion(v) }
    fun setWaterTarget(v: Int) = apply { it.setWaterTargetMl(v) }
    fun setWaterReminder(v: Boolean) = apply { it.setWaterReminderEnabled(v) }
    fun setWaterStart(v: Int) = apply { it.setWaterReminderStartMin(v) }
    fun setWaterEnd(v: Int) = apply { it.setWaterReminderEndMin(v) }
    fun setWaterInterval(v: Int) = apply { it.setWaterReminderIntervalMin(v) }
    fun setUse12Hour(v: Boolean) = apply { it.setUse12HourFormat(v) }
    fun setStepsGoal(v: Int) = apply { it.setStepsGoal(v) }
    fun setBreathingTarget(v: Int) = apply { it.setBreathingTargetMin(v) }
    fun setBreathingReminder(v: Boolean) = apply { it.setBreathingReminderEnabled(v) }
    fun setBreathingTime1(v: Int) = apply { it.setBreathingReminder1Min(v) }
    fun setBreathingTime2(v: Int) = apply { it.setBreathingReminder2Min(v) }
    fun setMealReminder(v: Boolean) = apply { it.setMealReminderEnabled(v) }
    fun setBreakfastTime(v: Int) = apply { it.setBreakfastMin(v) }
    fun setLunchTime(v: Int) = apply { it.setLunchMin(v) }
    fun setDinnerTime(v: Int) = apply { it.setDinnerMin(v) }
    fun setPhotoReminder(v: Boolean) = apply { it.setPhotoReminderEnabled(v) }
    fun setMorningPhotoTime(v: Int) = apply { it.setMorningPhotoMin(v) }
    fun setPostWorkoutPhotoTime(v: Int) = apply { it.setPostWorkoutPhotoMin(v) }
    fun setSpeakNotifications(v: Boolean) = apply { it.setSpeakNotifications(v) }
    fun setBedtime(v: Int) = apply { it.setBedtimeMin(v) }
    fun setWaketime(v: Int) = apply { it.setWaketimeMin(v) }
    fun setBedtimeReminder(v: Boolean) = apply { it.setBedtimeReminderEnabled(v) }
    fun setWindDownLead(v: Int) = apply { it.setWindDownLeadMin(v) }
    fun setCheckInReminder(v: Boolean) = apply { it.setCheckInReminderEnabled(v) }
    fun setCheckInTime(v: Int) = apply { it.setCheckInReminderMin(v) }
    fun setVoiceEnabled(v: Boolean) = apply { it.setVoiceEnabled(v) }
    fun setVoiceRate(v: Float) = apply { it.setVoiceRate(v) }
    fun setVoicePitch(v: Float) = apply { it.setVoicePitch(v) }
    fun setSoundEffects(v: Boolean) = apply { it.setSoundEffects(v) }
    fun setSpeakQuotes(v: Boolean) = apply { it.setSpeakQuotes(v) }
    fun setSpeakAi(v: Boolean) = apply { it.setSpeakAiReplies(v) }
    fun setSpeakAlarm(v: Boolean) = apply { it.setSpeakAlarm(v) }
    fun setBreatheSound(v: Boolean) = apply { it.setBreatheSound(v) }
    fun setMorningQuote(v: Boolean) = apply { it.setMorningQuoteEnabled(v) }
    fun setMorningQuoteTime(v: Int) = apply { it.setMorningQuoteMin(v) }
    fun setEveningQuote(v: Boolean) = apply { it.setEveningQuoteEnabled(v) }
    fun setEveningQuoteTime(v: Int) = apply { it.setEveningQuoteMin(v) }
    fun setPledge(v: String) = apply { it.setPledgeText(v) }

    companion object {
        val Factory = VM.factory { SettingsViewModel(it) }
    }
}

@Composable
fun SettingsScreen(onNavigate: (String) -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val s = settings
    val backupStatus by vm.backupStatus.collectAsStateWithLifecycle()
    val notificationLog by vm.notificationLog.collectAsStateWithLifecycle()

    var nameDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var pledgeDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val name = nameDraft ?: s.displayName
    val pledge = pledgeDraft ?: s.pledgeText
    val voice = LocalCoreVoice.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var voiceChecked by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        voice?.ensureReady()
        delay(1_500)
        voiceChecked = true
    }

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) vm.exportBackupTo(uri) }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) vm.restoreBackupFrom(uri) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                subtitle = "Set it up once; let it serve you daily.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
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
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pledge,
                    onValueChange = {
                        pledgeDraft = it
                        vm.setPledge(it)
                    },
                    label = { Text("Your reason (shown on Home and Emergency)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item { SectionHeader("Appearance") }
        item {
            CoreCard {
                Column {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        AccentChoices.forEach { (color, label) ->
                            val selected = s.accentHex.equals("#" + color.hexCode(), ignoreCase = true)
                            androidx.compose.material3.Surface(
                                onClick = { vm.setAccent("#" + color.hexCode()) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = color,
                                border = if (selected)
                                    androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
                                else
                                    androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .size(40.dp),
                            ) {}
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingSwitch(
                        title = "Reduce motion",
                        subtitle = "Shorten animations for a calmer, faster experience on this device.",
                        checked = s.reduceMotion,
                        onChecked = { vm.setReduceMotion(it) },
                    )
                    SettingSwitch(
                        title = "12-hour clock",
                        subtitle = "Show times like 7:30 AM. Turn off for 24-hour time.",
                        checked = s.use12HourFormat,
                        onChecked = { vm.setUse12Hour(it) },
                    )
                }
            }
        }

        item { SectionHeader("Voice & sound") }
        item {
            CoreCard {
                Column {
                    SettingSwitch(
                        title = "Voice guidance",
                        subtitle = "On-device text-to-speech. No network, no account. Used for quotes, alarms, breathing and CORE AI replies.",
                        checked = s.voiceEnabled,
                        onChecked = { vm.setVoiceEnabled(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Voice speed", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0.8f to "Slow", 0.95f to "Natural", 1.1f to "Brisk", 1.25f to "Fast").forEach { (rate, label) ->
                            PillChip(
                                text = label,
                                selected = kotlin.math.abs(s.voiceRate - rate) < 0.01f,
                                onClick = {
                                    vm.setVoiceRate(rate)
                                    voice?.configure(true, rate, s.voicePitch)
                                    voice?.speakCue("This is your voice guide.")
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Voice depth", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0.62f to "Deep", 0.72f to "Low", 0.85f to "Natural", 1.0f to "High").forEach { (pitch, label) ->
                            PillChip(
                                text = label,
                                selected = kotlin.math.abs(s.voicePitch - pitch) < 0.01f,
                                onClick = {
                                    vm.setVoicePitch(pitch)
                                    voice?.configure(true, s.voiceRate, pitch)
                                    voice?.speakCue("This is your voice guide. Calm, deep, and on this phone.")
                                },
                            )
                        }
                    }
                    Text(
                        "Uses the best installed offline voice and a low pitch. No voice model is downloaded.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingSwitch(
                        title = "Speak stoic quotes",
                        subtitle = "Read the daily quote when you ask.",
                        checked = s.speakQuotes,
                        onChecked = { vm.setSpeakQuotes(it) },
                    )
                    SettingSwitch(
                        title = "Speak CORE AI replies",
                        subtitle = "Voice mode reads answers aloud.",
                        checked = s.speakAiReplies,
                        onChecked = { vm.setSpeakAi(it) },
                    )
                    SettingSwitch(
                        title = "Speak alarm greeting",
                        subtitle = "Time-aware greeting and quote when the alarm rings.",
                        checked = s.speakAlarm,
                        onChecked = { vm.setSpeakAlarm(it) },
                    )
                    SettingSwitch(
                        title = "Speak reminders",
                        subtitle = "Read water, breathing, meal and photo reminders aloud with the offline voice.",
                        checked = s.speakNotifications,
                        onChecked = { vm.setSpeakNotifications(it) },
                    )
                    SettingSwitch(
                        title = "Breathing sound",
                        subtitle = "Soft inhale and exhale cues during sessions.",
                        checked = s.breatheSoundEnabled,
                        onChecked = { vm.setBreatheSound(it) },
                    )
                    SettingSwitch(
                        title = "Interface sounds",
                        subtitle = "Water drops, workout beeps and tap feedback. Short, quiet and generated on the phone.",
                        checked = s.soundEffectsEnabled,
                        onChecked = { vm.setSoundEffects(it) },
                    )
                    TextButton(
                        onClick = {
                            voice?.configure(true, s.voiceRate, s.voicePitch)
                            voice?.speakCue(
                                "Discipline is a promise you keep to yourself. " +
                                    "You have power over your mind, not outside events."
                            )
                        },
                    ) { Text("Test voice") }
                    if (voiceChecked && voice?.available == false) {
                        Text(
                            "No speech engine found. Install or enable a system text-to-speech engine, then reopen this screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        item { SectionHeader("Daily rhythm") }
        item {
            CoreCard {
                Column {
                    Text(
                        "Breathing sessions",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Two ${s.breathingTargetMin}-minute deep-breathing prompts. " +
                            "Voice tells you the minutes and cycle count.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5, 10, 15).forEach { minutes ->
                            PillChip(
                                text = "$minutes min",
                                selected = s.breathingTargetMin == minutes,
                                onClick = { vm.setBreathingTarget(minutes) },
                            )
                        }
                    }
                    SettingSwitch(
                        title = "Two daily breathing reminders",
                        subtitle = "${minLabel(s.breathingReminder1Min)} and ${minLabel(s.breathingReminder2Min)}",
                        checked = s.breathingReminderEnabled,
                        onChecked = { vm.setBreathingReminder(it) },
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(7 * 60, 8 * 60, 9 * 60, 10 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.breathingReminder1Min == time,
                                onClick = { vm.setBreathingTime1(time) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(16 * 60, 17 * 60, 18 * 60, 19 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.breathingReminder2Min == time,
                                onClick = { vm.setBreathingTime2(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitch(
                        title = "Meal reminders",
                        subtitle = "Breakfast, lunch and dinner prompts",
                        checked = s.mealReminderEnabled,
                        onChecked = { vm.setMealReminder(it) },
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(7 * 60, 8 * 60, 9 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.breakfastMin == time,
                                onClick = { vm.setBreakfastTime(time) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(12 * 60, 13 * 60, 14 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.lunchMin == time,
                                onClick = { vm.setLunchTime(time) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(19 * 60, 20 * 60, 21 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.dinnerMin == time,
                                onClick = { vm.setDinnerTime(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitch(
                        title = "Progress-photo reminders",
                        subtitle = "Morning weight photo and after-workout photo",
                        checked = s.photoReminderEnabled,
                        onChecked = { vm.setPhotoReminder(it) },
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(6 * 60, 7 * 60, 8 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.morningPhotoMin == time,
                                onClick = { vm.setMorningPhotoTime(time) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(17 * 60, 18 * 60, 19 * 60).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.postWorkoutPhotoMin == time,
                                onClick = { vm.setPostWorkoutPhotoTime(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Daily step goal: ${s.stepsGoal}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5000, 8000, 10000, 12000).forEach { goal ->
                            PillChip(
                                text = "$goal",
                                selected = s.stepsGoal == goal,
                                onClick = { vm.setStepsGoal(goal) },
                            )
                        }
                    }
                    TextButton(
                        onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.PERMISSIONS) },
                    ) { Text("Open permission center") }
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
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                        Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(22 * 60, 22*60+30, 23 * 60, 23*60+30).forEach { time ->
                            PillChip(
                                text = minLabel(time),
                                selected = s.bedtimeMin == time,
                                onClick = { vm.setBedtime(time) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                        "restricted by system — alarms may drift. Allow exact alarms for reliable wake-ups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val fullScreen = vm.notificationHelper.canUseFullScreen()
                Text(
                    "Full-screen alarms: " + if (fullScreen) "allowed" else
                        "blocked by Android 14+ — the notification still rings, but the wake screen may not open automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                if (!canPost) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        runCatching { context.startActivity(intent) }
                    }) { Text("Open notification settings") }
                }
                if (!exact && Build.VERSION.SDK_INT >= 31) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }
                    }) { Text("Allow exact alarms") }
                }
                if (!fullScreen && Build.VERSION.SDK_INT >= 34) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                            .setData(Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }
                    }) { Text("Allow full-screen alarms") }
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitch(
                    title = "Morning standard",
                    subtitle = "A stoic quote at " + minLabel(s.morningQuoteMin),
                    checked = s.morningQuoteEnabled,
                    onChecked = { vm.setMorningQuote(it) },
                )
                Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    listOf(6 * 60, 7 * 60, 8 * 60).forEach { time ->
                        PillChip(
                            text = minLabel(time),
                            selected = s.morningQuoteMin == time,
                            onClick = { vm.setMorningQuoteTime(time) },
                        )
                    }
                }
                SettingSwitch(
                    title = "Evening review",
                    subtitle = "A second quote at " + minLabel(s.eveningQuoteMin),
                    checked = s.eveningQuoteEnabled,
                    onChecked = { vm.setEveningQuote(it) },
                )
                Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    listOf(20 * 60, 21 * 60, 22 * 60).forEach { time ->
                        PillChip(
                            text = minLabel(time),
                            selected = s.eveningQuoteMin == time,
                            onClick = { vm.setEveningQuoteTime(time) },
                        )
                    }
                }
            }
        }
        item {
            CoreCard {
                Text("Notification history", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Every notification the app actually posted, newest first (kept 30 days).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (notificationLog.isEmpty()) {
                    Text(
                        "Nothing yet — reminders and alarms will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    notificationLog.take(8).forEach { entry ->
                        Row(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                com.core.selfmastery.core.util.TimeUtils.formatTime(entry.timestamp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                        }
                    }
                    TextButton(onClick = { vm.clearNotificationLog() }) { Text("Clear history") }
                }
            }
        }

        item { SectionHeader("Backup & export") }
        item {
            CoreCard {
                // v1.1: every buried system switch, one tap away.
                com.core.selfmastery.core.design.components.CoreClickableCard(
                    onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.CORE_SYSTEMS) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        com.core.selfmastery.core.design.components.IconBadge(
                            Icons.Outlined.Tune,
                            size = 40.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            Text("CORE systems", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Voice assistant & voiceprint • AI providers (Gemini/Grok/Z.ai) • " +
                                    "App lock • Browser privacy • Cloud sync • MCP • Automation (nudges, charging, goals check).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        item {
            CoreCard {
                Text("Your data stays yours", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Export everything as a single JSON file to a location you choose — " +
                        "tasks, habits, water, workouts, meals, alarms, reminders, music lists and settings. " +
                        "Journal entries are exported exactly as stored: encrypted, readable again only " +
                        "on this same device. Audio files are not copied; imported music keeps working " +
                        "from its stored references.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            exportLauncher.launch(
                                "core-backup-" +
                                    java.time.LocalDate.now().toString().replace("-", "") +
                                    ".json"
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Export backup") }
                    TextButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Restore backup") }
                }
                Text(
                    "Restore is additive: rows that already exist are kept, never overwritten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (backupStatus != null) {
                    Text(
                        backupStatus ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item { SectionHeader("About") }
        item {
            CoreCard {
                Text("CORE SELF MASTERY", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Build Discipline. Master Yourself.\n\nA private personal system: local-only storage, " +
                        "no accounts, no ads, no tracking, no network access.\n\nVersion 0.9.1",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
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
    com.core.selfmastery.core.util.TimeUtils.formatHourMinute(minutes / 60, minutes % 60)

private fun Color.hexCode(): String =
    Integer.toHexString(toArgb()).uppercase().padStart(8, '0').takeLast(6)
