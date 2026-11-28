package com.core.selfmastery.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sine-tone generator for the frequency library, binaural presets and soft
 * session chimes. Generated once, looped by the HAL — no continuous CPU cost.
 *
 * No healing claims are made anywhere in the product; tones are presented as
 * listening experiences only.
 */
class ToneEngine {

    private var track: AudioTrack? = null

    @Volatile
    var isPlaying: Boolean = false
        private set

    /** Looping stereo tone. If [rightHz] differs from [freqHz], output is binaural. */
    fun startTone(freqHz: Double, rightHz: Double = freqHz, volume: Float) {
        stop()
        val sampleRate = 44100
        val seconds = 6
        val frames = sampleRate * seconds
        // 16-bit stereo interleaved.
        val pcm = ShortArray(frames * 2)
        val amplitude = 0.35 * 32767 * volume.coerceIn(0f, 1f)
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            pcm[i * 2] = (sin(2 * PI * freqHz * t) * amplitude).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2 + 1] = (sin(2 * PI * rightHz * t) * amplitude).toInt().coerceIn(-32767, 32767).toShort()
        }
        // Crossfade seam.
        val fade = sampleRate / 12
        for (i in 0 until fade) {
            val w = i.toFloat() / fade
            pcm[i * 2] = ((pcm[i * 2] * w)).toInt().toShort()
            pcm[i * 2 + 1] = ((pcm[i * 2 + 1] * w)).toInt().toShort()
            pcm[(frames - fade + i) * 2] = ((pcm[(frames - fade + i) * 2] * (1 - w))).toInt().toShort()
            pcm[(frames - fade + i) * 2 + 1] = ((pcm[(frames - fade + i) * 2 + 1] * (1 - w))).toInt().toShort()
        }

        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(attr)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        newTrack.write(pcm, 0, pcm.size)
        newTrack.setLoopPoints(0, frames, -1)
        newTrack.play()
        track = newTrack
        isPlaying = true
    }

    /** One-shot soft chime (used to end meditation sessions). */
    fun chime(volume: Float = 0.8f) {
        stop()
        val sampleRate = 44100
        val durationSec = 3
        val frames = sampleRate * durationSec
        val pcm = ShortArray(frames)
        val base = 528.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            // Decay envelope over 3 seconds with a soft fifth above.
            val env = exp(-2.2 * t / durationSec)
            val value = (sin(2 * PI * base * t) * 0.6 + sin(2 * PI * base * 1.5 * t) * 0.25) * env * 0.5 * 32767 * volume
            pcm[i] = value.toInt().coerceIn(-32767, 32767).toShort()
        }
        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
        newTrack.play()
        track = newTrack
        isPlaying = true
        // Release shortly after playback ends; a background thread is fine for 3s.
        Thread {
            try {
                Thread.sleep(durationSec * 1000L + 200)
                runCatching { newTrack.release() }
                if (track === newTrack) {
                    track = null
                    isPlaying = false
                }
            } catch (_: InterruptedException) {
            }
        }.apply { isDaemon = true }.start()
    }

    fun setVolume(volume: Float) {
        track?.setVolume(volume.coerceIn(0f, 1f))
    }

    fun stop() {
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
        isPlaying = false
    }
}
