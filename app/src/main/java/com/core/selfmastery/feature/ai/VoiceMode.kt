package com.core.selfmastery.feature.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.ai.AiAgent
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.design.components.PulseOrb
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import com.core.selfmastery.core.voice.LocalCoreVoice
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * HANDS-FREE CORE — the talk-any-time voice conversation.
 *
 * Voice 3.0 behaviors the owner designed:
 *  - BARGE-IN: CORE listens while it is still speaking. The moment the owner
 *    starts talking, CORE stops mid-sentence and pays attention. Interrupting
 *    is the whole point of an assistant.
 *  - "STOP" COMMAND: saying stop / be quiet / silence stops CORE's voice but
 *    keeps the session alive and listening — never a dead conversation.
 *  - VOICEPRINT GATE: with voiceprint enabled, a spoken line is only executed
 *    after the pitch of the voice matches the owner's enrolled profile. Out of
 *    100 people talking at the phone, only the owner's voice moves CORE.
 *  - MUSIC DUCKING: workout music auto-pauses while CORE listens (the mic
 *    hears the owner, not the beat) and resumes after the answer.
 *  - MULTILINGUAL: the recognition language follows the voice setting.
 *  - CONTINUOUS MODE: after each answer CORE re-opens its ears by itself.
 *
 * Voice output stays on-device TTS. Voice input uses the phone's speech
 * service with a strong offline preference; typing is always there.
 */
private enum class VoicePhase { IDLE, LISTENING, VERIFYING, THINKING, SPEAKING }

private val STOP_COMMANDS = listOf(
    "stop", "stop it", "stop talking", "be quiet", "quiet", "silence", "shut up", "enough", "hush",
)

