package com.core.selfmastery.feature.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.JournalPrompts
import com.core.selfmastery.core.data.JournalRepository
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JournalViewModel(
    container: AppContainer,
    private val appContext: android.content.Context,
) : ViewModel() {
    private val repo: JournalRepository = container.journalRepository
    private val settings = container.settingsRepository

    val entries: StateFlow<List<JournalEntry>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lockEnabled: StateFlow<Boolean> = settings.settingsFlow
        .map { it.journalLockEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setLockEnabled(enabled: Boolean) = viewModelScope.launch {
        settings.setJournalLockEnabled(enabled)
    }

    fun add(title: String?, text: String, kind: String, mood: Int?) = viewModelScope.launch {
        repo.add(title, text, mood, kind, kind)
    }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    /** Whether the device can authenticate with biometrics or device credential. */
    fun canAuthenticate(): Boolean {
        val manager = androidx.biometric.BiometricManager.from(appContext)
        return manager.canAuthenticate(
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
    }

    companion object {
        val Factory = VM.factory { JournalViewModel(it, it.context) }
    }
}

@Composable
fun JournalScreen(onNavigate: (String) -> Unit) {
    val vm: JournalViewModel = viewModel(factory = JournalViewModel.Factory)
    val toast = com.core.selfmastery.core.design.components.rememberCoreToast()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val lockEnabled by vm.lockEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Lock gate: when enabled, journal content stays hidden until unlocked.
    var unlocked by rememberSaveable { mutableStateOf(false) }
    val needsUnlock = lockEnabled && !unlocked

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newText by rememberSaveable { mutableStateOf("") }
    var newKind by rememberSaveable { mutableStateOf(JournalEntry.KIND_JOURNAL) }
    var newMood by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    val prompt = remember { JournalPrompts.forDate() }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                ScreenHeader(
                    eyebrow = "JOURNAL",
                    title = "Private journal",
                    subtitle = "Written by you, for you. Encrypted on this device.",
                    onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) },
                    trailing = {
                        Row {
                            IconButton(onClick = {
                                if (vm.canAuthenticate()) vm.setLockEnabled(!lockEnabled)
                            }) {
                                Icon(
                                    if (lockEnabled) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                    contentDescription = if (lockEnabled) "Disable biometric lock" else "Enable biometric lock",
                                    tint = if (lockEnabled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
            }

            if (needsUnlock) {
                CoreCard(Modifier.padding(16.dp)) {
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Journal locked", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Entries are encrypted and hidden until you unlock with your fingerprint or device credential.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                            val prompt = androidx.biometric.BiometricPrompt(
                                context as androidx.fragment.app.FragmentActivity,
                                executor,
                                object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                                        unlocked = true
                                    }
                                },
                            )
                            val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Unlock journal")
                                .setSubtitle("Confirm it's you")
                                .setAllowedAuthenticators(
                                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                        androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                )
                                .build()
                            prompt.authenticate(info)
                        }) { Text("Unlock") }
                    }
                }
            }

            val journalList: @Composable () -> Unit = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, bottom = 24.dp,
                ),
            ) {
                item {
                    CoreCard(Modifier.padding(top = 8.dp)) {
                        Column {
                            Text(
                                "PROMPT OF THE DAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(prompt.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                prompt.question,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = {
                                newTitle = prompt.title
                                newText = prompt.question + "\n\n"
                                newKind = JournalEntry.KIND_JOURNAL
                                showAdd = true
                            }) { Text("Write on this prompt") }
                        }
                    }
                }

                if (showAdd) {
                    item {
                        CoreCard {
                            Column {
                                OutlinedTextField(
                                    value = newTitle,
                                    onValueChange = { newTitle = it },
                                    label = { Text("Title (optional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = newText,
                                    onValueChange = { newText = it },
                                    label = { Text("Entry") },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 4,
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        JournalEntry.KIND_JOURNAL to "Journal",
                                        JournalEntry.KIND_GRATITUDE to "Gratitude",
                                        JournalEntry.KIND_DISCIPLINE to "Discipline",
                                    ).forEach { (kind, label) ->
                                        PillChip(
                                            text = label,
                                            selected = newKind == kind,
                                            onClick = { newKind = kind },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Mood (optional)", style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "1 low · 5 high",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (1..5).forEach { value ->
                                        PillChip(
                                            text = value.toString(),
                                            selected = newMood == value,
                                            onClick = { newMood = if (newMood == value) null else value },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            vm.add(newTitle.ifBlank { null }, newText, newKind, newMood)
                                            toast("Entry saved")
                                            newTitle = ""
                                            newText = ""
                                            newMood = null
                                            showAdd = false
                                        },
                                        enabled = newText.isNotBlank(),
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Save entry") }
                                    TextButton(onClick = { showAdd = false }, modifier = Modifier.weight(1f)) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }

                if (entries.isEmpty() && !showAdd) {
                    item {
                        CoreCard(Modifier.padding(top = 8.dp)) {
                            EmptyState(
                                Icons.Outlined.Book,
                                "The ledger is empty",
                                "Write the first page. Men keep records; boys keep excuses.",
                            )
                        }
                    }
                } else {
                    items(entries.size, key = { entries[it].id }) { index ->
                        val entry = entries[index]
                        JournalRow(
                            entry = entry,
                            onDelete = { confirmDelete = entry.id },
                        )
                    }
                }
            }
            }

            if (!needsUnlock) journalList()
        }

        if (!needsUnlock) {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { showAdd = !showAdd },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                text = { Text(if (showAdd) "Close" else "New entry") },
                icon = { Icon(Icons.Outlined.Book, contentDescription = null) },
            )
        }
    }

    if (confirmDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            title = { Text("Delete this entry?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(confirmDelete!!)
                    toast("Entry deleted")
                    confirmDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun JournalRow(entry: JournalEntry, onDelete: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title ?: entry.kind.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    TimeUtils.formatDay(entry.createdAt) + " • " + TimeUtils.formatTime(entry.createdAt) +
                        (entry.mood?.let { " • Mood $it/5" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
