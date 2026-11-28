package com.core.selfmastery.core.life

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.core.selfmastery.core.util.TimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class StepState(
    val steps: Int = 0,
    val available: Boolean = true,
    val granted: Boolean = true,
    val sensorName: String = "",
)

/**
 * Reads the phone's hardware step counter. Android exposes a cumulative
 * counter since boot, so the first reading of each day becomes that day's
 * baseline. No network and no cloud sync.
 */
class StepTracker(private val context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val prefs = context.getSharedPreferences("core_steps", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        StepState(
            steps = savedStepsToday(),
            available = sensor != null,
            granted = hasPermission(),
            sensorName = sensor?.name.orEmpty(),
        ),
    )
    val state: StateFlow<StepState> = _state

    private var listening = false

    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION,
        ) == PackageManager.PERMISSION_GRANTED

    fun refreshPermission() {
        _state.update { it.copy(granted = hasPermission(), available = sensor != null) }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        _state.update { it.copy(granted = hasPermission(), available = sensor != null) }
        val s = sensor ?: return
        if (!hasPermission() || listening) return
        listening = true
        sensorManager.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        if (!listening) return
        listening = false
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val total = event.values.firstOrNull()?.toInt() ?: return
        val today = TimeUtils.todayIso()
        val savedDate = prefs.getString(KEY_DATE, null)
        var base = prefs.getInt(KEY_BASE, total)
        if (savedDate != today || total < base) {
            base = total
            prefs.edit()
                .putString(KEY_DATE, today)
                .putInt(KEY_BASE, base)
                .apply()
        }
        val steps = (total - base).coerceAtLeast(0)
        prefs.edit().putInt(KEY_LAST_STEPS, steps).apply()
        _state.update { it.copy(steps = steps, granted = true, available = true) }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun savedStepsToday(): Int {
        val today = TimeUtils.todayIso()
        return if (prefs.getString(KEY_DATE, null) == today) prefs.getInt(KEY_LAST_STEPS, 0) else 0
    }

    companion object {
        private const val KEY_DATE = "step_date"
        private const val KEY_BASE = "step_base"
        private const val KEY_LAST_STEPS = "step_last"
    }
}
