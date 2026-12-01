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
 * CORE VOICE 2 — the app's offline voice.
 *
 * Design rules:
 *  - On-device only. The engine is the phone's installed TTS (Google/Samsung
 *    local neural voices); the app never downloads voices and never asks for
 *    the network. If no TTS engine exists, [available] stays false and callers
 *    simply skip speaking. Nothing crashes.
 *  - One engine per process. Creating a TTS engine is expensive on a 3 GB
 *    phone, so screens share the instance from the app container.
 *  - The "tiny model" is the best deep-voiced offline male engine voice the
 *    phone has, chosen automatically per language, then shaped by a preset
 *    (DEEP / CALM / NATURAL / CLEAR) so CORE sounds like a man — not the
 *    default robotic assistant voice.
 *  - Speech is always optional and always interruptible (barge-in support:
 *    [onDone] callbacks let the assistant stop listening to itself).
 */
/** Provides the shared engine to screens without passing it through every call site. */
val LocalCoreVoice = staticCompositionLocalOf<CoreVoice?> { null }

/** Voice presets: masculine, non-robotic read styles. */
enum class VoicePreset(val label: String, val pitch: Float, val rate: Float) {
    DEEP("Deep", pitch = 0.60f, rate = 0.90f),
    CALM("Calm", pitch = 0.72f, rate = 0.88f),
    NATURAL("Natural", pitch = 0.84f, rate = 0.95f),
    CLEAR("Clear", pitch = 0.95f, rate = 1.00f),
    ;

    companion object {
        fun fromName(raw: String?): VoicePreset =
            entries.firstOrNull { it.name == raw } ?: DEEP
    }
}

/** Languages the owner can force for CORE's voice. */
object VoiceLanguages {
    val CHOICES: List<Pair<String, String>> = listOf(
        "" to "System default",
        "en-US" to "English (US)",
        "en-GB" to "English (UK)",
        "en-IN" to "English (India)",
        "hi-IN" to "Hindi",
        "bn-BD" to "Bengali",
        "es-ES" to "Spanish",
        "fr-FR" to "French",
        "de-DE" to "German",
        "pt-BR" to "Portuguese",
        "ar-SA" to "Arabic",
        "ru-RU" to "Russian",
        "id-ID" to "Indonesian",
        "tr-TR" to "Turkish",
        "ur-PK" to "Urdu",
    )

    fun parse(tag: String): Locale? =
        if (tag.isBlank()) null
        else runCatching { Locale.forLanguageTag(tag) }.getOrNull()

