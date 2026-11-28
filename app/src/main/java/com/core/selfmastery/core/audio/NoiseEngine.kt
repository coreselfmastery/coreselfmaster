package com.core.selfmastery.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.min
import kotlin.random.Random

/**
 * Lightweight looping noise generator (white / pink / brown).
 *
 * Power design: the PCM buffer is generated ONCE (8 seconds), written to an
 * AudioTrack in MODE_STATIC and looped by the audio HAL — after start() the
 * CPU cost is effectively zero and no decode thread exists. One instance =
 * one noise layer, so the mixer is just three instances with per-layer volume.
 */
class NoiseEngine {

    enum class NoiseType { WHITE, PINK, BROWN }

    private var track: AudioTrack? = null
    private var focusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var audioManager: AudioManager? = null

    @Volatile
    var isPlaying: Boolean = false
        private set

    fun start(type: NoiseType, volume: Float, context: android.content.Context) {
        stop()
        val sampleRate = 44100
        val seconds = 8
        val samples = sampleRate * seconds
        val pcm = ShortArray(samples)

        val rng = Random(seed = 42)
        when (type) {
            NoiseType.WHITE -> {
                for (i in 0 until samples) {
                    pcm[i] = (rng.nextInt(65536) - 32768).toShort()
                }
            }
            NoiseType.PINK -> {
                // Paul Kellet's refined pink noise filter.
                var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
                for (i in 0 until samples) {
                    val white = rng.nextDouble() * 2 - 1
                    b0 = 0.99886 * b0 + white * 0.0555179
                    b1 = 0.99332 * b1 + white * 0.0750759
                    b2 = 0.96900 * b2 + white * 0.1538520
                    b3 = 0.86650 * b3 + white * 0.3104856
                    b4 = 0.55000 * b4 + white * 0.5329522
                    b5 = -0.7616 * b5 - white * 0.0168980
                    val out = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
                    b6 = white * 0.115926
                    pcm[i] = (out * 3000.0).toInt().coerceIn(-32768, 32767).toShort()
                }
            }
            NoiseType.BROWN -> {
                var last = 0.0
                for (i in 0 until samples) {
                    val white = rng.nextDouble() * 2 - 1
                    last = (last + 0.02 * white) / 1.02
                    pcm[i] = (last * 22000.0).toInt().coerceIn(-32768, 32767).toShort()
                }
            }
        }
        // Crossfade the loop seam so the restart is inaudible.
        val fade = min(sampleRate / 10, samples / 4)
        for (i in 0 until fade) {
            val w = i.toFloat() / fade
            pcm[i] = ((pcm[i] * w) + (pcm[samples - fade + i] * (1 - w))).toInt().toShort()
        }

        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(attr)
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
        newTrack.write(pcm, 0, pcm.size)
        newTrack.setLoopPoints(0, samples, -1)
        newTrack.setVolume(volume.coerceIn(0f, 1f))

        requestFocus(context)
        newTrack.play()
        track = newTrack
        isPlaying = true
    }

    fun setVolume(volume: Float) {
        track?.setVolume(volume.coerceIn(0f, 1f))
    }

    fun stop() {
        isPlaying = false
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
        abandonFocus()
    }

    private fun requestFocus(context: android.content.Context) {
        audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
        val listener = AudioManager.OnAudioFocusChangeListener { }
        focusListener = listener
        runCatching {
            audioManager?.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonFocus() {
        runCatching { focusListener?.let { audioManager?.abandonAudioFocus(it) } }
        focusListener = null
        audioManager = null
    }
}
