package com.core.selfmastery.core.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * The Android side of the voiceprint: records short windows from the mic
 * (16 kHz mono PCM) with every hardware audio effect the phone offers —
 * echo cancellation (AEC), noise suppression (NS) and automatic gain (AGC) —
 * so CORE does not hear its own TTS voice and the pitch gate sees the
 * owner's voice, not room noise.
 *
 * The audio never leaves the process, is never stored, and is discarded the
 * moment the frame pitches are computed.
 */
class VoicePrintRecorder(private val context: Context) {

    /** Records [seconds] of audio and returns the raw 16-bit PCM. Needs RECORD_AUDIO. */
    @SuppressLint("MissingPermission") // callers must check; this class never runs without it
    suspend fun record(seconds: Float): ShortArray = withContext(Dispatchers.IO) {
        val minBytes = AudioRecord.getMinBufferSize(
            VoicePrintAnalyzer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        require(minBytes > 0) { "No microphone available on this phone" }
        val bufferBytes = (minBytes * 2).coerceAtLeast(VoicePrintAnalyzer.SAMPLE_RATE * 2)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            VoicePrintAnalyzer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes,
        )
        try {
            // Hardware audio effects — echo cancellation above all, so the
            // phone's own speaker (TTS) does not feed back into the gate.
            runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(record.audioSessionId) }
            runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(record.audioSessionId) }
            runCatching { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(record.audioSessionId) }

            check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone busy" }
            val total = (VoicePrintAnalyzer.SAMPLE_RATE * seconds).toInt()
            val out = ShortArray(total)
            record.startRecording()
            var read = 0
            while (read < total) {
                val n = record.read(out, read, total - read)
                if (n <= 0) break
                read += n
            }
            out.copyOf(read)
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }

    /** Convenience: record [seconds] and analyse frames straight away. */
    suspend fun recordPitches(seconds: Float): List<Float> =
        VoicePrintAnalyzer.framePitches(record(seconds))

    /** True when the mic permission is granted. */
    fun hasPermission(): Boolean =
        android.content.pm.PackageManager.PERMISSION_GRANTED ==
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO,
            )
}

/** Persists the owner's enrolled profile in the app's private settings. */
class VoicePrintStore(private val repo: SettingsRepository) {

    suspend fun profile(): VoiceProfile? {
        val s: AppSettings = repo.settingsFlow.first()
        return if (s.voicePrintHz > 0f) {
            VoiceProfile(s.voicePrintHz, s.voicePrintTolHz, 0)
        } else {
            null
        }
    }

    suspend fun save(profile: VoiceProfile) = repo.setVoicePrintProfile(profile.medianHz, profile.toleranceHz)

    suspend fun clear() = repo.clearVoicePrintProfile()
}

/** Reports live RMS level 0..1 for the assistant orb while armed. */
fun rmsLevel(samples: ShortArray): Float {
    if (samples.isEmpty()) return 0f
    var sum = 0.0
    for (s in samples) sum += s.toDouble() * s.toDouble()
    val rms = sqrt(sum / samples.size).toFloat()
    return (rms / 3_000f).coerceIn(0f, 1f)
}