    fun label(tag: String): String = CHOICES.firstOrNull { it.first == tag }?.second ?: tag
}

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
    var rate: Float = 0.90f
        private set

    @Volatile
    var pitch: Float = 0.60f
        private set

    /** Selected voice the current preset picked, for the settings preview label. */
    @Volatile
    var voiceName: String = ""
        private set

    @Volatile
    var preset: VoicePreset = VoicePreset.DEEP
        private set

    @Volatile
    var languageTag: String = ""
        private set

    /** Set when the current utterance is done speaking (barge-in support). */
    @Volatile
    var lastUtteranceDone: Long = 0L
        private set

    private val initialising = AtomicBoolean(false)
    private var pending: PendingSpeech? = null
    private var pendingDone: UtteranceDoneListener? = null

    val isSpeaking: Boolean
        get() = engine?.isSpeaking == true

    /** Compatibility API for existing callers (alarm receiver, screens). */
    fun configure(enabled: Boolean, rate: Float, pitch: Float = 1.0f) {
        this.enabled = enabled
        this.rate = rate.coerceIn(0.5f, 1.6f)
        this.pitch = pitch.coerceIn(0.55f, 1.2f)
        if (!enabled) stop()
        applyToEngine()
    }

    /** v1.0 API: preset + language, the settings-driven configuration. */
    fun configure(enabled: Boolean, preset: VoicePreset, languageTag: String) {
        this.preset = preset
        this.languageTag = languageTag
        this.rate = preset.rate
        this.pitch = preset.pitch
        this.enabled = enabled
        if (!enabled) stop()
        // Re-pick the voice for the new language if the engine is already up.
        if (ready) {
            engine?.let { tts ->
                localeFor(languageTag, tts)?.let { locale ->
                    runCatching {
                        tts.language = locale
                        selectDeepMaleVoice(tts, locale)?.let { tts.voice = it }
                    }
                }
            }
        }
        applyToEngine()
    }

    /** Lazily create the engine. Safe to call on every screen. */
    fun ensureReady() {
        if (ready || !initialising.compareAndSet(false, true)) return
        engine = TextToSpeech(appContext) { status ->
            val tts = engine
            if (status == TextToSpeech.SUCCESS && tts != null) {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        lastUtteranceDone = System.currentTimeMillis()
                        pendingDone?.onDone()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        lastUtteranceDone = System.currentTimeMillis()
                        pendingDone?.onDone()
                    }
                })
                val locale = localeFor(languageTag, tts)
                if (locale != null) {
                    tts.language = locale
                    runCatching { selectDeepMaleVoice(tts, locale)?.let { tts.voice = it } }
                    applyToEngine()
                    ready = true
                    available = true
                    pending?.let { speakInternal(tts, it.text, it.flush) }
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
     * The chosen locale: the owner's forced language if that language is
     * installed, else the system locale, else English.
     */
    private fun localeFor(tag: String, tts: TextToSpeech): Locale? {
        VoiceLanguages.parse(tag)?.let { forced ->
            if (tts.isLanguageAvailable(forced) >= TextToSpeech.LANG_AVAILABLE) return forced
        }
        if (tts.isLanguageAvailable(Locale.getDefault()) >= TextToSpeech.LANG_AVAILABLE) {
            return Locale.getDefault()
        }
        if (tts.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE) return Locale.US
        return null
    }

    /**
     * Pick the best OFFLINE MALE voice for the locale. Scoring:
     *  +40 male hints in the name/features, +30 offline/local requirement,
     *  + quality, - "female"/"network" hints, prefers "natural"/"neural".
     */
    private fun selectDeepMaleVoice(tts: TextToSpeech, locale: Locale): Voice? {
        val voices = runCatching { tts.voices }.getOrNull() ?: return null
        val localeMatches = voices.filter { it.locale.language == locale.language }
        val pool = localeMatches.ifEmpty { voices.filter { it.locale.language == "en" } }
            .ifEmpty { voices }
        val offline = pool.filter {
            !it.isNetworkConnectionRequired && !it.name.contains("network", ignoreCase = true)
        }.ifEmpty { pool }

        val scored = offline.map { voice ->
            val name = voice.name.lowercase()
            val features = voice.features.joinToString(" ").lowercase()
            var score = 0
            // Strong male signals
            listOf("male", "man", "_m_", "m01", "m02", "deep").forEach {
                if (name.contains(it) || features.contains(it)) score += 40
            }
            // Female signals — exclude
            if (name.contains("female") || name.contains("f01") || name.contains("f02") ||
                features.contains("female")
            ) {
                score -= 100
            }
            // Quality of the engine voice
            score += voice.quality * 2
            // Modern neural/natural voices read far better than "compact" ones.
            if (name.contains("neural") || features.contains("neural")) score += 20
            if (name.contains("natural") || features.contains("natural")) score += 15
            if (name.contains("compact") || features.contains("compact")) score -= 10
            voice to score
        }
        return scored.maxByOrNull { it.second }?.first?.also { voiceName = it.name }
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

    /** Speak and be told when the utterance ends (assistant turn-taking). */
    fun speakThen(text: String, done: UtteranceDoneListener) {
        pendingDone = done
        speak(text, flush = true)
    }

    fun stop() {
        pending = null
        runCatching { engine?.stop() }
        lastUtteranceDone = System.currentTimeMillis()
        pendingDone?.onDone()
    }

    fun shutdown() {
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
    }

    private fun applyToEngine() {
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

    /** Callback used by the assistant for barge-in turn detection. */
    fun interface UtteranceDoneListener {
        fun onDone()
    }

    private data class PendingSpeech(val text: String, val flush: Boolean)
}
