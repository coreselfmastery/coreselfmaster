package com.core.selfmastery.feature.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.audio.MusicController
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Contextual music section reused by feature screens (Meditation, Breathing,
 * Sleep, Workout, Focus). Shows only the tracks assigned to [categoryName],
 * plays them through THE shared Media3 player, and never starts playback on
 * its own — the owner always presses play (spec section 3).
 */
class ContextMusicViewModel(
    container: AppContainer,
    private val categoryName: String,
) : ViewModel() {

    data class State(
        val tracks: List<AudioTrack> = emptyList(),
        val nowPlaying: MusicController.NowPlaying = MusicController.NowPlaying("", "", false, 0, 0),
    )

    private val repo = container.musicRepository
    private val controller = container.musicController
    private val categoryFlow = MutableStateFlow(categoryName)

    init {
        viewModelScope.launch { repo.ensureBuiltinCategories() }
    }

    val state: StateFlow<State> = combine(
        categoryFlow.flatMapLatest { name ->
            repo.observeCategories().combine(flowOf(name)) { categories, _ -> categories }
        }.flatMapLatest { categories ->
            val match = categories.firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
            if (match != null) repo.observeTracksInCategory(match.id)
            else flowOf(emptyList())
        },
        controller.nowPlaying,
    ) { tracks, nowPlaying ->
        State(tracks, nowPlaying)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())

    fun play(index: Int) {
        val tracks = state.value.tracks
        if (tracks.isEmpty()) return
        controller.playQueue(
            uris = tracks.map { it.uri },
            titles = tracks.map { it.title },
            startIndex = index,
        )
    }

    fun playPause() = controller.playPause()
    fun setSleepTimer(minutes: Int?) = controller.setSleepTimer(minutes)

    companion object {
        fun factory(categoryName: String) = VM.factory { ContextMusicViewModel(it, categoryName) }
    }
}

@Composable
fun ContextMusicSection(
    title: String,
    categoryName: String,
    subtitle: String = "Only tracks you assigned to this activity. Nothing auto-plays.",
) {
    val vm: ContextMusicViewModel = viewModel(
        key = "music_$categoryName",
        factory = ContextMusicViewModel.factory(categoryName),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }

    SectionHeader(title)
    CoreCard {
        Column {
            if (state.tracks.isEmpty()) {
                EmptyState(
                    Icons.Outlined.MusicNote,
                    "No $categoryName music yet",
                    "Import files in Library → Music, then assign them to the \"$categoryName\" category. " +
                        "One file can serve many activities.",
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.nowPlaying.title.ifBlank { "${state.tracks.size} tracks ready" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (state.nowPlaying.isPlaying) "Playing" else "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.playPause() }) {
                        Icon(
                            if (state.nowPlaying.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.tracks.size, key = { state.tracks[it].id }) { index ->
                        val track = state.tracks[index]
                        Surface(
                            onClick = { vm.play(index) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("About categories") },
            text = {
                Text(
                    "Every imported track can be assigned to multiple categories and playlists " +
                        "without copying the file. Assign this activity's music once and it will " +
                        "appear here forever.",
                )
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Got it") } },
        )
    }
}
