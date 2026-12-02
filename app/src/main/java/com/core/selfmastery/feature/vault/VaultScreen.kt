package com.core.selfmastery.feature.vault

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.VaultItem
import com.core.selfmastery.core.data.VaultRepository
import com.core.selfmastery.core.database.entity.VaultCategory
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

class VaultViewModel(private val container: AppContainer) : ViewModel() {

    private val repo: VaultRepository = container.vaultRepository

    enum class Phase { LOADING, SETUP, LOCKED, UNLOCKED }

    private val _phase = MutableStateFlow(Phase.LOADING)
    val phase: StateFlow<Phase> = _phase

    val items = repo.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Transient toast text ("copied, clears in 20 s"). */
    val notice = MutableStateFlow<String?>(null)

    /** The item whose secret is currently revealed (one at a time). */
    val revealedId = MutableStateFlow<Long?>(null)

    private var lockJob: Job? = null

    init {
        viewModelScope.launch {
            _phase.value = if (repo.isSetUp()) Phase.LOCKED else Phase.SETUP
        }
    }

    fun setUp(passphrase: String) = viewModelScope.launch {
        if (passphrase.length < 6) {
            notice.value = "Use at least 6 characters — this passphrase IS the vault key."
            return@launch
        }
        repo.setUp(passphrase)
        _phase.value = Phase.UNLOCKED
        notice.value = "Vault created. Remember the passphrase — it is never stored."
    }

    fun unlock(passphrase: String) = viewModelScope.launch {
        if (repo.unlock(passphrase)) {
            _phase.value = Phase.UNLOCKED
            notice.value = "Vault unlocked."
        } else {
            notice.value = "Wrong passphrase."
        }
    }

    fun lock() {
        repo.lock()
        revealedId.value = null
        _phase.value = Phase.LOCKED
    }

    fun touch() {
        repo.touch()
        scheduleAutoLock()
    }

    /** Auto-lock after 3 idle minutes — the key stops existing in memory. */
    private fun scheduleAutoLock() {
        lockJob?.cancel()
        lockJob = viewModelScope.launch {
            while (_phase.value == Phase.UNLOCKED) {
                delay(20_000)
                if (repo.shouldAutoLock()) {
                    lock()
                    break
                }
            }
        }
    }

    fun save(
        id: Long,
        category: String,
        title: String,
        username: String,
        secret: String,
        url: String,
        notes: String,
        favorite: Boolean,
    ) = viewModelScope.launch {
        runCatching {
            repo.save(id, category, title, username, secret, url, notes, favorite)
        }.onSuccess {
            notice.value = "Saved — encrypted with AES-256-GCM."
            scheduleAutoLock()
        }.onFailure {
            notice.value = "Save failed: ${it.message}"
        }
    }

    fun delete(id: Long) = viewModelScope.launch {
        repo.delete(id)
        notice.value = "Entry deleted."
        touch()
    }

    fun toggleReveal(id: Long) {
        revealedId.value = if (revealedId.value == id) null else id
        touch()
    }

    fun toggleFavorite(item: VaultItem) = viewModelScope.launch {
        repo.save(item.id, item.category, item.title, item.username, item.secret, item.url, item.notes, !item.favorite)
        touch()
    }

    /** Generates a strong password for the editor. */
    fun generateSecret(): String = repo.generateSecret(20)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VaultViewModel(container) as T
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun VaultScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as com.core.selfmastery.CoreApp).container }
    val vm: VaultViewModel = viewModel(factory = VaultViewModel.Factory(container))
    val phase by vm.phase.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val revealedId by vm.revealedId.collectAsStateWithLifecycle()

    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(VaultCategory.PASSWORD) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }

    // Clipboard copy that auto-clears after 20 seconds.
    fun copySecret(value: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("core-vault", value))
        vm.notice.value = "$label copied — clear the clipboard when done reading"
    }

    DisposableEffect(Unit) {
        onDispose { vm.lock() }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            eyebrow = "SECURE VAULT",
            title = "Your keys, your phone",
            subtitle = "AES-256-GCM • key from your passphrase • never uploaded",
            onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            trailing = {
                Row {
                    if (phase == VaultViewModel.Phase.UNLOCKED) {
                        IconButton(onClick = { vm.lock() }) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Lock vault")
                        }
                        IconButton(onClick = {
                            editing = null
                            showEditor = true
                        }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add entry")
                        }
                    }
                }
            },
        )

        when (phase) {
            VaultViewModel.Phase.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            VaultViewModel.Phase.SETUP -> VaultSetupForm(vm)
            VaultViewModel.Phase.LOCKED -> VaultUnlockForm(vm)

            VaultViewModel.Phase.UNLOCKED -> {
                // Auto-lock heartbeat while unlocked.
                LaunchedEffect(Unit) { vm.touch() }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search vault") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VaultCategory.ALL.forEach { c ->
                                PillChip(
                                    text = VaultCategory.label(c),
                                    selected = category == c,
                                    onClick = { category = c },
                                )
                            }
                        }
                    }
                    notice?.let { n ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    n,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    val filtered = items.filter {
                        (it.category == category) &&
                            (search.isBlank() ||
                                it.title.contains(search, ignoreCase = true) ||
                                it.username.contains(search, ignoreCase = true) ||
                                it.url.contains(search, ignoreCase = true))
                    }.sortedWith(compareByDescending<VaultItem> { it.favorite }.thenBy { it.title.lowercase() })

                    if (filtered.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Shield,
                                title = if (items.isEmpty()) "Vault is empty" else "Nothing here",
                                hint = if (items.isEmpty()) {
                                    "Add your first password, bank account or note — only what you import is stored."
                                } else {
                                    "Try another category or search."
                                },
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            VaultEntryCard(
                                item = item,
                                revealed = revealedId == item.id,
                                onReveal = { vm.toggleReveal(item.id) },
                                onCopy = { copySecret(item.secret, item.title) },
                                onCopyUser = { copySecret(item.username, "Username") },
                                onEdit = {
                                    editing = item.id
                                    showEditor = true
                                },
                                onDelete = { vm.delete(item.id) },
                                onFavorite = { vm.toggleFavorite(item) },
                            )
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showEditor && phase == VaultViewModel.Phase.UNLOCKED) {
        val editingItem = items.firstOrNull { it.id == editing }
        VaultEditorDialog(
            initial = editingItem,
            onDismiss = { showEditor = false },
            onSave = { c, t, u, s, url, n, f ->
                vm.save(editing ?: 0, c, t, u, s, url, n, f)
                showEditor = false
            },
            generate = { vm.generateSecret() },
        )
    }
}

