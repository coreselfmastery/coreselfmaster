package com.core.selfmastery.core.voice

/**
 * v1.0 — On-device voiceprint: a pitch/timbre profile gate for the Core
 * assistant.
 *
 * What this is (honestly): a lightweight speaker gate built from the physical
 * characteristics of the owner's voice — median fundamental frequency (F0)
 * measured with autocorrelation, plus its natural variation. It makes the
 * assistant ignore voices that clearly do not match the owner (other people,
 * TV, kids). It is NOT cryptographic speaker verification and does not claim
 * to be; it is a first gate in front of the wake word.
 *
 * Everything here is pure Kotlin — unit-testable without a device.
 */

/** The owner's pitch profile. */
data class VoiceProfile(
    val medianHz: Float,
    val toleranceHz: Float,
    /** Frames analysed; 0 = no usable voice, caller should retry. */
    val frames: Int,
)

object VoicePrintAnalyzer {

    const val SAMPLE_RATE = 16_000
    private const val FRAME = 512          // 32 ms at 16 kHz
    private const val MIN_HZ = 60f         // deep male floor
    private const val MAX_HZ = 320f        // above most adult male + child overlap start
    private const val MIN_RMS = 260f       // silence gate (16-bit PCM amplitude)
    private const val MIN_CLARITY = 0.52f  // autocorrelation peak confidence

    /**
     * Fundamental-frequency estimates for every voiced frame, using
     * normalized autocorrelation. Pure function over 16-bit PCM.
     */
    fun framePitches(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): List<Float> {
        val out = mutableListOf<Float>()
        var i = 0
        while (i + FRAME <= samples.size) {
            val frame = samples.copyOfRange(i, i + FRAME)
            val pitch = framePitch(frame, sampleRate)
            if (pitch != null) out += pitch
            i += FRAME / 2 // 50% overlap
        }
        return out
    }

    /** One frame -> F0 in Hz, or null when silent/unvoiced/unclear. */
    fun framePitch(frame: ShortArray, sampleRate: Int): Float? {
        var sum = 0.0
        for (s in frame) sum += s * s
        val rms = kotlin.math.sqrt(sum / frame.size).toFloat()
        if (rms < MIN_RMS) return null

        // Remove DC offset.
        var mean = 0.0
        for (s in frame) mean += s
        mean /= frame.size

        val minLag = (sampleRate / MAX_HZ).toInt().coerceAtLeast(2)
        val maxLag = (sampleRate / MIN_HZ).toInt().coerceAtMost(frame.size / 2)

        var bestLag = -1
        var bestCorr = 0.0
        var energy0 = 0.0
        for (n in 0 until frame.size) {
            val v = frame[n] - mean
            energy0 += v * v
        }
        if (energy0 <= 0.0) return null

        var lag = minLag
        while (lag <= maxLag) {
            var corr = 0.0
            var energyLag = 0.0
            for (n in 0 until frame.size - lag) {
                val a = frame[n] - mean
                val b = frame[n + lag] - mean
                corr += a * b
                energyLag += b * b
            }
            val norm = corr / kotlin.math.sqrt(energy0 * energyLag + 1e-9)
            if (norm > bestCorr) {
                bestCorr = norm
                bestLag = lag
            }
            lag++
        }
        if (bestLag <= 0 || bestCorr < MIN_CLARITY) return null
        val hz = sampleRate.toFloat() / bestLag
        return if (hz in MIN_HZ..MAX_HZ) hz else null
    }

    /**
     * Builds the profile from enrollment pitches: the median F0 and a
     * tolerance that covers the owner's natural speech variation (default
     * ±12%, widened toward the measured spread).
     */
    fun buildProfile(pitches: List<Float>): VoiceProfile? {
        if (pitches.size < 12) return null // not enough voiced speech
        val sorted = pitches.sorted()
        val median = sorted[sorted.size / 2]
        if (median <= 0f) return null
        // Interquartile spread of the owner's own voice.
        val q1 = sorted[sorted.size / 4]
        val q3 = sorted[(sorted.size * 3) / 4]
        val spread = ((q3 - q1) / 2f).coerceAtLeast(0f)
        val tol = (median * 0.12f).coerceAtLeast(spread)
        return VoiceProfile(medianHz = median, toleranceHz = tol.coerceAtMost(median * 0.35f), frames = pitches.size)
    }

    /** True when a measured pitch could be the owner's voice. */
    fun matches(profile: VoiceProfile, pitchHz: Float): Boolean =
        kotlin.math.abs(pitchHz - profile.medianHz) <= profile.toleranceHz

    /** True when a live stream of pitches looks like the owner (majority match). */
    fun verify(profile: VoiceProfile, pitches: List<Float>): Boolean {
        if (pitches.isEmpty()) return false
        val hits = pitches.count { matches(profile, it) }
        return hits * 100 >= pitches.size * 55 // 55% majority
    }

    /** Human-readable enrollment feedback. */
    fun profileSummary(profile: VoiceProfile): String =
        "Voice locked: median ${profile.medianHz.toInt()} Hz, tolerance ±${profile.toleranceHz.toInt()} Hz, " +
            "${profile.frames} voiced frames"
}
