package com.core.selfmastery.feature.music

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.core.selfmastery.core.audio.MusicController
import com.core.selfmastery.core.data.MusicRepository
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.database.entity.MusicCategory
import com.core.selfmastery.core.database.entity.Playlist
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MusicUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val categories: List<MusicCategory> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    /** trackId -> names of every category the track belongs to. */
    val trackCategories: Map<Long, List<String>> = emptyMap(),
    /** playlistId -> ordered tracks of that playlist. */
    val playlistTracks: Map<Long, List<AudioTrack>> = emptyMap(),
    val nowPlaying: MusicController.NowPlaying = MusicController.NowPlaying("", "", false, 0, 0),
    val ready: Boolean = false,
)

class MusicViewModel(container: AppContainer) : ViewModel() {
    private val repo: MusicRepository = container.musicRepository
    private val controller = container.musicController

    init {
        // Built-in categories are seeded lazily on first music use.
        viewModelScope.launch { repo.ensureBuiltinCategories() }
    }

    /** trackId -> category names, recomputed when assignments change. */
    private val trackCategoriesFlow: Flow<Map<Long, List<String>>> = combine(
        repo.observeCategories(),
        repo.observeAllTrackCategories(),
    ) { categories, refs ->
        val nameById = categories.associate { it.id to it.name }
        refs.groupBy({ it.trackId }) { ref -> nameById[ref.categoryId].orEmpty() }
            .mapValues { (_, names) -> names.filter { it.isNotBlank() } }
    }

    /** playlistId -> ordered tracks, recomputed when playlists change. */
    private val playlistTracksFlow: Flow<Map<Long, List<AudioTrack>>> = combine(
        repo.observeAllTracks(),
        repo.observeAllPlaylistTracks(),
    ) { tracks, refs ->
        val trackById = tracks.associateBy { it.id }
        refs.groupBy({ it.playlistId }) { ref -> trackById[ref.trackId] }
            .mapValues { (_, list) -> list.filterNotNull() }
    }

    private data class LibraryMaps(
        val trackCategories: Map<Long, List<String>> = emptyMap(),
        val playlistTracks: Map<Long, List<AudioTrack>> = emptyMap(),
    )

    private val libraryMapsFlow: Flow<LibraryMaps> = combine(
        trackCategoriesFlow,
        playlistTracksFlow,
    ) { trackCategories, playlistTracks -> LibraryMaps(trackCategories, playlistTracks) }

    private val playbackFlow: Flow<Pair<MusicController.NowPlaying, Boolean>> =
        combine(controller.nowPlaying, controller.ready) { np, r -> np to r }

    val uiState: StateFlow<MusicUiState> = combine(
        repo.observeAllTracks(),
        repo.observeCategories(),
        repo.observePlaylists(),
        libraryMapsFlow,
        playbackFlow,
    ) { tracks, categories, playlists, maps, playback ->
        MusicUiState(
            tracks = tracks,
            categories = categories,
            playlists = playlists,
            trackCategories = maps.trackCategories,
            playlistTracks = maps.playlistTracks,
            nowPlaying = playback.first,
            ready = playback.second,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicUiState())

    fun import(uris: List<Uri>, resolver: android.content.ContentResolver) {
        viewModelScope.launch {
            uris.forEach { uri ->
                runCatching {
                    // Keep permission across restarts so the track keeps playing.
                    resolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val title = queryTitle(resolver, uri)
                repo.add(title, uri.toString())
            }
        }
    }

    private fun queryTitle(resolver: android.content.ContentResolver, uri: Uri): String =
        runCatching {
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(nameIndex).substringBeforeLast('.')
                }
            }
            uri.lastPathSegment ?: "Track"
        }.getOrDefault("Track")

    fun play(tracks: List<AudioTrack>, index: Int) {
        controller.playQueue(
            uris = tracks.map { it.uri },
            titles = tracks.map { it.title },
            startIndex = index,
        )
    }

    fun playPause() = controller.playPause()
    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
    fun setSpeed(speed: Float) = controller.setSpeed(speed)
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun setSleepTimer(minutes: Int?) = controller.setSleepTimer(minutes)
    fun toggleFavorite(id: Long) = viewModelScope.launch { repo.toggleFavorite(id) }
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    fun assignCategory(trackId: Long, categoryName: String) =
        viewModelScope.launch { repo.assignCategory(trackId, categoryName) }