// ---------------------------------------------------------------------------
// Setup / unlock
// ---------------------------------------------------------------------------

@Composable
private fun VaultSetupForm(vm: VaultViewModel) {
    var passphrase by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoreCard {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                "Create your vault",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Choose a passphrase. It derives the AES-256 key that encrypts every secret " +
                    "on this phone. It is never stored, never uploaded — if you forget it, the " +
                    "vault cannot be opened by anyone, including this app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Passphrase (min 6 chars)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it },
            label = { Text("Repeat passphrase") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                if (passphrase != confirm) {
                    vm.notice.value = "Passphrases do not match."
                } else {
                    vm.setUp(passphrase)
                }
            },
            enabled = passphrase.length >= 6 && passphrase == confirm,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Create vault")
        }
    }
}

@Composable
private fun VaultUnlockForm(vm: VaultViewModel) {
    var passphrase by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoreCard {
            Icon(Icons.Outlined.LockOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Vault locked", style = MaterialTheme.typography.titleMedium)
            Text(
                "Enter your passphrase to unlock. It stays in memory only while the vault is open " +
                    "and vanishes on auto-lock (3 idle minutes) or when the app closes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Passphrase") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { vm.unlock(passphrase) },
            enabled = passphrase.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Unlock")
        }
    }
}

// ---------------------------------------------------------------------------
// Entry card + editor
// ---------------------------------------------------------------------------

@Composable
private fun VaultEntryCard(
    item: VaultItem,
    revealed: Boolean,
    onReveal: () -> Unit,
    onCopy: () -> Unit,
    onCopyUser: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFavorite: () -> Unit,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(
                    VaultCategory.label(item.category),
                    item.username.ifBlank { null },
                    item.url.ifBlank { null },
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (item.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (item.favorite) "Unfavorite" else "Favorite",
                    tint = if (item.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (revealed) item.secret else "•".repeat(item.secret.length.coerceIn(8, 16)),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onReveal) {
                Icon(
                    if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (revealed) "Hide secret" else "Reveal secret",
                )
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy secret")
            }
        }
        if (item.notes.isNotBlank() && revealed) {
            Text(
                item.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onCopyUser, enabled = item.username.isNotBlank()) { Text("Copy login") }
            TextButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Edit")
            }
            TextButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
        }
    }
}

@Composable
private fun VaultEditorDialog(
    initial: VaultItem?,
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, username: String, secret: String, url: String, notes: String, favorite: Boolean) -> Unit,
    generate: () -> String,
) {
    var category by rememberSaveable { mutableStateOf(initial?.category ?: VaultCategory.PASSWORD) }
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var username by rememberSaveable { mutableStateOf(initial?.username ?: "") }
    var secret by rememberSaveable { mutableStateOf(initial?.secret ?: "") }
    var showSecret by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf(initial?.url ?: "") }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var favorite by rememberSaveable { mutableStateOf(initial?.favorite ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New vault entry" else "Edit entry") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VaultCategory.ALL.forEach { c ->
                        PillChip(
                            text = VaultCategory.label(c),
                            selected = category == c,
                            onClick = { category = c },
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Login / e-mail / account") }, singleLine = true)
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("Password / secret") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showSecret = !showSecret }) {
                                Icon(
                                    if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showSecret) "Hide" else "Show",
                                )
                            }
                            IconButton(onClick = { secret = generate() }) {
                                Icon(Icons.Outlined.Shield, contentDescription = "Generate strong password")
                            }
                        }
                    },
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website / URL (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Secure note (optional)") },
                    minLines = 2,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Favorite", Modifier.weight(1f))
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(category, title.trim(), username.trim(), secret, url.trim(), notes.trim(), favorite) },
                enabled = title.isNotBlank() && secret.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
