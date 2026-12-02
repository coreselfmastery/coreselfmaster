package com.core.selfmastery.core.tools

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** A compass reading: heading in degrees + pitch (device tilt). */
data class CompassReading(
    val azimuthDeg: Float,   // 0 = magnetic north, 90 = east, ...
    val pitchDeg: Float,     // phone tilt
    val rollDeg: Float,
    val accuracy: Int,       // SensorManager.SENSOR_STATUS_*
)

/**
 * v1.0 — The compass engine. Fuses accelerometer + magnetometer exactly
 * like the platform compass does (rotation matrix → azimuth), smoothed with
 * a low-pass filter so the needle does not jitter on a cheap sensor.
 */
class CompassEngine(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    val hasCompass: Boolean by lazy {
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null &&
            sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null
    }

    fun readings(): Flow<CompassReading> = callbackFlow {
        val accel = FloatArray(3)
        val mag = FloatArray(3)
        var lastAzimuth = 0f
        var gotAccel = false
        var gotMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accel, 0, 3)
                        gotAccel = true
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, mag, 0, 3)
                        gotMag = true
                    }
                }
                if (!gotAccel || !gotMag) return

                val r = FloatArray(9)
                val i = FloatArray(9)
                val ok = SensorManager.getRotationMatrix(r, i, accel, mag)
                if (!ok) return
                val orientation = FloatArray(3)
                SensorManager.getOrientation(r, orientation)

                val rawAz = Math.toDegrees(orientation[0].toDouble()).toFloat()
                // Low-pass smoothing (α=0.18) with angle wrap-around handling.
                val delta = ((rawAz - lastAzimuth + 540f) % 360f) - 180f
                lastAzimuth = (lastAzimuth + 0.18f * delta + 360f) % 360f

                trySend(
                    CompassReading(
                        azimuthDeg = lastAzimuth,
                        pitchDeg = Math.toDegrees(orientation[1].toDouble()).toFloat(),
                        rollDeg = Math.toDegrees(orientation[2].toDouble()).toFloat(),
                        accuracy = event.accuracy,
                    ),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (accelSensor != null && magSensor != null) {
            // SENSOR_DELAY_UI keeps it smooth without burning the battery.
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose { sensorManager.unregisterListener(listener) }
    }

    companion object {
        fun headingLabel(azimuthDeg: Float): String = when (((azimuthDeg % 360f) + 360f) % 360f) {
            in 337.5f..360f, in 0f..22.5f -> "N"
            in 22.5f..67.5f -> "NE"
            in 67.5f..112.5f -> "E"
            in 112.5f..157.5f -> "SE"
            in 157.5f..202.5f -> "S"
            in 202.5f..247.5f -> "SW"
            in 247.5f..292.5f -> "W"
            else -> "NW"
        }

        /** Hold the phone flat like a real compass for the best reading. */
        fun dipHint(pitchDeg: Float): String = when {
            pitchDeg < -40f -> "Phone nearly flat — best compass position"
            pitchDeg > 40f -> "Phone nearly flat (upside) — best compass position"
            else -> "Hold the phone flat like a real compass for best accuracy"
        }
    }
}
