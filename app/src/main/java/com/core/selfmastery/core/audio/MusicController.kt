package com.core.selfmastery.core.audio

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * UI-side bridge to [PlaybackService]. Event-driven: a Player.Listener pushes
 * state into StateFlows — no polling, zero CPU while idle.
 */
class MusicController(context: Context, private val scope: CoroutineScope) {

    data class NowPlaying(val title: String, val artist: String, val isPlaying: Boolean, val positionMs: Long, val durationMs: Long)

    private val appContext = context.applicationContext
    private var controller: MediaController? = null

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    private val _nowPlaying = MutableStateFlow(NowPlaying("", "", false, 0, 0))
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying

    private var sleepTimerJob: Job? = null

    init {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _nowPlaying.value = _nowPlaying.value.copy(isPlaying = isPlaying)
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        _nowPlaying.value = _nowPlaying.value.copy(
                            title = mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                            artist = mediaItem?.mediaMetadata?.artist?.toString().orEmpty(),
                        )
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        pushPosition()
                    }
                })
                _ready.value = true
            } catch (_: Exception) {
                // Service not started yet; it will connect when first used.
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private fun pushPosition() {
        val c = controller ?: return
        _nowPlaying.value = _nowPlaying.value.copy(
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.coerceAtLeast(0),
        )
    }

    fun playQueue(uris: List<String>, titles: List<String>, startIndex: Int) {
        val c = controller ?: return
        val items = uris.mapIndexed { index, uri ->
            MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(titles.getOrElse(index) { "Track" })
                        .setArtist("CORE library")
                        .build()
                )
                .build()
        }
        c.setMediaItems(items, startIndex, 0)
        c.prepare()
        c.play()
    }

    fun playPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
        pushPosition()
    }

    fun next() { controller?.seekToNextMediaItem(); pushPosition() }
    fun previous() { controller?.seekToPreviousMediaItem(); pushPosition() }

    fun setSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0))
        pushPosition()
    }

    /** Stops playback after [minutes]; pass null to cancel a running timer. */
    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes != null && minutes > 0) {
            sleepTimerJob = scope.launch {
                delay(minutes * 60_000L)
                controller?.pause()
            }
        }
    }

    fun release() {
        sleepTimerJob?.cancel()
        controller?.release()
        controller = null
    }
}
