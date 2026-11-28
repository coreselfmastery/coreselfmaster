package com.core.selfmastery.feature.sounds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.audio.NoiseEngine
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Three-layer noise mixer. Each layer is an independent looping AudioTrack
 * (generated once, then zero-CPU), so mixing costs nothing until you touch it.
 */
class SoundscapesViewModel(container: AppContainer) : ViewModel() {
    val white: NoiseEngine = container.whiteNoise
    val pink: NoiseEngine = container.pinkNoise
    val brown: NoiseEngine = container.brownNoise

    private var sleepJob: Job? = null
    private val scope = CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob())

    fun setSleepTimer(minutes: Int?, onEnd: () -> Unit) {
        sleepJob?.cancel()
        if (minutes != null && minutes > 0) {
            sleepJob = scope.launch {
                delay(minutes * 60_000L)
                onEnd()
            }
        }
    }

    override fun onCleared() {
        sleepJob?.cancel()
        white.stop(); pink.stop(); brown.stop()
        super.onCleared()
    }

    companion object {
        val Factory = VM.factory { SoundscapesViewModel(it) }
    }
}

@Composable
fun SoundscapesScreen(onNavigate: (String) -> Unit) {
    val vm: SoundscapesViewModel = viewModel(factory = SoundscapesViewModel.Factory)
    val context = LocalContext.current

    var whiteVol by rememberSaveable { mutableFloatStateOf(0f) }
    var pinkVol by rememberSaveable { mutableFloatStateOf(0f) }
    var brownVol by rememberSaveable { mutableFloatStateOf(0f) }
    var active by rememberSaveable { mutableStateOf(false) }
    var sleepMin by rememberSaveable { mutableStateOf<Int?>(null) }

    val applyVolumes = {
        vm.white.setVolume(whiteVol)
        vm.pink.setVolume(pinkVol)
        vm.brown.setVolume(brownVol)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Soundscapes",
                subtitle = "Layered noise for sleep, focus and calm.",
                trailing = {
                    IconButton(onClick = { onNavigate(com.core.selfmastery.navigation.Destinations.LIBRARY) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }

        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                Column {
                    MixLayer(
                        name = "White noise",
                        hint = "Even, steady — masks sudden sounds",
                        volume = whiteVol,
                        enabled = active,
                        onVolumeChange = {
                            whiteVol = it
                            if (active) vm.white.setVolume(it)
                        },
                        onToggle = {
                            if (active) {
                                if (whiteVol > 0f) vm.white.start(NoiseEngine.NoiseType.WHITE, whiteVol, context)
                                else vm.white.stop()
                            } else vm.white.stop()
                        },
                    )
                    MixLayer(
                        name = "Pink noise",
                        hint = "Softer top end — like steady rainfall",
                        volume = pinkVol,
                        enabled = active,
                        onVolumeChange = {
                            pinkVol = it
                            if (active) vm.pink.setVolume(it)
                        },
                        onToggle = {
                            if (active) {
                                if (pinkVol > 0f) vm.pink.start(NoiseEngine.NoiseType.PINK, pinkVol, context)
                                else vm.pink.stop()
                            } else vm.pink.stop()
                        },
                    )
                    MixLayer(
                        name = "Brown noise",
                        hint = "Deep rumble — like distant ocean",
                        volume = brownVol,
                        enabled = active,
                        onVolumeChange = {
                            brownVol = it
                            if (active) vm.brown.setVolume(it)
                        },
                        onToggle = {
                            if (active) {
                                if (brownVol > 0f) vm.brown.start(NoiseEngine.NoiseType.BROWN, brownVol, context)
                                else vm.brown.stop()
                            } else vm.brown.stop()
                        },
                    )

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (active) {
                                vm.white.stop(); vm.pink.stop(); vm.brown.stop()
                                active = false
                            } else {
                                if (whiteVol > 0f) vm.white.start(NoiseEngine.NoiseType.WHITE, whiteVol, context)
                                if (pinkVol > 0f) vm.pink.start(NoiseEngine.NoiseType.PINK, pinkVol, context)
                                if (brownVol > 0f) vm.brown.start(NoiseEngine.NoiseType.BROWN, brownVol, context)
                                active = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        if (active) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Text("  Stop all")
                        } else {
                            Text("Start mix")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        val next = when (sleepMin) {
                            null -> 15; 15 -> 30; 30 -> 45; 45 -> 60; else -> null
                        }
                        sleepMin = next
                        vm.setSleepTimer(next) {
                            vm.white.stop(); vm.pink.stop(); vm.brown.stop()
                            active = false
                        }
                    }) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = null)
                        Text(sleepMin?.let { "  Fade out in $it min" } ?: "  Sleep timer (off)")
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    "All three layers are generated on your device — no downloads, no streaming, " +
                        "and near-zero battery once running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MixLayer(
    name: String,
    hint: String,
    volume: Float,
    enabled: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggle: () -> Unit,
) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${(volume * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = if (volume > 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            onValueChangeFinished = onToggle,
        )
    }
}
