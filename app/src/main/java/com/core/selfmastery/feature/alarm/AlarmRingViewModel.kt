package com.core.selfmastery.feature.alarm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.alarm.AlarmScheduler
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Loads the ringing alarm and implements dismiss / snooze / emergency-stop.
 * Emergency stop cancels the notification and any pending snooze so the
 * owner can always end the alarm, exactly as the specification demands.
 */
class AlarmRingViewModel(private val container: AppContainer) : ViewModel() {

    data class State(
        val alarm: AlarmEntity? = null,
        val ringing: Boolean = true,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private var alarmId: Long = -1L

    fun load(id: Long) {
        if (id <= 0 || id == alarmId) return
        alarmId = id
        viewModelScope.launch {
            _state.value = _state.value.copy(alarm = container.alarmRepository.findById(id))
        }
    }

    /** Called by the activity when sound/vibration actually starts. */
    fun onRingingStarted() {
        _state.value = _state.value.copy(ringing = true)
    }

    /** Called by the activity when sound stops (user action or auto-stop). */
    fun markStopped() {
        _state.value = _state.value.copy(ringing = false)
    }

    /** Normal dismiss: cancel notification, re-arm the next occurrence. */
    fun dismiss(onDone: () -> Unit) {
        viewModelScope.launch {
            val alarm = _state.value.alarm
            if (alarm != null) {
                container.notificationHelper.cancelAlarmRing(alarm.id)
                if (alarm.daysMask != 0) {
                    container.alarmScheduler.scheduleAlarm(alarm)
                }
            }
            onDone()
        }
    }

    /** Snooze: cancel notification, schedule a one-shot re-fire. */
    fun snooze(onDone: () -> Unit) {
        viewModelScope.launch {
            val alarm = _state.value.alarm
            if (alarm != null) {
                container.notificationHelper.cancelAlarmRing(alarm.id)
                container.alarmScheduler.scheduleAlarmSnooze(alarm.id, alarm.snoozeMinutes)
            }
            onDone()
        }
    }

    /**
     * Emergency stop: cancel the notification and any scheduled re-fire of
     * this alarm so nothing rings again until its next regular occurrence.
     */
    fun emergencyStop(onDone: () -> Unit) {
        viewModelScope.launch {
            val alarm = _state.value.alarm
            if (alarm != null) {
                container.notificationHelper.cancelAlarmRing(alarm.id)
                container.alarmScheduler.cancelAlarm(alarm.id)
                if (alarm.daysMask != 0) {
                    // Re-arm only the future occurrence, not an immediate re-fire.
                    container.alarmScheduler.scheduleAlarm(alarm)
                }
            }
            AlarmScheduler.rescheduleBuiltIns(
                container.context,
                container.settingsRepository.settingsFlow.first(),
            )
            onDone()
        }
    }

    companion object {
        val Factory = VM.factory { AlarmRingViewModel(it) }
    }
}
