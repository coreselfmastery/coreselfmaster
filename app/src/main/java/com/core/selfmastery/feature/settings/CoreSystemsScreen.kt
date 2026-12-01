package com.core.selfmastery.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.core.voice.VoiceLanguages
import com.core.selfmastery.core.voice.VoicePreset
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * CORE SYSTEMS — every switch that was previously buried in the data layer
 * with no way to reach it. Voice assistant tuning + voiceprint enrollment,
 * online AI providers, app lock, browser privacy, cloud sync, MCP tools and
 * the time-aware automation engine. If a feature exists, its switch lives
 * here.
 */
class CoreSystemsViewModel(private val container: AppContainer) : ViewModel() {
    val repo: SettingsRepository = container.settingsRepository

    /** One-shot status line for sync / MCP / voiceprint actions. */
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    fun say(text: String) {
        _status.value = text
    }

    fun set(block: suspend (SettingsRepository) -> Unit) = viewModelScope.launch {
        block(repo)
    }

    // --- Voice actions ---------------------------------------------------

    fun speakPreset(preset: VoicePreset, languageTag: String) = viewModelScope.launch {
        val s = repo.settingsFlow.first()
        repo.setVoicePreset(preset.name)
        repo.setVoiceLanguage(languageTag)
        container.coreVoice.configure(true, preset, languageTag)
        container.coreVoice.speakCue("This is CORE. Deep, direct, and on this phone.")
    }

    fun enrollVoicePrint(sampleSeconds: Float = 4f, onDone: () -> Unit) = viewModelScope.launch {
        val ctx = container.context
        val granted = ContextCompat.checkSelfPermission(
            ctx, Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _status.value = "Microphone permission is needed first — allow it once, then try again."
            return@launch
        }
        _status.value = "Recording your voice… speak normally."
        runCatching {
            val pitches = container.voicePrintRecorder.recordPitches(sampleSeconds)
            val profile = com.core.selfmastery.core.voice.VoicePrintAnalyzer.buildProfile(pitches)
                ?: error("not enough clear voice in the sample")
            container.voicePrintStore.save(profile)
            _status.value = "Voiceprint locked in — CORE now answers only your pitch."
        }.onFailure {
            _status.value = "Enrollment failed: ${it.message ?: "try again in a quieter spot"}"
        }
        onDone()
    }

    fun clearVoicePrint() = viewModelScope.launch {
        container.voicePrintStore.clear()
        _status.value = "Voiceprint cleared."
    }

    // --- Sync / MCP ------------------------------------------------------

    fun syncNow() = viewModelScope.launch {
        _status.value = "Pushing encrypted backup…"
        _status.value = runCatching {
            when (val r = container.cloudSync.push()) {
                is com.core.selfmastery.core.sync.SyncResult.Up ->
                    "Pushed ${(r.bytes / 1024).coerceAtLeast(1)} KB (encrypted) to your storage."
                is com.core.selfmastery.core.sync.SyncResult.Fail ->
                    "Sync failed: ${r.reason}"
                else -> "Pushed."
            }
        }.getOrElse { "Sync failed: ${it.message ?: "unknown error"}" }
    }

    fun testMcp() = viewModelScope.launch {
        _status.value = "Contacting MCP server…"
        _status.value = runCatching {
            val tools = container.mcpClient.listTools()
            if (tools.isEmpty()) "Connected — no tools exposed by the server."
            else "Connected — ${tools.size} tool(s): ${tools.take(4).joinToString { it.name }}"
        }.getOrElse { "MCP failed: ${it.message ?: "check URL and token"}" }
    }

    companion object {
        val Factory = VM.factory { CoreSystemsViewModel(it) }
    }
}

private val AI_PROVIDERS = listOf("LOCAL", "GEMINI", "GROK", "ZAI", "CUSTOM")