    fun createPlaylist(name: String, addTrackId: Long? = null) = viewModelScope.launch {
        val id = repo.createPlaylist(name)
        if (id > 0 && addTrackId != null) repo.addToPlaylist(id, addTrackId)
    }

    fun addToPlaylist(playlistId: Long, trackId: Long) =
        viewModelScope.launch { repo.addToPlaylist(playlistId, trackId) }

    fun deletePlaylist(id: Long) = viewModelScope.launch { repo.deletePlaylist(id) }

    companion object {
        val Factory = VM.factory { MusicViewModel(it) }
    }
}

@Composable
fun MusicScreen(onNavigate: (String) -> Unit) {
    val vm: MusicViewModel = viewModel(factory = MusicViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var filter by rememberSaveable { mutableStateOf("All") }
    var sleepTimerMin by rememberSaveable { mutableStateOf<Int?>(null) }
    var categorizeTrack by rememberSaveable { mutableStateOf<Long?>(null) }
    var playlistForTrack by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewPlaylist by rememberSaveable { mutableStateOf(false) }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) vm.import(uris, context.contentResolver) }

    val visible = when (filter) {
        "All" -> state.tracks
        "Favorites" -> state.tracks.filter { it.isFavorite }
        else -> state.tracks.filter { track ->
            filter in state.trackCategories[track.id].orEmpty()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Music",
                subtitle = "Your files. Your categories. Your playlists.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item { NowPlayingCard(state, vm, sleepTimerMin, importer) { sleepTimerMin = it } }

            item {
                SectionHeader("Library")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All", "Favorites") + state.categories.map { it.name }) { category ->
                        PillChip(
                            text = category,
                            selected = filter == category,
                            onClick = { filter = category },
                        )
                    }
                }
            }

            if (visible.isEmpty()) {
                item {
                    CoreCard(Modifier.padding(top = 10.dp)) {
                        EmptyState(
                            Icons.Outlined.MusicNote,
                            "No tracks here yet",
                            "Import MP3, WAV, FLAC or AAC files from your device, " +
                                "then assign them to as many categories as you like.",
                        )
                    }
                }
            } else {
                items(visible.size, key = { visible[it].id }) { index ->
                    val track = visible[index]
                    TrackRow(
                        track = track,
                        categoryLabel = state.trackCategories[track.id]
                            ?.joinToString(", ").orEmpty().ifBlank { "Uncategorized" },
                        onPlay = { vm.play(visible, index) },
                        onFavorite = { vm.toggleFavorite(track.id) },
                        onDelete = { vm.delete(track.id) },
                        onCategorize = { categorizeTrack = track.id },
                        onAddToPlaylist = { playlistForTrack = track.id },
                    )
                }
            }

            item {
                SectionHeader("Playlists")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    Button(onClick = { showNewPlaylist = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(" New playlist")
                    }
                }
            }

            if (state.playlists.isEmpty()) {
                item {
                    Text(
                        "Playlists reference your imported files — one song can live in " +
                            "meditation, yoga and the gym without duplicating it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.playlists.size, key = { state.playlists[it].id }) { index ->
                    val playlist = state.playlists[index]
                    PlaylistRow(
                        playlist = playlist,
                        trackCount = state.playlistTracks[playlist.id]?.size ?: 0,
                        onPlay = {
                            val list = state.playlistTracks[playlist.id].orEmpty()
                            if (list.isNotEmpty()) vm.play(list, 0)
                        },
                        onDelete = { vm.deletePlaylist(playlist.id) },
                    )
                }
            }

            item {
                Text(
                    "Files stay on your device. Import once — CORE remembers them and plays them offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }

    categorizeTrack?.let { trackId ->
        CategorizeDialog(
            categories = state.categories.map { it.name },
            onDismiss = { categorizeTrack = null },
            onAssign = { name ->
                vm.assignCategory(trackId, name)
                categorizeTrack = null
            },
        )
    }

    playlistForTrack?.let { trackId ->
        ChoosePlaylistDialog(
            playlists = state.playlists,
            onDismiss = { playlistForTrack = null },
            onPick = { playlistId ->
                vm.addToPlaylist(playlistId, trackId)
                playlistForTrack = null
            },
        )
    }

    if (showNewPlaylist) {
        NameDialog(
            title = "New playlist",
            onDismiss = { showNewPlaylist = false },
            onSave = {
                vm.createPlaylist(it)
                showNewPlaylist = false
            },
        )
    }
}

@Composable
private fun NowPlayingCard(
    state: MusicUiState,
    vm: MusicViewModel,
    sleepTimerMin: Int?,
    importer: androidx.activity.compose.ManagedActivityResultLauncher<Array<String>, List<Uri>>,
    onSleepTimer: (Int?) -> Unit,
) {
    CoreCard(Modifier.padding(top = 8.dp)) {
        Column {
            Text(
                state.nowPlaying.title.ifBlank { "Nothing playing" },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                EqualizerBars(active = state.nowPlaying.isPlaying)
                Text(
                    if (state.nowPlaying.isPlaying) "Playing now" else "Paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            val np = state.nowPlaying
            var livePos by remember(np.title, np.positionMs, np.isPlaying) { mutableStateOf(np.positionMs) }
            var dragging by remember { mutableStateOf(false) }
            var dragPos by remember { mutableStateOf(0f) }
            LaunchedEffect(np.title, np.positionMs, np.isPlaying) {
                while (np.isPlaying) {
                    delay(500)
                    livePos = (livePos + 500).coerceAtMost(np.durationMs.coerceAtLeast(0))
                }
            }
            if (np.durationMs > 0) {
                Slider(
                    value = if (dragging) dragPos else livePos.toFloat().coerceIn(0f, np.durationMs.toFloat()),
                    onValueChange = {
                        dragging = true
                        dragPos = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        livePos = dragPos.toLong()
                        vm.seekTo(dragPos.toLong())
                    },
                    valueRange = 0f..np.durationMs.toFloat(),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        formatClock(if (dragging) dragPos.toLong() else livePos),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatClock(np.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = { vm.previous() }) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous")
                }
                Surface(
                    onClick = { vm.playPause() },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Icon(
                        if (state.nowPlaying.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                IconButton(onClick = { vm.next() }) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next")
                }
            }
            Spacer(Modifier.height(8.dp))
            var speed by remember { mutableStateOf(1f) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(0.75f, 1f, 1.25f, 1.5f).forEach { option ->
                    com.core.selfmastery.core.design.components.PillChip(
                        text = if (option == 1f) "1x" else "${option}x",
                        selected = speed == option,
                        onClick = {
                            speed = option
                            vm.setSpeed(option)
                        },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = { importer.launch(arrayOf("audio/*")) }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(" Import")
                }
                TextButton(onClick = {
                    val next = when (sleepTimerMin) {
                        null -> 15; 15 -> 30; 30 -> 45; 45 -> 60; else -> null
                    }
                    onSleepTimer(next)
                    vm.setSleepTimer(next)
                }) {
                    Icon(Icons.Outlined.Bedtime, contentDescription = null)
                    Text(sleepTimerMin?.let { " $it min" } ?: " Sleep timer")
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: AudioTrack,
    categoryLabel: String,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onCategorize: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = onPlay) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = "Play ${track.title}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    categoryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onCategorize) {
                Icon(Icons.Outlined.LibraryMusic, contentDescription = "Assign to categories")
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Add to playlist")
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    trackCount: Int,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
            ) {
                Text(playlist.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (trackCount == 0) "Empty playlist" else "$trackCount tracks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPlay) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = "Play playlist")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete playlist")
            }
        }
    }
}

@Composable
private fun CategorizeDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onAssign: (String) -> Unit,
) {
    var custom by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign to category") },
        text = {
            Column {
                Text(
                    "A track can belong to many categories — the same file works for " +
                        "meditation, yoga and workouts.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { name ->
                        FilterChip(selected = false, onClick = { onAssign(name) }, label = { Text(name) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = { Text("Or create a new category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (custom.isNotBlank()) onAssign(custom) else onDismiss() }) {
                Text("Assign")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChoosePlaylistDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            if (playlists.isEmpty()) {
                Text("Create a playlist first from the Playlists section.")
            } else {
                Column {
                    playlists.forEach { playlist ->
                        TextButton(onClick = { onPick(playlist.id) }) {
                            Text(playlist.name)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
internal fun NameDialog(title: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


private fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
