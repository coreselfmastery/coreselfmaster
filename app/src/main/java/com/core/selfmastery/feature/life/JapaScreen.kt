package com.core.selfmastery.feature.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreHero
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.rememberCoreHaptics
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.navigation.Destinations

private val MANTRAS = listOf(
    "Om Namah Shivaya",
    "Hare Krishna",
    "Om Mani Padme Hum",
    "Gayatri Mantra",
    "Om Shanti",
)

/**
 * Nam Japa counter: one large tap target, 108-bead mala progress, optional
 * spoken count every 27 repetitions. Sessions are saved locally.
 */
@Composable
fun JapaScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val vm: JapaViewModel = viewModel(factory = JapaViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val voiceEnabled by vm.voiceEnabled.collectAsStateWithLifecycle()
    val voice = LocalCoreVoice.current
    val haptics = rememberCoreHaptics()
    val snackbar = remember { SnackbarHostState() }

    var count by rememberSaveable { mutableIntStateOf(0) }
    var malas by rememberSaveable { mutableIntStateOf(0) }
    var mantra by rememberSaveable { mutableStateOf(MANTRAS.first()) }
    var startedAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1_000)
            elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
        }
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.consumeMessage()
    }

    fun increment() {
        count++
        haptics.tap()
        container.sfx.tap(0.2f)
        if (count % 27 == 0) {
            if (voiceEnabled) voice?.speakCue("$count repetitions.")
            container.sfx.success()
        }
        if (count >= 108) {
            vm.save(108, mantra, elapsedSec)
            malas++
            count = 0
            startedAt = System.currentTimeMillis()
            elapsedSec = 0
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                ScreenHeader(
                    eyebrow = "LIFE • JAPA",
                    title = "Repeat the name",
                    subtitle = "One bead at a time. 108 completes a mala.",
                    onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }
            item {
                CoreHero {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Today", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${state.today + count}",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "total ${state.total + count} • ${state.sessions} saved sessions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("$malas", style = MaterialTheme.typography.headlineMedium)
                            Text("malas this sitting", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = { increment() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(268.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ProgressRing(
                                progress = count / 108f,
                                label = "$count",
                                subLabel = "of 108",
                                size = 244.dp,
                                stroke = 14.dp,
                                accent = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "Tap the circle, or use the buttons. The app speaks the count at every 27.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                ) {
                    OutlinedButton(
                        onClick = { if (count > 0) count-- },
                        modifier = Modifier.weight(1f),
                    ) { Text("−1") }
                    Button(
                        onClick = { increment() },
                        modifier = Modifier.weight(1f),
                    ) { Text("+1") }
                }
            }

            item {
                CoreCard(Modifier.padding(top = 12.dp)) {
                    Text("Mantra", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MANTRAS.forEach { item ->
                            PillChip(
                                text = item,
                                selected = mantra == item,
                                onClick = { mantra = item },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                vm.save(count, mantra, elapsedSec)
                                count = 0
                                startedAt = System.currentTimeMillis()
                                elapsedSec = 0
                            },
                            enabled = count > 0,
                            modifier = Modifier.weight(1f),
                        ) { Text("Save $count") }
                        OutlinedButton(
                            onClick = {
                                count = 0
                                startedAt = System.currentTimeMillis()
                                elapsedSec = 0
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Reset") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Session ${elapsedSec / 60}:%02d • stays on this phone".format(elapsedSec % 60),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                CoreCard(Modifier.padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Voice counts and haptics are optional. Turn voice off in Settings if you prefer silence.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