@Composable
fun CoreSystemsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: CoreSystemsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = CoreSystemsViewModel.Factory,
    )
    val container = remember {
        (context.applicationContext as com.core.selfmastery.CoreApp).container
    }
    val s by vm.repo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val status by vm.status.collectAsStateWithLifecycle()
    val voice = LocalCoreVoice.current
    val scope = rememberCoroutineScope()

    var recording by remember { mutableStateOf(false) }
    var apiKeyGemini by remember { mutableStateOf("") }
    var apiKeyGrok by remember { mutableStateOf("") }
    var apiKeyZai by remember { mutableStateOf("") }
    var apiKeyCustom by remember { mutableStateOf("") }
    var customBaseUrl by remember { mutableStateOf("") }
    var syncUrl by remember { mutableStateOf("") }
    var syncToken by remember { mutableStateOf("") }
    var mcpUrl by remember { mutableStateOf("") }
    var mcpToken by remember { mutableStateOf("") }

    // Pre-fill the secret fields once with stored values (kept in memory only).
    LaunchedEffect(Unit) {
        val cur = vm.repo.settingsFlow.first()
        apiKeyGemini = cur.aiApiKeyGemini
        apiKeyGrok = cur.aiApiKeyGrok
        apiKeyZai = cur.aiApiKeyZai
        apiKeyCustom = cur.aiApiKeyCustom
        customBaseUrl = cur.aiCustomBaseUrl
        syncUrl = cur.syncUrl
        syncToken = cur.syncToken
        mcpUrl = cur.mcpUrl
        mcpToken = cur.mcpToken
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "SETTINGS • SYSTEMS",
                title = "CORE systems",
                subtitle = "Every switch that runs the assistant, the vault lock, the AI providers, cloud sync and automation — in one honest place.",
                onBack = onBack,
            )
        }

        status?.let { text ->
            item {
                CoreCard(Modifier.padding(top = 8.dp)) {
                    Text(text, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // --------------------------------------------------------------
        // Voice assistant
        // --------------------------------------------------------------
        item { SectionHeader("Voice assistant") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.GraphicEq, size = 40.dp)
                    Text("How CORE sounds and listens", style = MaterialTheme.typography.titleMedium)
                }
                Text("Voice preset", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoicePreset.entries.forEach { preset ->
                        androidx.compose.material3.FilterChip(
                            selected = s.voicePreset == preset.name,
                            onClick = { vm.speakPreset(preset, s.voiceLanguage) },
                            label = { Text(preset.label) },
                        )
                    }
                }
                Text("Speaking language", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceLanguages.CHOICES.take(9).forEach { (tag, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = s.voiceLanguage == tag,
                            onClick = { vm.speakPreset(VoicePreset.fromName(s.voicePreset), tag) },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Listening language (voice input)", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceLanguages.CHOICES.take(9).forEach { (tag, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = s.voiceInputLanguage == tag,
                            onClick = { vm.set { it.setVoiceInputLanguage(tag) } },
                            label = { Text(label) },
                        )
                    }
                }
                SettingSwitch(
                    title = "Continuous conversation",
                    subtitle = "CORE keeps listening after each answer and you can interrupt it mid-sentence (barge-in). Say \"stop\" any time to silence it.",
                    checked = s.voiceContinuous,
                    onChecked = { enabled -> vm.set { it.setVoiceContinuous(enabled) } },
                )
                SettingSwitch(
                    title = "Voiceprint lock",
                    subtitle = "A spoken line only executes when its pitch matches your enrolled voice. Out of 100 people talking at the phone, only you move CORE.",
                    checked = s.assistantVoicePrint,
                    onChecked = { enabled -> vm.set { it.setAssistantVoicePrint(enabled) } },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            recording = true
                            vm.enrollVoicePrint { recording = false }
                        },
                        enabled = !recording,
                    ) {
                        if (recording) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.width(18.dp).height(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Record my voice (4s)")
                        }
                    }
                    OutlinedButton(onClick = { vm.clearVoicePrint() }) { Text("Clear") }
                }
                SettingSwitch(
                    title = "Wake word greeting",
                    subtitle = "When voice mode opens, CORE greets you first.",
                    checked = s.assistantWakeWord,
                    onChecked = { enabled -> vm.set { it.setAssistantWakeWord(enabled) } },
                )
            }
        }

        // --------------------------------------------------------------
        // Online AI providers
        // --------------------------------------------------------------
        item { SectionHeader("AI providers (opt-in)") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Psychology, size = 40.dp)
                    Text("Big brain when online, tiny model offline", style = MaterialTheme.typography.titleMedium)
                }
                SettingSwitch(
                    title = "Enable online AI",
                    subtitle = "Actions always run on-device; conversation goes to the provider you pick. Traffic goes straight from this phone to the endpoint — no proxy, no analytics.",
                    checked = s.aiOnlineEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setAiOnlineEnabled(enabled) } },
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AI_PROVIDERS.forEach { p ->
                        androidx.compose.material3.FilterChip(
                            selected = s.aiProvider == p,
                            onClick = { vm.set { it.setAiProvider(p) } },
                            label = {
                                Text(
                                    when (p) {
                                        "LOCAL" -> "On-device"
                                        "GEMINI" -> "Gemini"
                                        "GROK" -> "Grok"
                                        "ZAI" -> "Z.ai"
                                        else -> "Custom"
                                    },
                                )
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = apiKeyGemini,
                    onValueChange = { apiKeyGemini = it; scope.launch { } },
                    label = { Text("Gemini API key (AI Studio)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = apiKeyGrok,
                    onValueChange = { apiKeyGrok = it },
                    label = { Text("Grok API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = apiKeyZai,
                    onValueChange = { apiKeyZai = it },
                    label = { Text("Z.ai API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = apiKeyCustom,
                    onValueChange = { apiKeyCustom = it },
                    label = { Text("Custom OpenAI-compatible key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customBaseUrl,
                    onValueChange = { customBaseUrl = it },
                    label = { Text("Custom base URL (https://…/v1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Monthly request cap",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0, 100, 300, 1000).forEach { cap ->
                        androidx.compose.material3.FilterChip(
                            selected = s.aiMonthlyLimitRequests == cap,
                            onClick = { vm.set { it.setAiMonthlyLimitRequests(cap) } },
                            label = { Text(if (cap == 0) "No cap" else "$cap/mo") },
                        )
                    }
                }
                Button(onClick = {
                    vm.set {
                        it.setAiApiKeyGemini(apiKeyGemini.trim())
                        it.setAiApiKeyGrok(apiKeyGrok.trim())
                        it.setAiApiKeyZai(apiKeyZai.trim())
                        it.setAiApiKeyCustom(apiKeyCustom.trim())
                        it.setAiCustomBaseUrl(customBaseUrl.trim())
                    }
                    vm.say("Keys saved — provider set to ${s.aiProvider}.")
                }) { Text("Save keys") }
            }
        }

        // --------------------------------------------------------------
        // Security
        // --------------------------------------------------------------
        item { SectionHeader("Security") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Lock, size = 40.dp)
                    Text("App lock", style = MaterialTheme.typography.titleMedium)
                }
                SettingSwitch(
                    title = "Lock CORE with biometrics",
                    subtitle = "Fingerprint or face is required each time the app opens. The vault also has its own lock inside.",
                    checked = s.appLockEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setAppLockEnabled(enabled) } },
                )
            }
        }

        // --------------------------------------------------------------
        // Browser privacy
        // --------------------------------------------------------------
        item { SectionHeader("Browser privacy") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Language, size = 40.dp)
                    Text("In-app browser defaults", style = MaterialTheme.typography.titleMedium)
                }
                SettingSwitch(
                    title = "Ad-block",
                    subtitle = "Known ad/tracker hosts never get a request out of the phone.",
                    checked = s.browserAdBlock,
                    onChecked = { enabled -> vm.set { repo -> repo.setBrowserAdBlock(enabled) } },
                )
                SettingSwitch(
                    title = "Do-Not-Track",
                    subtitle = "Sends the DNT header with every navigation.",
                    checked = s.browserDoNotTrack,
                    onChecked = { enabled -> vm.set { repo -> repo.setBrowserDoNotTrack(enabled) } },
                )
                SettingSwitch(
                    title = "Block third-party cookies",
                    subtitle = "Cross-site cookies are rejected by default.",
                    checked = s.browserBlockThirdPartyCookies,
                    onChecked = { enabled -> vm.set { repo -> repo.setBrowserBlockThirdPartyCookies(enabled) } },
                )
                Text(
                    "CORE Shield (Toolbox) extends this to every app system-wide via the built-in VPN.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --------------------------------------------------------------
        // Cloud sync
        // --------------------------------------------------------------
        item { SectionHeader("Encrypted cloud sync") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Sync, size = 40.dp)
                    Text("Backup on your own storage", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "WebDAV (Nextcloud, Synology, any server) or a private GitHub Gist. " +
                        "The backup is encrypted with your passphrase before it ever leaves the phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = syncUrl,
                    onValueChange = { syncUrl = it },
                    label = { Text("WebDAV URL or Gist id") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = syncToken,
                    onValueChange = { syncToken = it },
                    label = { Text("Password / token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingSwitch(
                    title = "Automatic daily push",
                    subtitle = "Encrypts and uploads once a day when the app is open.",
                    checked = s.syncAutoEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setSyncAutoEnabled(enabled) } },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        vm.set {
                            it.setSyncUrl(syncUrl.trim())
                            it.setSyncToken(syncToken.trim())
                        }
                        vm.syncNow()
                    }) { Text("Save & sync now") }
                    if (s.syncLastAt > 0) {
                        Text(
                            "Last: " + java.text.DateFormat.getDateTimeInstance()
                                .format(java.util.Date(s.syncLastAt)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }

        // --------------------------------------------------------------
        // MCP tools
        // --------------------------------------------------------------
        item { SectionHeader("MCP tool server") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Tune, size = 40.dp)
                    Text("Model Context Protocol", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Connect CORE to your own MCP server and it can call your tools " +
                        "(smart home, scripts, anything you expose).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = mcpUrl,
                    onValueChange = { mcpUrl = it },
                    label = { Text("MCP endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = mcpToken,
                    onValueChange = { mcpToken = it },
                    label = { Text("Bearer token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        vm.set {
                            it.setMcpUrl(mcpUrl.trim())
                            it.setMcpToken(mcpToken.trim())
                        }
                        vm.testMcp()
                    }) { Text("Save & test") }
                }
            }
        }

        // --------------------------------------------------------------
        // Automation
        // --------------------------------------------------------------
        item { SectionHeader("Time-aware automation") }
        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.RocketLaunch, size = 40.dp)
                    Text("The engines that act on the clock", style = MaterialTheme.typography.titleMedium)
                }
                SettingSwitch(
                    title = "Chrono nudges",
                    subtitle = "Every 3 hours CORE speaks a time-appropriate move built from your real numbers.",
                    checked = s.chronoNudgesEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setChronoNudgesEnabled(enabled) } },
                )
                SettingSwitch(
                    title = "Charging announcements",
                    subtitle = "Says when the phone is charging and when the battery is full — unplug at full to protect it.",
                    checked = s.chargeAlertsEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setChargeAlertsEnabled(enabled) } },
                )
                SettingSwitch(
                    title = "Battery butler",
                    subtitle = "Low-battery advice woven into briefings and nudges.",
                    checked = s.batteryButlerEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setBatteryButlerEnabled(enabled) } },
                )
                SettingSwitch(
                    title = "Auto workout music",
                    subtitle = "Training session starts — your library starts with it.",
                    checked = s.autoWorkoutMusic,
                    onChecked = { enabled -> vm.set { repo -> repo.setAutoWorkoutMusic(enabled) } },
                )
                SettingSwitch(
                    title = "Nightly goals check",
                    subtitle = "One notification with every open target — and a MANDATORY MAKE-UP DAY warning when a 3-day chain was broken.",
                    checked = s.goalsReminderEnabled,
                    onChecked = { enabled -> vm.set { repo -> repo.setGoalsReminderEnabled(enabled) } },
                )
                Text(
                    "Goals check time",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(19 * 60 + 30, 20 * 60 + 30, 21 * 60 + 30, 22 * 60).forEach { min ->
                        androidx.compose.material3.FilterChip(
                            selected = s.goalsReminderMin == min,
                            onClick = { vm.set { it.setGoalsReminderMin(min) } },
                            label = { Text("%d:%02d".format(min / 60, min % 60)) },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
        item {
            TextButton(onClick = onBack) { Text("Done") }
        }
    }
}
