package com.core.selfmastery.feature.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.AlarmChallenge
import com.core.selfmastery.core.design.theme.CoreTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen alarm ringer.
 *
 * Safety design (spec section 9):
 *  - rings for the configured duration (default 15 minutes) and then stops
 *    by itself — the owner is never trapped;
 *  - an emergency stop is always visible and works without any challenge;
 *  - the wake-up challenge only guards the "dismiss" path;
 *  - the wake lock is bounded to the ring duration and always released.
 */
class AlarmActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
    }

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var ringVm: AlarmRingViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            // API 26 fallback: the flags do the same on Android 8.0.
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)

        val vm = ViewModelProvider(this, AlarmRingViewModel.Factory)[AlarmRingViewModel::class.java]
        ringVm = vm

        setContent {
            CoreTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                val alarm = state.alarm

                // Pass the id from the launch intent into the view model once.
                LaunchedEffect(alarmId) { vm.load(alarmId) }

                var ringingStarted by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(alarm) {
                    if (alarm != null && !ringingStarted) {
                        ringingStarted = true
                        vm.onRingingStarted()
                        startRinging(alarm)
                    }
                }

                AlarmRingScreen(
                    alarm = alarm,
                    ringing = state.ringing,
                    onStop = {
                        stopRinging()
                        vm.markStopped()
                        vm.dismiss(onDone = { finish() })
                    },
                    onSnooze = {
                        stopRinging()
                        vm.markStopped()
                        vm.snooze(onDone = { finish() })
                    },
                    onEmergencyStop = {
                        stopRinging()
                        vm.markStopped()
                        vm.emergencyStop(onDone = { finish() })
                    },
                )
            }
        }
    }

    private fun startRinging(alarm: AlarmEntity) {
        if (mediaPlayer != null) return
        val ringMinutes = alarm.ringMinutes.coerceIn(1, 60)

        // Bounded wake lock: released on stop or automatically after the ring window.
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "core:alarm_ring")
            .apply { acquire(ringMinutes * 60_000L) }

        // Alarm sound: default system alarm sound, looping, USAGE_ALARM.
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                if (alarm.gradualVolume) setVolume(0.15f, 0.15f) else setVolume(1f, 1f)
                prepare()
                start()
            }
        }

        if (alarm.vibrate) startVibration()

        // Safety: automatically silence everything after the configured ring window.
        lifecycleScope.launch {
            repeat(ringMinutes * 60) {
                if (mediaPlayer == null) return@launch
                delay(1_000)
            }
            stopRinging()
            ringVm?.markStopped()
        }

        // Gradual volume ramp over the first 30 seconds.
        if (alarm.gradualVolume) {
            lifecycleScope.launch {
                var level = 0.15f
                repeat(29) {
                    delay(1_000)
                    if (mediaPlayer == null) return@launch
                    level = (level + 0.029f).coerceAtMost(1f)
                    runCatching { mediaPlayer?.setVolume(level, level) }
                }
            }
        }
    }

    private fun startVibration() {
        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = longArrayOf(0, 800, 400, 800, 1600)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopRinging() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }
}

@Composable
private fun AlarmRingScreen(
    alarm: AlarmEntity?,
    ringing: Boolean,
    onStop: () -> Unit,
    onSnooze: () -> Unit,
    onEmergencyStop: () -> Unit,
) {
    var challengeDone by rememberSaveable { mutableStateOf(false) }
    val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF101114),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (alarm == null) {
                Text("Alarm", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onEmergencyStop) { Text("Close") }
                return@Column
            }

            Text(
                time,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                alarm.label,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFF5C542),
                textAlign = TextAlign.Center,
            )
            if (!ringing) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Auto-stopped after ${alarm.ringMinutes} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9AA0A6),
                )
            }
            Spacer(Modifier.height(28.dp))

            if (alarm.challenge == AlarmChallenge.NONE || challengeDone) {
                Button(
                    onClick = onStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5C542)),
                ) { Text("I'm awake — stop", color = Color(0xFF101114)) }
            } else {
                ChallengeCard(
                    challenge = alarm.challenge,
                    level = alarm.challengeLevel,
                    onSolved = { challengeDone = true },
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onSnooze,
                    modifier = Modifier.weight(1f),
                ) { Text("Snooze ${alarm.snoozeMinutes} min") }
                OutlinedButton(
                    onClick = onEmergencyStop,
                    modifier = Modifier.weight(1f),
                ) { Text("Emergency stop") }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Emergency stop always works — no challenge required.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9AA0A6),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChallengeCard(challenge: String, level: Int, onSolved: () -> Unit) {
    var answer by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }

    val problem = remember(challenge, level) { generateChallenge(challenge, level) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Solve to unlock dismissal",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            problem.question,
            style = MaterialTheme.typography.displaySmall,
            color = Color(0xFFF5C542),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = answer,
            onValueChange = {
                answer = it
                error = false
            },
            label = { Text("Answer") },
            isError = error,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(0.7f),
        )
        if (error) {
            Spacer(Modifier.height(4.dp))
            Text("Not yet — try again", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (answer.trim().equals(problem.answer, ignoreCase = true)) onSolved()
                else {
                    error = true
                    answer = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5C542)),
        ) { Text("Check", color = Color(0xFF101114)) }
        Spacer(Modifier.height(6.dp))
        Text(
            "Stuck? Emergency stop below always works.",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA0A6),
        )
    }
}

private data class Challenge(val question: String, val answer: String)

private fun generateChallenge(kind: String, level: Int): Challenge {
    val rng = Random(System.nanoTime())
    return when (kind) {
        AlarmChallenge.MATH -> {
            val bound = when {
                level >= 3 -> 99
                level == 2 -> 49
                else -> 19
            }
            val a = rng.nextInt(bound) + 1
            val b = rng.nextInt(bound) + 1
            when {
                level >= 3 && rng.nextBoolean() -> Challenge("$a × $b", (a * b).toString())
                level >= 2 && rng.nextBoolean() -> Challenge("$a + $b", (a + b).toString())
                else -> Challenge("${a + b} − $b", a.toString())
            }
        }
        AlarmChallenge.PHRASE -> {
            val phrases = listOf("I am awake", "discipline", "own the day", "no excuses", "rise now")
            val phrase = phrases[rng.nextInt(phrases.size)]
            Challenge("Type: \"$phrase\"", phrase)
        }
        else -> Challenge("", "")
    }
}
