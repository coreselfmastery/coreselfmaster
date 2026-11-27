package com.core.selfmastery.feature.music

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.audio.MusicController
import com.core.selfmastery.core.data.MusicRepository
import com.core.selfmastery.core.database.entity.TrackEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MusicUiState(
    val tracks: List<TrackEntity> = emptyList(),
    val nowPlaying: MusicController.NowPlaying = MusicController.NowPlaying("", "", false, 0, 0),
    val ready: Boolean = false,
)

class MusicViewModel(container: AppContainer) : ViewModel() {
    private val repo: MusicRepository = container.musicRepository
    private val controller = container.musicController

    val uiState: StateFlow<MusicUiState> = combine(
        repo.observeAll(),
        controller.nowPlaying,
        controller.ready,
    ) { tracks, nowPlaying, ready ->
        MusicUiState(tracks, nowPlaying, ready)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicUiState())

    fun import(uris: List<Uri>, resolver: android.content.ContentResolver) {
        viewModelScope.launch {
            uris.forEach { uri ->
                runCatching {
                    // Keep permission across restarts so the track keeps playing.
                    resolver.takePersistableUriPermission(
                        uri,
                        Intent_FLAG_GRANT_READ,
                    )
                }
                val title = queryTitle(resolver, uri)
                repo.add(title, uri.toString(), "Personal")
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

    fun play(tracks: List<TrackEntity>, index: Int) {
        controller.playQueue(
            uris = tracks.map { it.uri },
            titles = tracks.map { it.title },
            startIndex = index,
        )
    }

    fun playPause() = controller.playPause()
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun setSleepTimer(minutes: Int?) = controller.setSleepTimer(minutes)
    fun toggleFavorite(id: Long) = viewModelScope.launch { repo.toggleFavorite(id) }
    fun setCategory(id: Long, category: String) = viewModelScope.launch { repo.setCategory(id, category) }
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    companion object {
        const val Intent_FLAG_GRANT_READ = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        val Factory = VM.factory { MusicViewModel(it) }
    }
}

val MusicCategories = listOf(
    "Personal", "Relaxation", "Meditation", "Deep focus", "Study", "Workout",
    "Motivation", "Sleep", "Nature", "Ambient",
)

@Composable
fun MusicScreen(onNavigate: (String) -> Unit) {
    val vm: MusicViewModel = viewModel(factory = MusicViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var filter by rememberSaveable { mutableStateOf("All") }
    var sleepTimerMin by rememberSaveable { mutableStateOf<Int?>(null) }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) vm.import(uris, context.contentResolver) }

    val visible = when (filter) {
        "All" -> state.tracks
        "Favorites" -> state.tracks.filter { it.isFavorite }
        else -> state.tracks.filter { it.category == filter }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Music",
                subtitle = "Your files. Your sound.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.LIBRARY) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }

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
                            state.nowPlaying.title.ifBlank { "Nothing playing" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (state.nowPlaying.isPlaying) "Playing now" else "Paused",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                                sleepTimerMin = next
                                vm.setSleepTimer(next)
                            }) {
                                Icon(Icons.Outlined.Bedtime, contentDescription = null)
                                Text(sleepTimerMin?.let { " $it min" } ?: " Sleep timer")
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("Library")
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(listOf("All", "Favorites") + MusicCategories) { category ->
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
                            "Import MP3, WAV, FLAC or AAC files from your device.",
                        )
                    }
                }
            } else {
                items(visible.size, key = { visible[it].id }) { index ->
                    val track = visible[index]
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
                            IconButton(onClick = { vm.play(visible, index) }) {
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
                                    track.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { vm.toggleFavorite(track.id) }) {
                                Icon(
                                    if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { vm.delete(track.id) }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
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
}
