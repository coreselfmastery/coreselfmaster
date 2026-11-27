package com.core.selfmastery.feature.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TasksUiState(
    val active: List<TaskEntity> = emptyList(),
    val completed: List<TaskEntity> = emptyList(),
)

class TasksViewModel(container: AppContainer) : ViewModel() {
    private val repo: TaskRepository = container.taskRepository

    val uiState: StateFlow<TasksUiState> = combine(
        repo.observeActive(),
        repo.observeCompleted(),
    ) { active, completed ->
        TasksUiState(active, completed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    fun add(title: String, priority: Int) = viewModelScope.launch {
        repo.add(title, null, priority, null, "personal")
    }

    fun toggle(task: TaskEntity) = viewModelScope.launch {
        repo.setCompleted(task.id, !task.completed)
    }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    companion object {
        val Factory = VM.factory { TasksViewModel(it) }
    }
}

@Composable
fun TasksScreen(onNavigate: (String) -> Unit) {
    val vm: TasksViewModel = viewModel(factory = TasksViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newPriority by rememberSaveable { mutableStateOf(1) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Tasks",
                subtitle = "Plan the work. Work the plan.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 96.dp,
            ),
        ) {
            if (showAdd) {
                item {
                    CoreCard {
                        Column {
                            OutlinedTextField(
                                value = newTitle,
                                onValueChange = { newTitle = it },
                                label = { Text("What needs doing?") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.padding(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Low", 1 to "Normal", 2 to "High").forEach { (value, label) ->
                                    PillChip(
                                        text = label,
                                        selected = newPriority == value,
                                        onClick = { newPriority = value },
                                    )
                                }
                            }
                            Spacer(Modifier.padding(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        vm.add(newTitle, newPriority)
                                        newTitle = ""
                                        showAdd = false
                                    },
                                    enabled = newTitle.isNotBlank(),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Add task") }
                                TextButton(onClick = { showAdd = false }, modifier = Modifier.weight(1f)) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            if (state.active.isEmpty() && !showAdd) {
                item {
                    CoreCard(Modifier.padding(top = 8.dp)) {
                        EmptyState(
                            Icons.Outlined.TaskAlt,
                            "Nothing pending",
                            "A clear board. Add the next move.",
                        )
                    }
                }
            } else {
                items(state.active.size, key = { state.active[it].id }) { index ->
                    val task = state.active[index]
                    TaskRow(
                        task = task,
                        onToggle = { vm.toggle(task) },
                        onDelete = { vm.delete(task.id) },
                    )
                }
            }

            if (state.completed.isNotEmpty()) {
                item {
                    Text(
                        "Completed (${state.completed.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                    )
                }
                items(state.completed.size, key = { state.completed[it].id }) { index ->
                    val task = state.completed[index]
                    TaskRow(task = task, onToggle = { vm.toggle(task) }, onDelete = { vm.delete(task.id) })
                }
            }
        }

        FloatingActionButton(
            onClick = { showAdd = !showAdd },
            modifier = Modifier
                .align(Alignment.End)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(if (showAdd) Icons.Outlined.Delete else Icons.Outlined.Add, contentDescription = "Add task")
        }
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onToggle: () -> Unit, onDelete: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Checkbox(checked = task.completed, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                )
                if (task.priority >= 2) {
                    Text(
                        "High priority",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete task",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
