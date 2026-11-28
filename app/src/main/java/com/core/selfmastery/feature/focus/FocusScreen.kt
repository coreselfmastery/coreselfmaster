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
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.core.selfmastery.core.focus.FocusSnapshot
import com.core.selfmastery.core.focus.FocusTimerScheduler
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import com.core.selfmastery.feature.music.ContextMusicSection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FocusViewModel(container: AppContainer) : ViewModel() {
    private val repo: FocusRepository = container.focusRepository
    private val taskRepo: TaskRepository = container.taskRepository
    private val store = container.focusTimerStore
    private val appContext = container.context
    private val notifications = container.notificationHelper

    data class TimerState(
        val plannedMin: Int = 25,
        val running: Boolean = false,
        val secondsLeft: Int = 25 * 60,
        val onBreak: Boolean = false,
        val taskId: Long? = null,
    )

    private val _timer = kotlinx.coroutines.flow.MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer

    val history: StateFlow<List<FocusSessionEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeTasks = taskRepo.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var startedAtMs: Long = 0
    private var tickJob: Job? = null

    init {
        restoreRunningBlock()
    }

    private fun restoreRunningBlock() {
        val snapshot = store.snapshot() ?: return
        val remaining = ((snapshot.endsAt - System.currentTimeMillis() + 999) / 1000).toInt()
        if (remaining <= 0) {
            completeBlock(store.finish() ?: return)
            return
        }
        startedAtMs = snapshot.startedAt
        _timer.value = TimerState(
            plannedMin = snapshot.plannedMin,
            running = true,
            secondsLeft = remaining,
            onBreak = snapshot.onBreak,
            taskId = snapshot.taskId,
        )
        startTicker()
    }

    fun setPlannedMinutes(minutes: Int) {
        if (_timer.value.running) return
        _timer.value = TimerState(
            plannedMin = minutes,
            secondsLeft = minutes * 60,
        )
    }

    fun selectTask(taskId: Long?) {
        if (_timer.value.running) return
        _timer.value = _timer.value.copy(taskId = taskId)
    }

    fun startPause() {
        val t = _timer.value
        if (t.running) {
            tickJob?.cancel()
            store.stop()
            FocusTimerScheduler.cancel(appContext)
            _timer.value = t.copy(running = false)
            return
        }
        if (t.secondsLeft <= 0) {
            _timer.value = TimerState(plannedMin = t.plannedMin)
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = (t.plannedMin * 60 - t.secondsLeft).coerceAtLeast(0)
        startedAtMs = now - elapsed * 1000L
        val endsAt = now + t.secondsLeft * 1000L
        store.start(startedAtMs, endsAt, t.plannedMin, t.onBreak, t.taskId)
        FocusTimerScheduler.schedule(appContext, endsAt)
        _timer.value = t.copy(running = true)
        startTicker()
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                val current = _timer.value
                if (!current.running) return@launch
                val snapshot = store.snapshot()
                val remaining = if (snapshot != null) {
                    ((snapshot.endsAt - System.currentTimeMillis() + 999) / 1000).toInt()
                } else {
                    current.secondsLeft - 1
                }
                if (remaining <= 0) {
                    val finished = store.finish()
                    FocusTimerScheduler.cancel(appContext)
                    if (finished != null) {
                        completeBlock(finished)
                    } else {
                        _timer.value = TimerState(plannedMin = current.plannedMin)
                    }
                    return@launch
                }
                _timer.value = current.copy(secondsLeft = remaining)
            }
        }
    }

    fun reset() {
        tickJob?.cancel()
        val t = _timer.value
        val snapshot = store.snapshot()
        val elapsedSec = if (t.onBreak) {
            0
        } else {
            (t.plannedMin * 60 - t.secondsLeft).coerceAtLeast(0)
        }
        if (elapsedSec >= 60) {
            logSession(
                startedAt = snapshot?.startedAt ?: startedAtMs,
                plannedMin = t.plannedMin,
                actualMin = elapsedSec / 60,
                taskId = snapshot?.taskId ?: t.taskId,
                completed = false,
            )
        }
        store.stop()
        FocusTimerScheduler.cancel(appContext)
        _timer.value = TimerState(plannedMin = t.plannedMin)
    }

    fun switchToBreak() {
        tickJob?.cancel()
        val t = _timer.value
        val snapshot = store.snapshot()
        val elapsedSec = (t.plannedMin * 60 - t.secondsLeft).coerceAtLeast(0)
        if (!t.onBreak && elapsedSec >= 60) {
            logSession(
                startedAt = snapshot?.startedAt ?: startedAtMs,
                plannedMin = t.plannedMin,
                actualMin = elapsedSec / 60,
                taskId = snapshot?.taskId ?: t.taskId,
                completed = false,
            )
        }
        store.stop()
        FocusTimerScheduler.cancel(appContext)
        _timer.value = TimerState(
            plannedMin = 5,
            secondsLeft = 5 * 60,
            onBreak = true,
        )
    }

    private fun completeBlock(snapshot: FocusSnapshot) {
        if (!snapshot.onBreak) {
            logSession(
                startedAt = snapshot.startedAt,
                plannedMin = snapshot.plannedMin,
                actualMin = snapshot.plannedMin,
                taskId = snapshot.taskId,
                completed = true,
            )
        }
        notifications.showFocusComplete(snapshot.onBreak, snapshot.plannedMin)
        val nextPlanned = if (snapshot.onBreak) 25 else snapshot.plannedMin
        _timer.value = TimerState(
            plannedMin = nextPlanned,
            secondsLeft = nextPlanned * 60,
        )
    }

    private fun logSession(
        startedAt: Long,
        plannedMin: Int,
        actualMin: Int,
        taskId: Long?,
        completed: Boolean,
    ) {
        if (actualMin < 1) return
        viewModelScope.launch {
            repo.log(startedAt, plannedMin, actualMin, taskId = taskId, completed = completed)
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
    val activeTasks by vm.activeTasks.collectAsStateWithLifecycle()
    val progress = if (timer.plannedMin > 0) {
        (1f - timer.secondsLeft / (timer.plannedMin * 60f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val todaySessions = history.count { session ->
        session.completed && Instant.ofEpochMilli(session.startedAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate() == LocalDate.now()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ScreenHeader(
            title = "Focus",
            subtitle = "Deep work in blocks you choose — not forced Pomodoros.",
            onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) },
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
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .height(6.dp),
                    color = if (timer.onBreak) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                if (todaySessions > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (todaySessions == 1) "1 completed block today"
                        else "$todaySessions completed blocks today",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                            enabled = !timer.running,
                            onClick = { vm.setPlannedMinutes(minutes) },
                            label = { Text("$minutes") },
                        )
                    }
                }
                if (activeTasks.isNotEmpty() && !timer.onBreak) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Link this block to a task (optional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(activeTasks.take(8).size) { index ->
                            val task = activeTasks[index]
                            FilterChip(
                                selected = timer.taskId == task.id,
                                enabled = !timer.running,
                                onClick = {
                                    vm.selectTask(if (timer.taskId == task.id) null else task.id)
                                },
                                label = { Text(task.title.take(28), maxLines = 1) },
                            )
                        }
                    }
                }
                if (timer.running) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The timer runs in the background and restores after an app restart. A notification confirms the end.",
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
