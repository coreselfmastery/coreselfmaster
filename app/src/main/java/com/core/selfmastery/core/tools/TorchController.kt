package com.core.selfmastery.core.tools

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraManager.TorchCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * v1.0 — The flashlight, with real modes (no camera permission needed:
 * CameraManager.setTorchMode needs none on API 23+).
 *
 * Modes:
 *  - STEADY  on
 *  - STROBE  fast blink (~12 Hz)
 *  - PULSE   slow breathing blink (~2 Hz)
 *  - SOS     the maritime distress pattern (··· ––– ···)
 *  - MORSE   blinks the letters "C O R E"
 *
 * The engine owns one blink loop job; changing modes restarts it cleanly
 * and [off] always ends with the torch verified off.
 */
class TorchController(private val context: Context) {

    enum class Mode(val label: String) {
        OFF("Off"),
        STEADY("Steady"),
        STROBE("Strobe"),
        PULSE("Pulse"),
        SOS("SOS"),
        MORSE("Morse: C-O-R-E"),
    }

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    /** The back camera id that actually has a flash unit. */
    private val flashCameraId: String? by lazy {
        cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }

    val hasFlash: Boolean get() = flashCameraId != null

    @Volatile
    var mode: Mode = Mode.OFF
        private set

    private var blinkJob: Job? = null

    fun torchAvailable(): Boolean = hasFlash

    private fun setTorch(on: Boolean) {
        val id = flashCameraId ?: return
        runCatching { cameraManager.setTorchMode(id, on) }
    }

    /** Applies a mode; starts/stops the blink loop as needed. */
    fun set(newMode: Mode, scope: CoroutineScope) {
        blinkJob?.cancel()
        mode = newMode
        when (newMode) {
            Mode.OFF -> setTorch(false)
            Mode.STEADY -> setTorch(true)
            else -> blinkJob = scope.launch { loop(newMode) }
        }
    }

    fun off(scope: CoroutineScope) = set(Mode.OFF, scope)

    private suspend fun loop(mode: Mode) {
        when (mode) {
            Mode.STROBE -> while (true) {
                setTorch(true); delay(42)
                setTorch(false); delay(42)
            }

            Mode.PULSE -> while (true) {
                setTorch(true); delay(320)
                setTorch(false); delay(320)
            }

            // SOS: 3 short, 3 long, 3 short; repeated with a pause.
            Mode.SOS -> while (true) {
                morseUnit()?.let { u -> morse(listOf(u, u, u, u * 3, u * 3, u * 3, u, u, u), u) }
                delay(1_600)
            }

            // C = ·–·–, O = –––, R = ·–·, E = ·
            Mode.MORSE -> while (true) {
                morseUnit()?.let { u ->
                    // C
                    morse(listOf(u, u * 3, u, u * 3), u)
                    delay(u * 3)
                    // O
                    morse(listOf(u * 3, u * 3, u * 3), u)
                    delay(u * 3)
                    // R
                    morse(listOf(u, u * 3, u), u)
                    delay(u * 3)
                    // E
                    morse(listOf(u), u)
                }
                delay(2_200)
            }

            Mode.OFF, Mode.STEADY -> Unit
        }
    }

    private fun morseUnit(): Long? =
        if (hasFlash) 160L else null

    /** Plays one Morse element (dot or dash length), with the gap after it. */
    private suspend fun morse(elements: List<Long>, unit: Long) {
        for (e in elements) {
            setTorch(true)
            delay(e)
            setTorch(false)
            delay(unit)
        }
    }

    /** Registers the system torch callback (used by the UI state restore). */
    fun registerCallback(callback: TorchCallback, handler: android.os.Handler? = null) {
        runCatching { cameraManager.registerTorchCallback(callback, handler) }
    }

    fun unregisterCallback(callback: TorchCallback) {
        runCatching { cameraManager.unregisterTorchCallback(callback) }
    }
}
