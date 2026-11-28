package com.core.selfmastery.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Small one-shot sound effects for taps, water and workout milestones.
 *
 * Every sound is synthesized locally into a short PCM buffer. There is no
 * asset download, no network permission and no long-lived audio thread. Sounds
 * are intentionally short and quiet: feedback, not entertainment.
 */
class CoreSfx {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "core-sfx").apply { isDaemon = true }
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var current: AudioTrack? = null

    fun tap(volume: Float = 0.22f) = play(Kind.TAP, volume)

    fun waterDrop(volume: Float = 0.38f) = play(Kind.WATER, volume)

    fun success(volume: Float = 0.42f) = play(Kind.SUCCESS, volume)

    fun beep(volume: Float = 0.30f) = play(Kind.BEEP, volume)

    fun stop() {
        runCatching { current?.stop() }
        runCatching { current?.release() }
        current = null
    }

    private fun play(kind: Kind, volume: Float) {
        if (!enabled) return
        executor.execute {
            runCatching {
                stop()
                val sampleRate = 22050
                val durationSec = when (kind) {
                    Kind.TAP -> 0.06f
                    Kind.WATER -> 0.26f
                    Kind.SUCCESS -> 0.55f
                    Kind.BEEP -> 0.12f
                }
                val frames = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(frames)
                for (i in 0 until frames) {
                    val t = i.toDouble() / sampleRate
                    val p = i.toFloat() / frames
                    val wave = when (kind) {
                        Kind.TAP -> sin(2 * PI * 1_500.0 * t) * exp(-t * 42.0) * 0.5
                        Kind.WATER -> {
                            // A quick downward chirp reads as a drop, not a beep.
                            val freq = 1_100.0 - 620.0 * p
                            sin(2 * PI * freq * t) * exp(-t * 18.0) * 0.65
                        }
                        Kind.SUCCESS -> {
                            val first = sin(2 * PI * 660.0 * t) * exp(-t * 9.0) * 0.42
                            val second = if (t > 0.16) sin(2 * PI * 990.0 * (t - 0.16)) * exp(-(t - 0.16) * 7.0) * 0.34 else 0.0
                            first + second
                        }
                        Kind.BEEP -> sin(2 * PI * 880.0 * t) * exp(-t * 26.0) * 0.45
                    }
                    pcm[i] = (wave * 32767.0 * volume.coerceIn(0f, 1f))
                        .toInt().coerceIn(-32768, 32767).toShort()
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                current = track
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 40)
                runCatching { track.release() }
                if (current === track) current = null
            }
        }
    }

    private enum class Kind { TAP, WATER, SUCCESS, BEEP }
}
