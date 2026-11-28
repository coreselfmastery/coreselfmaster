package com.core.selfmastery.feature.hydration

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.data.WaterRepository
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.EmptyState
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.theme.WaterBlue
import com.core.selfmastery.core.design.theme.WaterBlueDeep
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.delay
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
    fun setTarget(ml: Int) = viewModelScope.launch { settingsRepo.setWaterTargetMl(ml) }

    companion object {
        val Factory = VM.factory { HydrationViewModel(it) }
    }
}

@Composable
fun HydrationScreen(onNavigate: (String) -> Unit) {
    val vm: HydrationViewModel = viewModel(factory = HydrationViewModel.Factory)
    val toast = com.core.selfmastery.core.design.components.rememberCoreToast()
    val state by vm.uiState.collectAsStateWithLifecycle()
    val sfx = (LocalContext.current.applicationContext as CoreApp).container.sfx

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "HYDRATION",
                title = "Water is discipline",
                subtitle = "Small sips, repeated. The body keeps the score.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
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

        item {
            HydrationTimingCard(entries = state.entries, todayMl = state.todayMl, targetMl = state.targetMl)
        }

        item { SectionHeader("Daily target") }
        item {
            CoreCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("How much water today?", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap a target. It saves immediately and drives the bottle, week bars and reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "%.1f L".format(state.targetMl / 1000f),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1500, 2000, 2500, 3000, 3500, 4000, 4500).forEach { ml ->
                        PillChip(
                            text = "%.1f L".format(ml / 1000f),
                            selected = state.targetMl == ml,
                            onClick = {
                                vm.setTarget(ml)
                                sfx.success()
                            },
                        )
                    }
                }
                Text(
                    "Default 2.5 L is a starting point. Adjust for heat, training and your body.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionHeader("Quick add") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(150 to "Sip", 250 to "Glass", 500 to "Bottle", 750 to "Big bottle").forEach { (ml, label) ->
                    Surface(
                        onClick = {
                            vm.add(ml)
                            sfx.waterDrop()
                            toast("+$ml ml logged")
                        },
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
                        onClick = {
                            vm.add(200, type)
                            sfx.tap()
                            toast("Drink logged")
                        },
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
                    IconButton(onClick = {
                        vm.delete(entry.id)
                        toast("Entry removed")
                    }) {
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

/**
 * Living water bottle: a slow surface wave, rising bubbles and a fill that
 * animates every time the owner logs a drink. One Canvas, no image assets.
 */
@Composable
private fun HydrationTimingCard(entries: List<WaterEntry>, todayMl: Int, targetMl: Int) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val first = entries.minByOrNull { it.timestamp }
    val last = entries.maxByOrNull { it.timestamp }
    val sinceMin = last?.let { ((now - it.timestamp) / 60_000L).toInt() }
    val gapMin = if (first != null && last != null && entries.size > 1) {
        (((last.timestamp - first.timestamp) / 60_000L) / (entries.size - 1)).toInt()
    } else null
    CoreCard {
        Text("Timing", style = MaterialTheme.typography.titleMedium)
        if (last == null) {
            Text(
                "No drink logged yet. Start with a glass and the clock begins.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Last drink ${TimeUtils.formatTime(last.timestamp)} • ${sinceMin ?: 0} min ago",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "First ${TimeUtils.formatTime(first!!.timestamp)} • " +
                    "average gap ${gapMin?.let { "$it min" } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if ((sinceMin ?: 0) >= 120 && todayMl < targetMl) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "It has been ${sinceMin} minutes. Drink water now, not later.",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Your pace is visible. Keep the gaps small and steady.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AnimatedBottle(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(750),
        label = "bottleFill",
    )
    val motion = com.core.selfmastery.core.design.theme.LocalCoreMotion.current
    val transition = rememberInfiniteTransition(label = "water")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waterWave",
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
    ) {
        val bottleWidth = size.width * 0.54f
        val left = (size.width - bottleWidth) / 2f
        val top = size.height * 0.15f
        val bodyHeight = size.height * 0.78f
        val radius = CornerRadius(42f, 42f)
        val outline = WaterBlue.copy(alpha = 0.42f)

        drawRoundRect(
            color = WaterBlue.copy(alpha = 0.08f),
            topLeft = Offset(left - 10f, top - 8f),
            size = Size(bottleWidth + 20f, bodyHeight + 16f),
            cornerRadius = CornerRadius(48f, 48f),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(left, top),
            size = Size(bottleWidth, bodyHeight),
            cornerRadius = radius,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(left + bottleWidth * 0.30f, top - size.height * 0.07f),
            size = Size(bottleWidth * 0.40f, size.height * 0.09f),
            cornerRadius = CornerRadius(12f, 12f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f),
        )

        val fillHeight = bodyHeight * animated
        if (fillHeight > 0f) {
            val fillTop = top + bodyHeight - fillHeight
            val waterPath = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left + 3f,
                        fillTop,
                        left + bottleWidth - 3f,
                        top + bodyHeight - 3f,
                        radius,
                    )
                )
            }
            clipPath(waterPath) {
                drawRect(
                    color = WaterBlueDeep.copy(alpha = 0.55f),
                    topLeft = Offset(left, fillTop + fillHeight * 0.30f),
                    size = Size(bottleWidth, fillHeight),
                )
                drawRect(
                    color = WaterBlue.copy(alpha = 0.80f),
                    topLeft = Offset(left, fillTop + 8f),
                    size = Size(bottleWidth, fillHeight),
                )
                val waveHeight = 10f + 4f * animated
                val steps = 26
                for (i in 0..steps) {
                    val x = left + bottleWidth * i / steps
                    val y = fillTop + kotlin.math.sin((i.toFloat() / steps * 2f * Math.PI + wave * 2f * Math.PI).toFloat()) * waveHeight
                    drawLine(
                        color = Color.White.copy(alpha = 0.24f),
                        start = Offset(x, y - 2f),
                        end = Offset(x, y + 2f),
                        strokeWidth = 4f,
                    )
                }
                if (motion.enabled) {
                    repeat(7) { index ->
                        val seed = (index * 37 + 11) % 100 / 100f
                        val bubbleProgress = (wave + seed) % 1f
                        val bx = left + bottleWidth * (0.20f + seed * 0.60f)
                        val by = top + bodyHeight - 12f - bubbleProgress * bodyHeight * animated * 0.78f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.24f * (1f - bubbleProgress * 0.6f)),
                            radius = 2.2f + seed * 3.4f,
                            center = Offset(bx, by),
                        )
                    }
                }
            }
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(left + bottleWidth * 0.16f, top + 18f),
            size = Size(bottleWidth * 0.10f, bodyHeight * 0.22f),
            cornerRadius = CornerRadius(6f, 6f),
        )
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
