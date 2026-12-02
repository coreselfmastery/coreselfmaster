package com.core.selfmastery.feature.tasks

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Repeat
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
import com.core.selfmastery.core.database.entity.Recurrence
import com.core.selfmastery.core.database.entity.SubtaskEntity
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskView { TODAY, UPCOMING, OVERDUE, ALL, COMPLETED }

data class TasksUiState(
    val view: TaskView = TaskView.TODAY,
    val active: List<TaskEntity> = emptyList(),
    val completed: List<TaskEntity> = emptyList(),
    /** Subtasks of the currently expanded task. */
    val subtasks: Map<Long, List<SubtaskEntity>> = emptyMap(),
) {
    private val todayEnd: Long = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now: Long = System.currentTimeMillis()

    val visible: List<TaskEntity>
        get() = when (view) {
            TaskView.TODAY -> active.filter { it.dueAt == null || it.dueAt < todayEnd }
            TaskView.UPCOMING -> active.filter { it.dueAt != null && it.dueAt >= todayEnd }
            TaskView.OVERDUE -> active.filter { it.dueAt != null && it.dueAt < now }
            TaskView.ALL -> active
            TaskView.COMPLETED -> completed
        }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TasksViewModel(container: AppContainer) : ViewModel() {
    private val repo: TaskRepository = container.taskRepository

    private val viewState = kotlinx.coroutines.flow.MutableStateFlow(TaskView.TODAY)
    private val expandedTask = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)

    /** Subtasks of the expanded task, or an empty map when none is expanded. */
    private val subtasksFlow = expandedTask.flatMapLatest { id ->
        if (id == null) flowOf(emptyMap())
        else repo.observeSubtasks(id).map { mapOf(id to it) }
    }

    val uiState: StateFlow<TasksUiState> = combine(
        viewState,
        repo.observeActive(),
        repo.observeCompleted(),
        subtasksFlow,
    ) { view, active, completed, subtasks ->
        TasksUiState(
            view = view,
            active = active,
            completed = completed,
            subtasks = subtasks,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    fun setView(view: TaskView) { viewState.value = view }
    fun expand(taskId: Long?) {
        expandedTask.value = if (expandedTask.value == taskId) null else taskId
    }

    fun add(title: String, priority: Int, dueAt: Long?, recurrence: String) = viewModelScope.launch {
        repo.add(title, null, priority, dueAt, "personal", recurrence)
    }

    fun toggle(task: TaskEntity) = viewModelScope.launch {
        repo.setCompleted(task.id, !task.completed)
    }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }

    fun addSubtask(taskId: Long, title: String) = viewModelScope.launch {
        repo.addSubtask(taskId, title)
    }

    fun toggleSubtask(subtask: SubtaskEntity) = viewModelScope.launch {
        repo.setSubtaskDone(subtask.id, !subtask.done)
    }

    fun deleteSubtask(id: Long) = viewModelScope.launch { repo.deleteSubtask(id) }

    companion object {
        val Factory = VM.factory { TasksViewModel(it) }
    }
}

@Composable
fun TasksScreen(onNavigate: (String) -> Unit) {
    val vm: TasksViewModel = viewModel(factory = TasksViewModel.Factory)
    val toast = com.core.selfmastery.core.design.components.rememberCoreToast()
    val state by vm.uiState.collectAsStateWithLifecycle()

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newPriority by rememberSaveable { mutableStateOf(1) }
    var newRecurrence by rememberSaveable { mutableStateOf(Recurrence.NONE) }
    var newDueOffset by rememberSaveable { mutableStateOf<Int?>(null) } // days from today

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "Tasks",
                subtitle = "Plan the work. Work the plan. Repeat what matters.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskView.entries) { view ->
                    PillChip(
                        text = when (view) {
                            TaskView.TODAY -> "Today"
                            TaskView.UPCOMING -> "Upcoming"
                            TaskView.OVERDUE -> "Overdue"
                            TaskView.ALL -> "All"
                            TaskView.COMPLETED -> "Completed"
                        },
                        selected = state.view == view,
                        onClick = { vm.setView(view) },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 96.dp, top = 8.dp,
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
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Low", 1 to "Normal", 2 to "High").forEach { (value, label) ->
                                    PillChip(
                                        text = label,
                                        selected = newPriority == value,
                                        onClick = { newPriority = value },
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Due", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(null to "Someday", 0 to "Today", 1 to "Tomorrow", 7 to "Next week").forEach { (offset, label) ->
                                    PillChip(
                                        text = label,
                                        selected = newDueOffset == offset,
                                        onClick = { newDueOffset = offset },
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Repeat", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Recurrence.NONE to "Once",
                                    Recurrence.DAILY to "Daily",
                                    Recurrence.WEEKDAYS to "Weekdays",
                                    Recurrence.WEEKLY to "Weekly",
                                    Recurrence.MONTHLY to "Monthly",
                                ).forEach { (value, label) ->
                                    PillChip(
                                        text = label,
                                        selected = newRecurrence == value,
                                        onClick = { newRecurrence = value },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val dueAt = newDueOffset?.let { offset ->
                                            LocalDate.now().plusDays(offset.toLong())
                                                .atTime(18, 0)
                                                .atZone(ZoneId.systemDefault())
                                                .toInstant().toEpochMilli()
                                        }
                                        vm.add(newTitle, newPriority, dueAt, newRecurrence)
                                        toast("Task added")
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

            val visible = state.visible
            if (visible.isEmpty() && !showAdd) {
                item {
                    CoreCard(Modifier.padding(top = 8.dp)) {
                        EmptyState(
                            Icons.Outlined.TaskAlt,
                            when (state.view) {
                                TaskView.OVERDUE -> "Nothing overdue"
                                TaskView.UPCOMING -> "Nothing upcoming"
                                TaskView.COMPLETED -> "Nothing completed yet"
                                else -> "Nothing pending"
                            },
                            "A clear board. Add the next move.",
                        )
                    }
                }
            } else {
                items(visible.size, key = { visible[it].id }) { index ->
                    val task = visible[index]
                    TaskRow(
                        task = task,
                        subtasks = state.subtasks[task.id].orEmpty(),
                        onToggle = { vm.toggle(task) },
                        onDelete = {
                            vm.delete(task.id)
                            toast("Task deleted")
                        },
                        onExpand = { vm.expand(task.id) },
                        onAddSubtask = { vm.addSubtask(task.id, it) },
                        onToggleSubtask = { vm.toggleSubtask(it) },
                        onDeleteSubtask = { vm.deleteSubtask(it.id) },
                    )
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

private fun dueLabel(dueAt: Long?): String? {
    if (dueAt == null) return null
    val date = java.time.Instant.ofEpochMilli(dueAt).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when {
        date.isEqual(today) -> "Today"
        date.isEqual(today.plusDays(1)) -> "Tomorrow"
        date.isEqual(today.minusDays(1)) -> "Yesterday"
        date.isBefore(today) -> "Overdue"
        else -> date.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    subtasks: List<SubtaskEntity>,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onExpand: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDeleteSubtask: (SubtaskEntity) -> Unit,
) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    var newSubtask by rememberSaveable(task.id) { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.animateContentSize()) {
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
                    val due = dueLabel(task.dueAt)
                    val recurring = task.recurrence != Recurrence.NONE
                    if (due != null || recurring || task.priority >= 2) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (task.priority >= 2) {
                                Text(
                                    "High",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            if (due != null) {
                                Text(
                                    due,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due == "Overdue" || due == "Yesterday")
                                        MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (recurring) {
                                Icon(
                                    Icons.Outlined.Repeat,
                                    contentDescription = "Repeats " + task.recurrence.lowercase(),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = { expanded = !expanded; onExpand() }) {
                    Icon(
                        if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = "Subtasks",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete task",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (expanded) {
                Column(Modifier.padding(start = 18.dp, end = 12.dp, bottom = 10.dp)) {
                    subtasks.forEach { subtask ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = subtask.done,
                                onCheckedChange = { onToggleSubtask(subtask) },
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                subtask.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                textDecoration = if (subtask.done) TextDecoration.LineThrough else null,
                            )
                            IconButton(
                                onClick = { onDeleteSubtask(subtask) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Delete subtask",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSubtask,
                            onValueChange = { newSubtask = it },
                            label = { Text("Add a step") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                if (newSubtask.isNotBlank()) {
                                    onAddSubtask(newSubtask)
                                    newSubtask = ""
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add subtask")
                        }
                    }
                }
            }
        }
    }
}