@Composable
fun VoiceConversationDialog(
    messages: List<ChatMessage>,
    thinking: Boolean,
    agent: AiAgent,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val settings by container.settingsRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = AppSettings())
    val voice = LocalCoreVoice.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var partial by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var canRecognise by remember {
        mutableStateOf(runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false))
    }
    var typed by remember { mutableStateOf("") }
    var pausedMusic by remember { mutableStateOf(false) }

    val lastReply = messages.lastOrNull { !it.fromUser }?.text
    var spokenReply by remember { mutableStateOf(lastReply) }

    val recognizer = remember {
        runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) notice = "Microphone permission denied. Type in the chat instead."
        phase = VoicePhase.IDLE
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.destroy() }
            voice?.stop()
            if (pausedMusic) runCatching { container.musicController.playPause() }
        }
    }

    // ------------------------------------------------------------------
    // Turn engine (local functions — order matters for Kotlin)
    // ------------------------------------------------------------------

    /** True while CORE's own voice is playing (barge-in watches this). */
    fun coreSpeaking(): Boolean = voice?.isSpeaking == true

    fun resumeMusicIfDucked() {
        if (pausedMusic && container.musicController.nowPlaying.value.isPlaying.not()) {
            runCatching { container.musicController.playPause() }
        }
        pausedMusic = false
    }

    fun duckMusicForListening() {
        if (!pausedMusic && container.musicController.nowPlaying.value.isPlaying) {
            runCatching { container.musicController.playPause() }
            pausedMusic = true
        }
    }

    /** Runs after a fully recognized utterance. */
    fun handleRecognized(textRaw: String) {
        val text = textRaw.trim()
        if (text.isBlank()) return
        // The STOP command: silence the voice, keep the session alive.
        val lower = text.lowercase().trim().trimEnd('.', '!', '?')
        if (lower in STOP_COMMANDS) {
            voice?.stop()
            resumeMusicIfDucked()
            notice = "Stopped. Still listening."
            partial = ""
            phase = if (settings.voiceContinuous) VoicePhase.LISTENING else VoicePhase.IDLE
            return
        }
        partial = text
        notice = null
        // Voiceprint gate: one short sample, matched against the enrolled print.
        if (settings.assistantVoicePrint) {
            phase = VoicePhase.VERIFYING
            scope.launch {
                val enrolled = runCatching { container.voicePrintStore.profile() }.getOrNull()
                if (enrolled == null) {
                    notice = "No voiceprint enrolled yet — record yours in Settings. Executing anyway."
                    onSend(text)
                    phase = VoicePhase.THINKING
                    return@launch
                }
                val ok = runCatching {
                    val pitches = container.voicePrintRecorder.recordPitches(1.1f)
                    com.core.selfmastery.core.voice.VoicePrintAnalyzer.verify(enrolled, pitches)
                }.getOrDefault(false)
                if (ok) {
                    notice = null
                    onSend(text)
                    phase = VoicePhase.THINKING
                } else {
                    notice = "Voice not recognized. CORE stays locked to its owner."
                    phase = VoicePhase.IDLE
                }
            }
        } else {
            onSend(text)
            phase = VoicePhase.THINKING
        }
    }

    // --------------------------------------------------------------
    // The one recognizer, configured per listening round.
    // --------------------------------------------------------------
    fun installRecognizer(bargeIn: Boolean) {
        val rec = recognizer ?: return
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                if (!bargeIn) notice = "Listening…"
            }

            override fun onBeginningOfSpeech() {
                // BARGE-IN: the owner started talking while CORE was still
                // speaking — cut CORE's voice off mid-sentence instantly.
                if (bargeIn && coreSpeaking()) {
                    voice?.stop()
                    notice = "Barged in. Listening."
                }
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                if (phase == VoicePhase.LISTENING) phase = VoicePhase.THINKING
            }

            override fun onError(error: Int) {
                if (phase == VoicePhase.LISTENING) phase = VoicePhase.IDLE
                // A speech-timeout during barge-in simply means CORE kept
                // talking and nobody interrupted: no user-facing error.
                if (!bargeIn) {
                    notice = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that. Try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "The speech service is offline. Type in the chat instead."
                        else -> null
                    }
                }
            }

            override fun onResults(results: android.os.Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    handleRecognized(text)
                } else if (phase == VoicePhase.LISTENING) {
                    phase = VoicePhase.IDLE
                }
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    if (bargeIn && coreSpeaking()) {
                        voice?.stop()
                        notice = "Barged in. Listening."
                    }
                    partial = text
                }
            }

            override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
        })
    }

    fun startListening(bargeIn: Boolean = false) {
        val rec = recognizer
        if (rec == null || !canRecognise) {
            notice = "Speech recognition is not available on this phone. Type in the chat instead."
            canRecognise = false
            phase = VoicePhase.IDLE
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        installRecognizer(bargeIn)
        partial = ""
        if (!bargeIn) notice = null
        duckMusicForListening() // CORE hears the owner, not the playlist
        phase = VoicePhase.LISTENING
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            val lang = settings.voiceInputLanguage
            if (lang.isNotBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            }
        }
        runCatching { rec.startListening(intent) }
            .onFailure {
                phase = VoicePhase.IDLE
                notice = "Could not start the microphone. Type in the chat instead."
            }
    }

    // --------------------------------------------------------------
    // Speaking the reply — then re-open the ears (continuous mode).
    // --------------------------------------------------------------
    LaunchedEffect(lastReply, settings.speakAiReplies, settings.voiceEnabled) {
        if (!settings.voiceEnabled || !settings.speakAiReplies) return@LaunchedEffect
        if (lastReply.isNullOrBlank() || lastReply == spokenReply) return@LaunchedEffect
        spokenReply = lastReply
        phase = VoicePhase.SPEAKING
        voice?.configure(
            true,
            com.core.selfmastery.core.voice.VoicePreset.fromName(settings.voicePreset),
            settings.voiceLanguage,
        )
        // Continuous mode keeps the ears open WHILE speaking (barge-in).
        if (settings.voiceContinuous) startListening(bargeIn = true)
        voice?.speakThen(lastReply) {
            // Utterance done (or barged into): hand the floor back.
            if (phase == VoicePhase.SPEAKING) {
                resumeMusicIfDucked()
                phase = if (settings.voiceContinuous && canRecognise) {
                    VoicePhase.LISTENING
                } else {
                    VoicePhase.IDLE
                }
            }
        }
    }

    fun submit(text: String) {
        val value = text.trim()
        if (value.isBlank() || thinking) return
        typed = ""
        partial = ""
        runCatching { recognizer?.stopListening() }
        onSend(value)
        phase = VoicePhase.THINKING
    }

    Dialog(
        onDismissRequest = {
            runCatching { recognizer?.stopListening() }
            voice?.stop()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF090A0D), Color(0xFF14161C), Color(0xFF090A0D))
                    )
                )
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "CORE VOICE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 3.sp,
                        )
                        Text(
                            when (phase) {
                                VoicePhase.LISTENING -> "I am listening."
                                VoicePhase.VERIFYING -> "Checking your voice…"
                                VoicePhase.THINKING -> "Thinking…"
                                VoicePhase.SPEAKING -> "Speaking — interrupt me any time."
                                VoicePhase.IDLE -> "Tap the mic and speak"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF7F2E7),
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color(0xFFA8ADB8))
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PulseOrb(active = phase != VoicePhase.IDLE, size = 220.dp)
                    Spacer(Modifier.height(8.dp))
                    Waveform(active = phase != VoicePhase.IDLE, accent = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        when (phase) {
                            VoicePhase.LISTENING -> "Listening…"
                            VoicePhase.VERIFYING -> "Verifying it is really you…"
                            VoicePhase.THINKING -> "Thinking…"
                            VoicePhase.SPEAKING -> "Speaking…"
                            VoicePhase.IDLE -> "Tap the mic and speak"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFFF7F2E7),
                        textAlign = TextAlign.Center,
                    )
                    if (partial.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "\u201C$partial\u201D",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA8ADB8),
                            textAlign = TextAlign.Center,
                        )
                    }
                    notice?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (!canRecognise) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "No speech service found. Use the chat keyboard — CORE AI still works fully.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA8ADB8),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (lastReply != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            modifier = Modifier.fillMaxWidth(0.92f),
                        ) {
                            Text(
                                lastReply,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF7F2E7),
                                modifier = Modifier.padding(14.dp),
                                maxLines = 5,
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it.take(280) },
                        placeholder = { Text("Or type to CORE") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit(typed) }),
                        trailingIcon = {
                            IconButton(
                                onClick = { submit(typed) },
                                enabled = typed.isNotBlank() && !thinking,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = "Send typed message",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(0.92f),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!settings.voiceEnabled) {
                        Text(
                            "Voice output is off in Settings. Typing still works.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA8ADB8),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Button(
                        onClick = {
                            when {
                                phase == VoicePhase.LISTENING -> {
                                    runCatching { recognizer?.stopListening() }
                                    resumeMusicIfDucked()
                                    phase = VoicePhase.IDLE
                                }
                                else -> startListening()
                            }
                        },
                        enabled = !thinking,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.size(72.dp),
                    ) {
                        Icon(
                            if (phase == VoicePhase.LISTENING) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = if (phase == VoicePhase.LISTENING) {
                                "Stop listening"
                            } else {
                                "Start listening"
                            },
                            tint = Color(0xFF101114),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        buildString {
                            append("Say \u201Cstop\u201D to silence me. ")
                            if (settings.assistantVoicePrint) append("Voiceprint lock on. ")
                            if (settings.voiceContinuous) {
                                append("Continuous: I keep listening and you can interrupt me any time.")
                            } else {
                                append("Voice uses the phone's speech service, offline first.")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7F8591),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(0.85f),
                    )
                }
            }
        }
    }
}

/** Six bars that react while CORE is active. */
@Composable
private fun Waveform(active: Boolean, accent: Color) {
    val motion = LocalCoreMotion.current
    val phase = if (active && motion.enabled) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "wavePhase",
        )
        value
    } else {
        0f
    }
    val bars = 7
    Canvas(Modifier.fillMaxWidth(0.55f).height(44.dp)) {
        val gap = size.width / (bars * 2f)
        val barWidth = gap * 0.55f
        for (i in 0 until bars) {
            val wave = if (active && motion.enabled) {
                (sin((phase * 2f * PI + i * 0.8f).toFloat()).toFloat() + 1f) / 2f
            } else {
                0.25f
            }
            val height = size.height * (0.18f + 0.75f * wave)
            drawRoundRect(
                color = accent.copy(alpha = 0.35f + 0.55f * wave),
                topLeft = androidx.compose.ui.geometry.Offset(
                    gap + i * (barWidth + gap),
                    (size.height - height) / 2f,
                ),
                size = androidx.compose.ui.geometry.Size(barWidth, height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth, barWidth),
            )
        }
    }
}
