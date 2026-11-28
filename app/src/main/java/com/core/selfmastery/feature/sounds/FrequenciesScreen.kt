package com.core.selfmastery.feature.sounds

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
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.audio.ToneEngine
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer

data class FrequencyPreset(
    val hz: Double,
    val label: String,
    val note: String,
)

data class BinauralPreset(
    val baseHz: Double,
    val beatHz: Double,
    val label: String,
    val note: String,
)

val Solfeggio = listOf(
    FrequencyPreset(432.0, "432 Hz", "A lower-tuned A. Many find it warmer and more relaxing."),
    FrequencyPreset(528.0, "528 Hz", "Popular for meditation backgrounds."),
    FrequencyPreset(639.0, "639 Hz", "Often used while journaling or reflecting."),
    FrequencyPreset(741.0, "741 Hz", "A brighter tone; some use it for focus sessions."),
    FrequencyPreset(852.0, "852 Hz", "Common in sleep-adjacent listening."),
    FrequencyPreset(963.0, "963 Hz", "A high, thin tone used in some meditation circles."),
)

val Binaurals = listOf(
    BinauralPreset(200.0, 2.0, "Delta 2 Hz", "Deep sleep range — if it helps you drift, use it with a sleep timer."),
    BinauralPreset(200.0, 6.0, "Theta 6 Hz", "Drowsy, meditative range."),
    BinauralPreset(250.0, 10.0, "Alpha 10 Hz", "Calm-alert range; some use it for light focus."),
    BinauralPreset(250.0, 20.0, "Beta 20 Hz", "Alert range; keep volume low."),
)

class FrequenciesViewModel(container: AppContainer) : ViewModel() {
    val engine: ToneEngine = container.toneEngine

    override fun onCleared() {
        engine.stop()
        super.onCleared()
    }

    companion object {
        val Factory = VM.factory { FrequenciesViewModel(it) }
    }
}

@Composable
fun FrequenciesScreen(onNavigate: (String) -> Unit) {
    val vm: FrequenciesViewModel = viewModel(factory = FrequenciesViewModel.Factory)

    var volume by rememberSaveable { mutableFloatStateOf(0.5f) }
    var playingLabel by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Frequencies",
                subtitle = "Pure tones and binaural experiments.",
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.padding(6.dp))
                        Text(
                            if (playingLabel == null) "Nothing playing" else playingLabel!!,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (playingLabel != null) {
                            IconButton(onClick = {
                                vm.engine.stop()
                                playingLabel = null
                            }) {
                                Icon(Icons.Outlined.Stop, contentDescription = "Stop")
                            }
                        }
                    }
                    Text(
                        "Volume: ${(volume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            vm.engine.setVolume(it)
                        },
                    )
                }
            }
        }

        item {
            SectionHeader("Pure tones")
            Text(
                "Honest label: these are listening experiences. There is no proven medical or " +
                    "hormonal effect — judge them by how they serve your session.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        items(Solfeggio.size, key = { Solfeggio[it].hz.toInt() }) { index ->
            val preset = Solfeggio[index]
            ToneRow(
                title = preset.label,
                note = preset.note,
                playing = playingLabel == preset.label,
                onPlay = {
                    vm.engine.startTone(preset.hz, preset.hz, volume)
                    playingLabel = preset.label
                },
            )
        }

        item {
            SectionHeader("Binaural (stereo headphones required)")
            Text(
                "A different tone in each ear — the brain perceives a slow pulse. Effects vary " +
                    "by person; keep volume comfortable and stop if anything feels off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        items(Binaurals.size, key = { Binaurals[it].beatHz.toInt() }) { index ->
            val preset = Binaurals[index]
            ToneRow(
                title = "${preset.label} (${preset.baseHz.toInt()} Hz ± ${preset.beatHz} Hz)",
                note = preset.note,
                playing = playingLabel == preset.label,
                onPlay = {
                    vm.engine.startTone(preset.baseHz, preset.baseHz + preset.beatHz, volume)
                    playingLabel = preset.label
                },
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Hearing safety: prolonged listening at high volume can damage hearing. Moderation is the master's way.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ToneRow(title: String, note: String, playing: Boolean, onPlay: () -> Unit) {
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(14.dp),
        color = if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
