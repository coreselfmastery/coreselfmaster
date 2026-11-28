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
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.automirrored.outlined.Send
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
import kotlin.math.PI
import kotlin.math.sin

/**
 * Hands-free conversation with CORE AI.
 *
 * Voice output is on-device TTS. Voice input uses the phone's speech service
 * with a strong offline preference; if that service is missing, permission is
 * denied, or the owner prefers typing, the normal chat remains one tap away.
 * The app itself still requests no network permission.
 */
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
    val motion = LocalCoreMotion.current

    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var canRecognise by remember {
        mutableStateOf(runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false))
    }
    var typed by remember { mutableStateOf("") }

    val lastReply = messages.lastOrNull { !it.fromUser }?.text
    // The last reply was spoken before this dialog opened; do not repeat it.
    var spokenReply by remember { mutableStateOf(lastReply) }

    LaunchedEffect(Unit) {
        if (settings.voiceEnabled && settings.speakAiReplies) {
            voice?.configure(true, settings.voiceRate, settings.voicePitch)
            voice?.speak("Voice mode ready. Ask me anything.")
        }
    }

    // Speak only replies that arrive while this dialog is open.
    LaunchedEffect(lastReply, settings.speakAiReplies, settings.voiceEnabled) {
        if (
            settings.voiceEnabled &&
            settings.speakAiReplies &&
            !lastReply.isNullOrBlank() &&
            lastReply != spokenReply
        ) {
            voice?.configure(true, settings.voiceRate, settings.voicePitch)
            voice?.speak(lastReply)
            spokenReply = lastReply
        }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notice = "Microphone ready. Tap the mic again."
        } else {
            notice = "Microphone permission denied. Type in the chat instead."
        }
        listening = false
    }

    val recognizer = remember {
        runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.destroy() }
            voice?.stop()
        }
    }

    fun submit(text: String) {
        val value = text.trim()
        if (value.isBlank() || thinking) return
        typed = ""
        partial = ""
        listening = false
        runCatching { recognizer?.stopListening() }
        onSend(value)
    }

    fun startListening() {
        voice?.stop()
        val recognizerInstance = recognizer
        if (recognizerInstance == null || !canRecognise) {
            notice = "Speech recognition is not available on this phone. Type in the chat instead."
            canRecognise = false
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        partial = ""
        notice = null
        listening = true
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizerInstance.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                notice = "Listening…"
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                listening = false
            }

            override fun onError(error: Int) {
                listening = false
                notice = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "The speech service is offline. Type in the chat instead."
                    else -> "Speech service unavailable. Type in the chat instead."
                }
            }

            override fun onResults(results: android.os.Bundle?) {
                listening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                partial = text
                if (text.isNotBlank()) {
                    notice = null
                    submit(text)
                }
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) partial = text
            }

            override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
        })
        runCatching { recognizerInstance.startListening(intent) }
            .onFailure {
                listening = false
                notice = "Could not start the microphone. Type in the chat instead."
            }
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
                            "Speak. I am listening.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF7F2E7),
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color(0xFFA8ADB8))
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PulseOrb(active = listening || thinking, size = 220.dp)
                    Spacer(Modifier.height(8.dp))
                    Waveform(active = listening || thinking, accent = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        when {
                            thinking -> "Thinking…"
                            listening -> "Listening…"
                            else -> "Tap the mic and speak"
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
                            if (listening) {
                                runCatching { recognizer?.stopListening() }
                                listening = false
                            } else {
                                startListening()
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
                            if (listening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = if (listening) "Stop listening" else "Start listening",
                            tint = Color(0xFF101114),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Voice input uses your phone's speech service and prefers offline. " +
                            "The app itself has no network permission.",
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

/** Six bars that react only while CORE is listening or thinking. */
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
