package com.core.selfmastery.feature.hydration

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.theme.WaterBlue
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HydrationUiState(
    val todayMl: Int = 0,
    val targetMl: Int = 2500,
    val entries: List<WaterEntry> = emptyList(),
    val weekTotals: List<Int> = emptyList(),
) {
    val progress: Float get() = if (targetMl > 0) (todayMl.toFloat() / targetMl).coerceIn(0f, 1f) else 0f
}

class HydrationViewModel(container: AppContainer) : ViewModel() {
    private val waterRepo: WaterRepository = container.waterRepository
    private val settingsRepo: SettingsRepository = container.settingsRepository

    val uiState: StateFlow<HydrationUiState> = combine(
        waterRepo.observeTodayTotal(),
        waterRepo.observeTodayEntries(),
        waterRepo.observeDailyTotals(7),
        settingsRepo.settingsFlow,
    ) { total, entries, daily, settings ->
        HydrationUiState(
            todayMl = total,
            targetMl = settings.waterTargetMl,
            entries = entries,
            weekTotals = daily.map { it.totalMl },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HydrationUiState())

    fun add(ml: Int, type: String = "WATER") = viewModelScope.launch { waterRepo.add(ml, type) }
    fun delete(id: Long) = viewModelScope.launch { waterRepo.delete(id) }

    companion object {
        val Factory = VM.factory { HydrationViewModel(it) }
    }
}

@Composable
fun HydrationScreen(onNavigate: (String) -> Unit) {
    val vm: HydrationViewModel = viewModel(factory = HydrationViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.HOME) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Hydration", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Water is discipline made physical.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            CoreCard(Modifier.padding(top = 14.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    AnimatedBottle(progress = state.progress)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "%.2f L of %.1f L".format(state.todayMl / 1000f, state.targetMl / 1000f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "${state.todayMl} ml  •  ${if (state.targetMl > 0) state.todayMl * 100 / state.targetMl else 0}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.progress >= 1f) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Target met. Well held.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item { SectionHeader("Quick add") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(150 to "Sip", 250 to "Glass", 500 to "Bottle", 750 to "Big bottle").forEach { (ml, label) ->
                    Surface(
                        onClick = { vm.add(ml) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            Modifier.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Outlined.WaterDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text("$ml", style = MaterialTheme.typography.labelLarge)
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Other drinks (tracked separately, not counted as water)") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("TEA" to "Tea", "COFFEE" to "Coffee", "MILK" to "Milk").forEach { (type, label) ->
                    Surface(
                        onClick = { vm.add(200, type) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            "$label 200",
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }

        item { SectionHeader("Last 7 days") }
        item { WeekBars(totals = state.weekTotals, target = state.targetMl) }

        item { SectionHeader("Today's log") }
        if (state.entries.isEmpty()) {
            item {
                CoreCard { EmptyState(Icons.Outlined.WaterDrop, "Nothing logged yet", "Tap a quick-add button above.") }
            }
        } else {
            items(state.entries.size, key = { state.entries[it].id }) { index ->
                val entry = state.entries[index]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        TimeUtils.formatTime(entry.timestamp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (entry.drinkType == "WATER") "${entry.amountMl} ml" else "${entry.amountMl} ml ${entry.drinkType.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    IconButton(onClick = { vm.delete(entry.id) }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete entry",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            TextButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.SETTINGS) }) {
                Text("Set target and reminders")
            }
            Text(
                "Reminder: needs differ by body and climate; the default 2.5 L is a starting point, not a rule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}

/** GPU-friendly animated bottle: a single Canvas with an animated fill level. */
@Composable
private fun AnimatedBottle(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(650),
        label = "bottleFill",
    )
    Canvas(modifier = Modifier
        .fillMaxWidth()
        .height(190.dp)) {
        val bottleWidth = size.width * 0.52f
        val left = (size.width - bottleWidth) / 2
        val top = size.height * 0.12f
        val bodyHeight = size.height * 0.80f
        val radius = CornerRadius(36f, 36f)

        // Bottle outline
        drawRoundRect(
            color = WaterBlue.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = Size(bottleWidth, bodyHeight),
            cornerRadius = radius,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f),
        )
        // Neck
        drawRoundRect(
            color = WaterBlue.copy(alpha = 0.35f),
            topLeft = Offset(left + bottleWidth * 0.30f, top - size.height * 0.06f),
            size = Size(bottleWidth * 0.40f, size.height * 0.08f),
            cornerRadius = CornerRadius(10f, 10f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f),
        )
        // Water fill
        val fillHeight = bodyHeight * animated
        if (fillHeight > 0f) {
            drawRoundRect(
                color = WaterBlue.copy(alpha = 0.75f),
                topLeft = Offset(left + 2.5f, top + bodyHeight - fillHeight),
                size = Size(bottleWidth - 5f, fillHeight),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun WeekBars(totals: List<Int>, target: Int) {
    CoreCard {
        Canvas(modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)) {
            if (totals.isEmpty()) return@Canvas
            val max = maxOf(target.toFloat(), totals.max().toFloat(), 1f)
            val barWidth = size.width / (totals.size * 1.6f)
            val gap = (size.width - barWidth * totals.size) / (totals.size + 1)
            totals.forEachIndexed { index, total ->
                val h = (total / max) * (size.height - 24f)
                drawRoundRect(
                    color = if (total >= target) WaterBlue else WaterBlue.copy(alpha = 0.45f),
                    topLeft = Offset(gap + index * (barWidth + gap), size.height - h - 6f),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }
        }
        Text(
            totals.joinToString("  ") { "${it / 1000.0}".take(4) + "L" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
