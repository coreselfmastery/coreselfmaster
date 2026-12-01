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
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.audio.ToneEngine
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.alarm.WakeChallenges
import com.core.selfmastery.core.database.entity.AlarmChallenge
import com.core.selfmastery.core.design.theme.CoreTheme
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.util.StoicQuotes
import com.core.selfmastery.core.voice.LocalCoreVoice
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
    private var fallbackTone: ToneEngine? = null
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

        val voice = (application as CoreApp).container.coreVoice
        setContent {
            CompositionLocalProvider(LocalCoreVoice provides voice) {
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
    }

    private fun startRinging(alarm: AlarmEntity) {
        if (mediaPlayer != null || fallbackTone != null) return
        val ringMinutes = alarm.ringMinutes.coerceIn(1, 60)

        // Speak a short, time-aware greeting. This is on-device TTS: no network,
        // no account, and silently skipped when the owner has voice turned off.
        lifecycleScope.launch {
            runCatching {
                val container = (application as CoreApp).container
                val settings = container.settingsRepository.settingsFlow.first()
                if (settings.voiceEnabled && settings.speakAlarm) {
                    container.coreVoice.configure(settings.voiceEnabled, settings.voiceRate, settings.voicePitch)
                    val now = LocalTime.now()
                    val greeting = when (now.hour) {
                        in 4..11 -> "Good morning"
                        in 12..16 -> "Good afternoon"
                        in 17..21 -> "Good evening"
                        else -> "It is late"
                    }
                    val quote = StoicQuotes.forDate()
                    container.coreVoice.speak(
                        "$greeting. It is ${now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))}. " +
                            "${quote.text} ${quote.author}.",
                    )
                }
            }
        }

        // Bounded wake lock: released on stop or automatically after the ring window.
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "core:alarm_ring")
            .apply { acquire(ringMinutes * 60_000L) }

        // Alarm sound: default system alarm sound, looping, USAGE_ALARM.
        val soundStarted = runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: Settings.System.DEFAULT_ALARM_ALERT_URI
                ?: Settings.System.DEFAULT_NOTIFICATION_URI
            if (uri == null) return@runCatching false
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
            true
        }.getOrDefault(false)
        if (!soundStarted) {
            // A broken system sound must never mean a silent alarm.
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            fallbackTone = ToneEngine().apply { startTone(660.0, 880.0, 0.85f) }
        }

        if (alarm.vibrate) startVibration()

        // Safety: automatically silence everything after the configured ring window.
        lifecycleScope.launch {
            repeat(ringMinutes * 60) {
                if (mediaPlayer == null && fallbackTone == null) return@launch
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
        runCatching { fallbackTone?.stop() }
        fallbackTone = null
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
    var now by remember { mutableStateOf(LocalTime.now()) }
    val quote = remember { StoicQuotes.forDate() }
    val voice = LocalCoreVoice.current
    val motion = LocalCoreMotion.current

    // A live clock matters here: the owner should see the real time, not the
    // minute the alarm happened to fire.
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1_000)
        }
    }

    val transition = rememberInfiniteTransition(label = "wake")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wakePulse",
    )
    val ringScale = if (motion.enabled && ringing) pulse else 1f
    val palette = wakePalette(now.hour)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(palette)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.28f
            val base = size.minDimension * 0.16f * ringScale
            drawCircle(Gold.copy(alpha = 0.05f), radius = base * 2.4f)
            drawCircle(Gold.copy(alpha = 0.10f), radius = base * 1.7f, style = Stroke2(2f))
            drawCircle(Gold.copy(alpha = 0.22f), radius = base, style = Stroke2(1.5f))
            drawCircle(Gold.copy(alpha = 0.28f), radius = base * 0.42f)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (ringing) "WAKE UP" else "ALARM SILENCED",
                style = MaterialTheme.typography.labelMedium,
                color = Gold,
                letterSpacing = 4.sp,
            )
            Text(
                com.core.selfmastery.core.util.TimeUtils.formatHourMinute(now.hour, now.minute),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp),
                color = Ivory,
                fontWeight = FontWeight.Light,
                textAlign = TextAlign.Center,
            )
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.US)),
                style = MaterialTheme.typography.titleMedium,
                color = Gray,
            )

            if (alarm == null) {
                Text("Alarm", color = Ivory, style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = onEmergencyStop) { Text("Close") }
                return@Column
            }

            Text(
                alarm.label,
                style = MaterialTheme.typography.titleLarge,
                color = Gold,
                textAlign = TextAlign.Center,
            )
            if (!ringing) {
                Text(
                    "Stopped after ${alarm.ringMinutes} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gray,
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.07f),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "TODAY'S STANDARD",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        "\u201C${quote.text}\u201D",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ivory,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "— ${quote.author}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gray,
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = {
                            voice?.speakCue("${quote.text}. ${quote.author}.")
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Hear the quote", tint = Gold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            if (alarm.challenge == AlarmChallenge.NONE || challengeDone) {
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                ) {
                    Text("I'm awake — stop", color = Color(0xFF101114), fontWeight = FontWeight.SemiBold)
                }
            } else {
                ChallengeCard(
                    challenge = alarm.challenge,
                    level = alarm.challengeLevel,
                    onSolved = { challengeDone = true },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onSnooze,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Snooze ${alarm.snoozeMinutes} min") }
                OutlinedButton(
                    onClick = onEmergencyStop,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Emergency stop") }
            }
            Text(
                "Emergency stop always works — no challenge required.",
                style = MaterialTheme.typography.labelSmall,
                color = Gray,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val Gold = Color(0xFF2DD4BF)
private val Ivory = Color(0xFFF7F2E7)
private val Gray = Color(0xFFA8ADB8)

private fun wakePalette(hour: Int): List<Color> = when (hour) {
    in 4..6 -> listOf(Color(0xFF1A1630), Color(0xFF3A2A2E), Color(0xFF0E0D12))
    in 7..17 -> listOf(Color(0xFF101820), Color(0xFF2A2416), Color(0xFF0B0C10))
    in 18..20 -> listOf(Color(0xFF241726), Color(0xFF3A2718), Color(0xFF0B0C10))
    else -> listOf(Color(0xFF07080C), Color(0xFF151422), Color(0xFF05060A))
}

/** Local alias so the background canvas does not need a drawscope import. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.Stroke2(width: Float) =
    androidx.compose.ui.graphics.drawscope.Stroke(width)

@Composable
private fun ChallengeCard(challenge: String, level: Int, onSolved: () -> Unit) {
    var answer by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }

    val problem = remember(challenge, level) { WakeChallenges.generate(challenge, level) }
    var revealed by rememberSaveable(problem) { mutableStateOf(problem.reveal == null) }
    var revealLeft by rememberSaveable(problem) { mutableIntStateOf(problem.revealSeconds) }

    LaunchedEffect(problem) {
        if (problem.reveal != null) {
            while (revealLeft > 0) {
                delay(1_000)
                revealLeft--
            }
            revealed = true
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Solve to unlock dismissal",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Spacer(Modifier.height(12.dp))
        if (problem.reveal != null && !revealed) {
            Text(
                problem.reveal,
                style = MaterialTheme.typography.displaySmall,
                color = Color(0xFF2DD4BF),
            )
            Text(
                "Memorise · hiding in ${revealLeft}s",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF9AA0A6),
            )
        } else {
            Text(
                problem.prompt,
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF2DD4BF),
                textAlign = TextAlign.Center,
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (challenge == AlarmChallenge.SEQUENCE) {
                        KeyboardType.Number
                    } else {
                        KeyboardType.Text
                    }
                ),
                modifier = Modifier.fillMaxWidth(0.7f),
            )
        }
        if (error) {
            Spacer(Modifier.height(4.dp))
            Text("Not yet — try again", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = revealed,
            onClick = {
                if (WakeChallenges.matches(problem.answer, answer)) onSolved()
                else {
                    error = true
                    answer = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2DD4BF)),
        ) { Text("Check", color = Color(0xFF101114)) }
        Spacer(Modifier.height(6.dp))
        Text(
            "Stuck? Emergency stop below always works.",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA0A6),
        )
    }
}
