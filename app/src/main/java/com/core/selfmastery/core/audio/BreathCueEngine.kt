package com.core.selfmastery.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tiny, on-demand breath cue synth.
 *
 * Produces two short filtered-noise envelopes:
 *  - inhale: airy swell that rises into the inhale;
 *  - exhale: softer, longer fall that mirrors a long release.
 *
 * Everything is generated on a single daemon thread to keep the UI thread
 * free, written to a static AudioTrack and released immediately afterwards.
 * There is no streaming thread, no loop and no CPU cost while breathing is
 * paused. This matters on a 3 GB phone.
 */
class BreathCueEngine {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "core-breath-cue").apply { isDaemon = true }
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var current: AudioTrack? = null

    fun inhale(volume: Float = 0.5f) = play(envelope = INHALE, durationSec = 1.4f, volume = volume)

    fun exhale(volume: Float = 0.5f) = play(envelope = EXHALE, durationSec = 2.0f, volume = volume)

    /** Soft phase marker — used at the start of a hold. */
    fun tick(volume: Float = 0.35f) = play(envelope = TICK, durationSec = 0.16f, volume = volume)

    fun stop() {
        runCatching { current?.stop() }
        runCatching { current?.release() }
        current = null
    }

    private fun play(envelope: Int, durationSec: Float, volume: Float) {
        if (!enabled) return
        executor.execute {
            runCatching {
                stop()
                val sampleRate = 22050
                val frames = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(frames)
                val random = Random(System.nanoTime())
                var lowPass = 0.0
                val twoPi = 2.0 * PI

                for (i in 0 until frames) {
                    val t = i.toFloat() / sampleRate
                    val progress = i.toFloat() / frames
                    val sample = when (envelope) {
                        INHALE -> {
                            val white = random.nextDouble() * 2.0 - 1.0
                            lowPass += 0.11 * (white - lowPass)
                            // Rises quickly, peaks around 70%, settles at the top.
                            val amp = sin(PI * progress.coerceIn(0f, 1f)).toDouble()
                            lowPass * 0.9 * amp
                        }
                        EXHALE -> {
                            val white = random.nextDouble() * 2.0 - 1.0
                            lowPass += 0.055 * (white - lowPass)
                            // Long, gentle decay: the exhale should feel like release.
                            val amp = (1.0 - progress).let { it * it } * 0.85
                            lowPass * amp
                        }
                        else -> {
                            val decay = exp(-t * 18.0)
                            sin(twoPi * 880.0 * t) * decay * 0.5
                        }
                    }
                    pcm[i] = (sample * 32767.0 * volume.coerceIn(0f, 1f))
                        .toInt().coerceIn(-32768, 32767).toShort()
                }

                // Fade the first/last 15 ms to avoid a click on cheap speakers.
                val fade = (sampleRate * 0.015f).toInt().coerceAtMost(frames / 4)
                for (i in 0 until fade) {
                    val w = i.toFloat() / fade
                    pcm[i] = (pcm[i] * w).toInt().toShort()
                    pcm[frames - 1 - i] = (pcm[frames - 1 - i] * w).toInt().toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                Thread.sleep((durationSec * 1000).toLong() + 80)
                runCatching { track.release() }
                if (current === track) current = null
            }
        }
    }

    private companion object {
        const val INHALE = 0
        const val EXHALE = 1
        const val TICK = 2
    }
}
