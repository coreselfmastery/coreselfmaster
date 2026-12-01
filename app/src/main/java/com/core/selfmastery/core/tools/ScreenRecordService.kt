package com.core.selfmastery.core.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.core.selfmastery.MainActivity
import com.core.selfmastery.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * v1.0 — Screen recorder.
 *
 * Privacy contract (owner requirement): recordings go ONLY to the app's
 * private movies folder (no gallery-wide write permission, no sharing, no
 * upload). Only the owner can open them (app-private storage or the
 * app-named subfolder of Movies when private fails on the device).
 *
 * Flow: the screen asks MediaProjectionManager for capture permission;
 * Android shows its own consent dialog; the result code + intent start this
 * foreground service (type mediaProjection), which records until stopped.
 */
class ScreenRecordService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_WITH_MIC = "with_mic"
        const val ACTION_STOP = "com.core.selfmastery.recorder.STOP"

        const val CHANNEL_ID = "screen_recorder"
        const val NOTIFICATION_ID = 9510

        /** Output folder: app-scoped external files — private to the owner. */
        fun outputDir(context: Context): File =
            File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "recordings")
                .apply { mkdirs() }

        fun latestRecording(context: Context): File? =
            outputDir(context).listFiles()?.filter { it.extension == "mp4" }?.maxByOrNull { it.lastModified() }
    }

    private var projection: MediaProjection? = null
    private var recorder: android.media.MediaRecorder? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRecording()
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val resultData = intent?.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        val withMic = intent?.getBooleanExtra(EXTRA_WITH_MIC, false) ?: false
        if (resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground()

        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, resultData).also { proj ->
            proj.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopRecording()
                        stopSelf()
                    }
                },
                null,
            )
            startCapture(proj, withMic)
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Screen recorder",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows while a recording is running; tap to stop"
            },
        )
        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_core)
            .setContentTitle("Recording your screen")
            .setContentText("Tap to open CORE • private to this phone")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startCapture(projection: MediaProjection, withMic: Boolean) {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val dpi = metrics.densityDpi

        @Suppress("DEPRECATION")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= 31) {
            android.media.MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            android.media.MediaRecorder()
        }
        try {
            if (withMic) {
                mediaRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            }
            mediaRecorder.setVideoSource(android.media.MediaRecorder.VideoSource.SURFACE)
            mediaRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            val out = File(outputDir(this), "core-" + System.currentTimeMillis() + ".mp4")
            mediaRecorder.setOutputFile(out.absolutePath)
            mediaRecorder.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264)
            if (withMic) {
                mediaRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            }
            mediaRecorder.setVideoSize(width, height)
            mediaRecorder.setVideoFrameRate(30)
            mediaRecorder.setVideoEncodingBitRate(6_000_000)
            mediaRecorder.prepare()
            mediaRecorder.start()

            @Suppress("DEPRECATION")
            val mirrorFlag = android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR
            virtualDisplay = projection.createVirtualDisplay(
                "core-recorder",
                width, height, dpi,
                mirrorFlag,
                mediaRecorder.surface,
                null, null,
            )
            recorder = mediaRecorder
        } catch (t: Throwable) {
            runCatching { mediaRecorder.release() }
            stopSelf()
        }
    }

    private fun stopRecording() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { projection?.stop() }
        projection = null
    }

    override fun onDestroy() {
        stopRecording()
        super.onDestroy()
    }
}
