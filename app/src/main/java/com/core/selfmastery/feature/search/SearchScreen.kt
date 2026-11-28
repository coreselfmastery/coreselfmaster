package com.core.selfmastery.feature.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.JournalRepository
import com.core.selfmastery.core.data.MusicRepository
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val tasks: List<TaskEntity> = emptyList(),
    val journal: List<JournalEntry> = emptyList(),
    val tracks: List<AudioTrack> = emptyList(),
)

class SearchViewModel(container: AppContainer) : ViewModel() {
    private val taskRepo: TaskRepository = container.taskRepository
    private val journalRepo: JournalRepository = container.journalRepository
    private val musicRepo: MusicRepository = container.musicRepository

    private val queryFlow = MutableStateFlow("")

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        taskRepo.observeActive(),
        journalRepo.observeAll(),
        musicRepo.observeAllTracks(),
    ) { query, tasks, journal, tracks ->
        if (query.isBlank()) {
            SearchUiState(query)
        } else {
            SearchUiState(
                query = query,
                tasks = tasks.filter { it.title.contains(query, ignoreCase = true) }.take(8),
                journal = journal.filter {
                    it.text.contains(query, ignoreCase = true) ||
                        it.title?.contains(query, ignoreCase = true) == true
                }.take(8),
                tracks = tracks.filter { it.title.contains(query, ignoreCase = true) }.take(8),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(q: String) {
        queryFlow.value = q
    }

    companion object {
        val Factory = VM.factory { SearchViewModel(it) }
    }
}

@Composable
fun SearchScreen(onNavigate: (String) -> Unit) {
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        ScreenHeader(
            eyebrow = "SEARCH",
            title = "Search everything",
            subtitle = "Tasks, journal, music — one query.",
            onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) },
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = { vm.setQuery(it) },
            placeholder = { Text("Tasks, journal, music…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        )

        if (state.query.isBlank()) {
            CoreCard {
                EmptyState(
                    Icons.Outlined.Search,
                    "Search everything",
                    "Your tasks, journal entries and imported tracks — all local.",
                )
            }
        } else {
            LazyColumn {
                if (state.tasks.isNotEmpty()) {
                    item { ResultHeader("Tasks") }
                    items(state.tasks.size, key = { "task-${state.tasks[it].id}" }) { index ->
                        ResultRow(
                            icon = Icons.Outlined.TaskAlt,
                            title = state.tasks[index].title,
                            subtitle = "Task",
                            onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.TASKS) },
                        )
                    }
                }
                if (state.journal.isNotEmpty()) {
                    item { ResultHeader("Journal") }
                    items(state.journal.size, key = { "journal-${state.journal[it].id}" }) { index ->
                        val entry = state.journal[index]
                        ResultRow(
                            icon = Icons.Outlined.Book,
                            title = entry.title ?: "Journal entry",
                            subtitle = entry.text.take(80),
                            onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.JOURNAL) },
                        )
                    }
                }
                if (state.tracks.isNotEmpty()) {
                    item { ResultHeader("Music") }
                    items(state.tracks.size, key = { "track-${state.tracks[it].id}" }) { index ->
                        val track = state.tracks[index]
                        ResultRow(
                            icon = Icons.Outlined.MusicNote,
                            title = track.title,
                            subtitle = "Music",
                            onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.MUSIC) },
                        )
                    }
                }
                if (state.tasks.isEmpty() && state.journal.isEmpty() && state.tracks.isEmpty()) {
                    item {
                        CoreCard {
                            EmptyState(Icons.Outlined.Search, "No matches", "Try another word.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun ResultRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                "Open",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
