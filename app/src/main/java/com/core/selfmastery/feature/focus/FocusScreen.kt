package com.core.selfmastery.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.FocusRepository
import com.core.selfmastery.core.data.TaskRepository
import com.core.selfmastery.core.database.entity.FocusSessionEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import com.core.selfmastery.feature.music.ContextMusicSection
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FocusViewModel(container: AppContainer) : ViewModel() {
    private val repo: FocusRepository = container.focusRepository
    private val taskRepo: TaskRepository = container.taskRepository

    data class TimerState(
        val plannedMin: Int = 25,
        val running: Boolean = false,
        val secondsLeft: Int = 25 * 60,
        val onBreak: Boolean = false,
        val completedToday: Int = 0,
    )

    private val _timer = kotlinx.coroutines.flow.MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer

    val history: StateFlow<List<FocusSessionEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeTasks = taskRepo.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var startedAtMs: Long = 0
    private var tickJob: Job? = null

    fun setPlannedMinutes(minutes: Int) {
        if (_timer.value.running) return
        _timer.value = _timer.value.copy(
            plannedMin = minutes,
            secondsLeft = minutes * 60,
            onBreak = false,
        )
    }

    fun startPause() {
        val t = _timer.value
        if (t.running) {
            tickJob?.cancel()
            _timer.value = t.copy(running = false)
        } else {
            startedAtMs = System.currentTimeMillis() - ((t.plannedMin * 60 - t.secondsLeft) * 1000L)
            _timer.value = t.copy(running = true)
            tickJob = viewModelScope.launch {
                while (true) {
                    delay(1_000)
                    val cur = _timer.value
                    if (!cur.running) return@launch
                    val next = cur.secondsLeft - 1
                    if (next <= 0) {
                        _timer.value = cur.copy(running = false, secondsLeft = 0)
                        logSession(cur.plannedMin, cur.plannedMin, completed = !cur.onBreak)
                        break
                    }
                    _timer.value = cur.copy(secondsLeft = next)
                }
            }
        }
    }

    fun reset() {
        tickJob?.cancel()
        val t = _timer.value
        if (t.running) {
            val elapsedMin = (t.plannedMin * 60 - t.secondsLeft) / 60
            if (elapsedMin >= 1) logSession(t.plannedMin, elapsedMin, completed = false)
        }
        _timer.value = TimerState(plannedMin = t.plannedMin, secondsLeft = t.plannedMin * 60)
    }

    fun switchToBreak() {
        tickJob?.cancel()
        val t = _timer.value
        _timer.value = t.copy(
            running = false,
            onBreak = true,
            plannedMin = 5,
            secondsLeft = 5 * 60,
        )
    }

    private fun logSession(plannedMin: Int, actualMin: Int, completed: Boolean) {
        viewModelScope.launch {
            repo.log(startedAtMs, plannedMin, actualMin, taskId = null, completed = completed)
            if (completed) {
                _timer.value = _timer.value.copy(
                    completedToday = _timer.value.completedToday + 1,
                )
            }
        }
    }

    companion object {
        val Factory = VM.factory { FocusViewModel(it) }
    }
}

@Composable
fun FocusScreen(onNavigate: (String) -> Unit) {
    val vm: FocusViewModel = viewModel(factory = FocusViewModel.Factory)
    val timer by vm.timer.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ScreenHeader(
            title = "Focus",
            subtitle = "Deep work in blocks you choose — not forced Pomodoros.",
            trailing = {
                IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
        )

        CoreCard(Modifier.padding(top = 8.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "%02d:%02d".format(timer.secondsLeft / 60, timer.secondsLeft % 60),
                    style = MaterialTheme.typography.displayLarge,
                    color = if (timer.onBreak) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (timer.onBreak) "Break" else "Focus block",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { vm.switchToBreak() }) {
                        Icon(Icons.Outlined.Timer, contentDescription = null)
                        Text(" Break")
                    }
                    Button(onClick = { vm.startPause() }) {
                        Icon(
                            if (timer.running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                        )
                        Text(if (timer.running) " Pause" else " Start")
                    }
                    OutlinedButton(onClick = { vm.reset() }) {
                        Icon(Icons.Outlined.Stop, contentDescription = null)
                        Text(" Reset")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(15, 25, 45, 50, 90).forEach { minutes ->
                        FilterChip(
                            selected = timer.plannedMin == minutes && !timer.onBreak,
                            onClick = { vm.setPlannedMinutes(minutes) },
                            label = { Text("$minutes") },
                        )
                    }
                }
                if (timer.running) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Leaving this screen keeps the timer running — it survives navigation.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionHeader("Focus music")
        ContextMusicSection(
            title = "Deep Focus sounds",
            categoryName = "Deep Focus",
        )

        SectionHeader("Recent sessions")
        if (history.isEmpty()) {
            CoreCard {
                EmptyState(
                    Icons.Outlined.Timer,
                    "No focus sessions yet",
                    "Finished and abandoned blocks are recorded here — honest data only.",
                )
            }
        } else {
            history.take(10).forEach { session ->
                CoreCard(Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (session.completed) "Completed — " else "Partial — ") +
                                    "${session.actualMin} of ${session.plannedMin} min",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                java.time.Instant.ofEpochMilli(session.startedAt)
                                    .atZone(java.time.ZoneId.systemDefault())
                                    .format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm")),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
