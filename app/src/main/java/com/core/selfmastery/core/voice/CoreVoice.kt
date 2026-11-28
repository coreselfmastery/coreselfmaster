package com.core.selfmastery.core.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Thin, safe wrapper around the platform [TextToSpeech] engine.
 *
 * Design rules:
 *  - On-device only. The app never requests the network permission; if the
 *    owner has no TTS engine installed, [available] stays false and callers
 *    simply skip speaking. Nothing crashes.
 *  - One engine per process. Creating a TTS engine is expensive on a 3 GB
 *    phone, so screens share the instance from the app container.
 *  - Speech is always optional and always interruptible. The engine is used for
 *    short prompts (alarm greeting, breath cues, AI replies), never long
 *    narration.
 */
/** Provides the shared engine to screens without passing it through every call site. */
val LocalCoreVoice = staticCompositionLocalOf<CoreVoice?> { null }

class CoreVoice(context: Context) {

    private val appContext = context.applicationContext

    @Volatile
    private var engine: TextToSpeech? = null

    @Volatile
    var ready: Boolean = false
        private set

    @Volatile
    var available: Boolean = false
        private set

    @Volatile
    var enabled: Boolean = true
        private set

    @Volatile
    var rate: Float = 0.95f
        private set

    @Volatile
    var pitch: Float = 0.72f
        private set

    private val initialising = AtomicBoolean(false)
    private var pending: PendingSpeech? = null

    val isSpeaking: Boolean
        get() = engine?.isSpeaking == true

    fun configure(enabled: Boolean, rate: Float, pitch: Float = 1.0f) {
        this.enabled = enabled
        this.rate = rate.coerceIn(0.5f, 1.6f)
        this.pitch = pitch.coerceIn(0.55f, 1.2f)
        if (!enabled) stop()
        applyRatePitch()
    }

    /** Lazily create the engine. Safe to call on every screen. */
    fun ensureReady() {
        if (ready || !initialising.compareAndSet(false, true)) return
        engine = TextToSpeech(appContext) { status ->
            val tts = engine
            if (status == TextToSpeech.SUCCESS && tts != null) {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = Unit
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = Unit
                })
                val locale = when {
                    tts.isLanguageAvailable(Locale.getDefault()) >= TextToSpeech.LANG_AVAILABLE -> Locale.getDefault()
                    tts.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE -> Locale.US
                    else -> null
                }
                if (locale != null) {
                    tts.language = locale
                    runCatching { selectOfflineVoice(tts, locale)?.let { tts.voice = it } }
                    applyRatePitch()
                    ready = true
                    available = true
                    pending?.let { speak(it.text, it.flush) }
                    pending = null
                } else {
                    available = false
                }
            } else {
                available = false
            }
            initialising.set(false)
        }
    }

    /**
     * Speak [text]. When the engine is still starting, the most recent request
     * is kept and spoken as soon as it is ready.
     */
    fun speak(text: String, flush: Boolean = true) {
        if (!enabled || text.isBlank()) return
        ensureReady()
        val tts = engine
        if (!ready || tts == null) {
            pending = PendingSpeech(text, flush)
            return
        }
        speakInternal(tts, text, flush)
    }

    fun speakCue(text: String) = speak(text, flush = true)

    fun stop() {
        pending = null
        runCatching { engine?.stop() }
    }

    fun shutdown() {
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
    }

    /**
     * Prefer a local, non-network voice. When the engine exposes a male voice,
     * pick the highest-quality one; otherwise the low pitch set in settings
     * gives every engine a deeper, calmer read.
     */
    private fun selectOfflineVoice(tts: TextToSpeech, locale: Locale): Voice? {
        val voices = runCatching { tts.voices }.getOrNull() ?: return null
        val offline = voices.filter {
            !it.isNetworkConnectionRequired && !it.name.contains("network", ignoreCase = true)
        }
        if (offline.isEmpty()) return null
        return offline
            .filter { it.locale.language == locale.language }
            .ifEmpty { offline.filter { it.locale.language == "en" } }
            .ifEmpty { offline }
            .sortedWith(
                compareByDescending<Voice> {
                    it.name.contains("male", ignoreCase = true) ||
                        it.features.any { feature -> feature.contains("male", ignoreCase = true) }
                }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )
            .firstOrNull()
    }

    private fun applyRatePitch() {
        runCatching {
            engine?.setSpeechRate(rate)
            engine?.setPitch(pitch)
        }
    }

    private fun speakInternal(tts: TextToSpeech, text: String, flush: Boolean) {
        @Suppress("DEPRECATION")
        tts.speak(
            text,
            if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
            null,
            UUID.randomUUID().toString(),
        )
    }

    private data class PendingSpeech(val text: String, val flush: Boolean)
}
