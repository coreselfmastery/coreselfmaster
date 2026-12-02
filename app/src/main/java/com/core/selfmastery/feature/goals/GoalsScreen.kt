package com.core.selfmastery.feature.goals

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.GoalStreak
import com.core.selfmastery.core.data.GoalWithStatus
import com.core.selfmastery.core.data.GoalRepository
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * GOALS & TARGETS — with the MAKE-UP DAY rule built in: miss a day of a
 * 3+ day streak and the next day is a mandatory double-target make-up day.
 * Complete it and the chain survives; miss it and the streak resets to zero.
 */
class GoalsViewModel(private val repo: GoalRepository) : ViewModel() {

    private val _goals = MutableStateFlow<List<GoalWithStatus>>(emptyList())
    val goals: StateFlow<List<GoalWithStatus>> = _goals

    init {
        viewModelScope.launch {
            repo.ensureBuiltins()
            refresh()
        }
    }

    suspend fun refresh() {
        _goals.value = repo.statuses()
    }

    fun adjust(goalId: Long, delta: Int) {
        viewModelScope.launch {
            repo.adjust(goalId, delta)
            refresh()
        }
    }

    fun create(title: String, unit: String, target: Int) {
        viewModelScope.launch {
            repo.create(title, unit, target)
            refresh()
        }
    }

    fun archive(goalId: Long) {
        viewModelScope.launch {
            repo.archive(goalId)
            refresh()
        }
    }

    companion object {
        val Factory = VM.factory { c -> GoalsViewModel(c.goalRepository) }
    }
}

@Composable
fun GoalsScreen(onBack: () -> Unit) {
    val vm: GoalsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = GoalsViewModel.Factory)
    val goals by vm.goals.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("times") }
    var target by remember { mutableStateOf("1") }

    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "DISCIPLINE • GOALS",
                title = "Targets & streaks",
                subtitle = "Miss a day of a 3-day chain and tomorrow becomes a " +
                    "mandatory make-up day at double the target. Complete it or the streak resets.",
                onBack = onBack,
            )
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "${goals.count { it.status.targetTodayMet }} of ${goals.size} met today",
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(onClick = { showCreate = !showCreate }) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("New goal")
                }
            }
        }

        if (showCreate) {
            item {
                CoreCard(Modifier.padding(top = 10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(60) },
                        label = { Text("Goal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("times", "ml", "min", "pages", "reps").forEach { u ->
                            FilterChip(
                                selected = unit == u,
                                onClick = { unit = u },
                                label = { Text(u) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Daily target") },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(0.5f),
                    )
                    Row(
                        Modifier.padding(top = 10.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showCreate = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val t = title.trim()
                                val n = target.toIntOrNull() ?: 1
                                if (t.isNotBlank()) {
                                    vm.create(t, unit, n)
                                    title = ""
                                    target = "1"
                                    showCreate = false
                                }
                            },
                            enabled = title.isNotBlank(),
                        ) { Text("Create") }
                    }
                }
            }
        }

        if (goals.isEmpty()) {
            item {
                CoreCard(Modifier.padding(top = 14.dp)) {
                    Text(
                        "No goals yet. Add one above — or log servings with the built-in immunity goals.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(goals.size) { index ->
            val item = goals[index]
            GoalCard(
                item = item,
                onPlus = { vm.adjust(item.goal.id, 1) },
                onMinus = {
                    if (item.status.doneToday > 0) vm.adjust(item.goal.id, -1)
                },
                onArchive = if (item.goal.builtin) null else {
                    { vm.archive(item.goal.id) }
                },
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun GoalCard(
    item: GoalWithStatus,
    onPlus: () -> Unit,
    onMinus: () -> Unit,
    onArchive: (() -> Unit)?,
) {
    val status = item.status
    val ringColor = when {
        status.makeUpDay && status.targetTodayMet -> MaterialTheme.colorScheme.primary
        status.makeUpDay -> Color(0xFFFF7A6B) // alert coral — never yellow
        status.targetTodayMet -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF5B7A99)
    }
    CoreCard(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                if (status.makeUpDay) Icons.Filled.Architecture else Icons.Filled.Flag,
                size = 42.dp,
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.goal.title, style = MaterialTheme.typography.titleMedium)
                    if (item.goal.builtin) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                "built-in",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    GoalStreak.dayBand(status),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.makeUpDay && !status.targetTodayMet) {
                        Color(0xFFFF7A6B)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "${status.streak} day streak",
                        style = MaterialTheme.typography.labelLarge,
                        color = ringColor,
                    )
                }
            }
            ProgressRing(
                progress = if (status.requiredToday > 0) {
                    (status.doneToday.toFloat() / status.requiredToday).coerceIn(0f, 1f)
                } else 0f,
                accent = ringColor,
                size = 54.dp,
                stroke = 6.dp,
            )
            FilledTonalIconButton(onClick = onMinus, modifier = Modifier.padding(start = 6.dp).size(36.dp)) {
                Icon(Icons.Filled.Remove, "Remove one ${item.goal.unit}")
            }
            FilledTonalIconButton(onClick = onPlus, modifier = Modifier.padding(start = 6.dp).size(36.dp)) {
                Icon(Icons.Filled.Add, "Add one ${item.goal.unit}")
            }
        }
        onArchive?.let {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = it) {
                    Text("Archive", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
