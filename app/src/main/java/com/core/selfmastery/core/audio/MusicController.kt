package com.core.selfmastery.core.audio

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque

/**
 * UI-side bridge to [PlaybackService]. Event-driven: a Player.Listener pushes
 * state into StateFlows — no polling, zero CPU while idle.
 *
 * Commands submitted before the Media3 controller connects are retained in an
 * ordered queue and executed once the connection is ready, so an early tap on
 * Play is never silently lost. A failed connection retries with backoff.
 */
class MusicController(context: Context, private val scope: CoroutineScope) {

    data class NowPlaying(
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
    )

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var reconnectJob: Job? = null
    private var released = false

    /** Commands parked while the controller is still connecting. */
    private val pendingCommands = ArrayDeque<(MediaController) -> Unit>()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _nowPlaying = MutableStateFlow(NowPlaying("", "", false, 0, 0))
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying

    private var sleepTimerJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateNowPlaying()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _nowPlaying.value = _nowPlaying.value.copy(
                title = mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                artist = mediaItem?.mediaMetadata?.artist?.toString().orEmpty(),
            )
            updateNowPlaying()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateNowPlaying()
        }

        override fun onPlayerError(error: PlaybackException) {
            _error.value = error.message ?: "Playback failed"
        }
    }

    init {
        connect()
    }

    private fun connect() {
        if (released || controller != null) return

        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = try {
            MediaController.Builder(appContext, token).buildAsync()
        } catch (e: Exception) {
            _error.value = e.message ?: "Unable to start audio service"
            scheduleReconnect()
            return
        }
        controllerFuture = future

        future.addListener({
            if (released) {
                MediaController.releaseFuture(future)
                return@addListener
            }
            try {
                val c = future.get()
                controller = c
                controllerFuture = null
                c.addListener(playerListener)
                _ready.value = true
                _error.value = null
                // Run any commands that arrived while we were connecting.
                while (pendingCommands.isNotEmpty()) {
                    pendingCommands.removeFirst()(c)
                }
                updateNowPlaying()
            } catch (e: Exception) {
                controllerFuture = null
                _ready.value = false
                _error.value = e.message ?: "Unable to connect to audio service"
                scheduleReconnect()
            }
        }, mainExecutor)
    }

    /** Retry with a modest backoff; gives the service time to come up. */
    private fun scheduleReconnect() {
        if (released || reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(1_500)
            if (!released && controller == null) connect()
        }
    }

    /** Executes now if connected; otherwise queues until the controller is ready. */
    private fun whenReady(command: (MediaController) -> Unit) {
        if (released) return
        val c = controller
        if (c != null) {
            command(c)
        } else {
            pendingCommands.addLast(command)
            connect()
        }
    }

    private fun updateNowPlaying() {
        val c = controller ?: return
        val duration = c.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0
        _nowPlaying.value = _nowPlaying.value.copy(
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = duration,
            isPlaying = c.isPlaying,
        )
    }

    fun playQueue(uris: List<String>, titles: List<String>, startIndex: Int) {
        if (uris.isEmpty()) {
            _error.value = "Your music queue is empty"
            return
        }
        val items = uris.mapIndexed { index, uri ->
            MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(titles.getOrElse(index) { "Track ${index + 1}" })
                        .setArtist("CORE library")
                        .build()
                )
                .build()
        }
        val safeIndex = startIndex.coerceIn(items.indices)
        whenReady { c ->
            c.setMediaItems(items, safeIndex, 0)
            c.prepare()
            c.play()
            _error.value = null
            updateNowPlaying()
        }
    }

    fun playPause() {
        whenReady { c ->
            if (c.isPlaying) {
                c.pause()
            } else {
                if (c.mediaItemCount == 0) {
                    _error.value = "Choose a track before pressing play"
                } else {
                    c.play()
                }
            }
            updateNowPlaying()
        }
    }

    fun next() {
        whenReady { c ->
            if (c.hasNextMediaItem()) c.seekToNextMediaItem()
            updateNowPlaying()
        }
    }

    fun previous() {
        whenReady { c ->
            if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekTo(0)
            updateNowPlaying()
        }
    }

    fun setSpeed(speed: Float) {
        whenReady { it.setPlaybackSpeed(speed.coerceIn(0.5f, 2f)) }
    }

    fun seekTo(positionMs: Long) {
        whenReady {
            it.seekTo(positionMs.coerceAtLeast(0))
            updateNowPlaying()
        }
    }

    /** Stops playback after [minutes]; pass null to cancel a running timer. */
    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes != null && minutes > 0) {
            sleepTimerJob = scope.launch {
                delay(minutes * 60_000L)
                whenReady { it.pause() }
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun release() {
        if (released) return
        released = true
        sleepTimerJob?.cancel()
        reconnectJob?.cancel()
        pendingCommands.clear()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _ready.value = false
    }
}
