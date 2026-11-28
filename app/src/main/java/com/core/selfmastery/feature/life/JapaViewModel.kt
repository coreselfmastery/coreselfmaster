package com.core.selfmastery.feature.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JapaState(
    val today: Int = 0,
    val total: Int = 0,
    val sessions: Int = 0,
)

/**
 * Japa state. The visible history is bounded, but lifetime totals come from
 * SQL aggregates so the numbers stay correct after hundreds of sessions.
 */
class JapaViewModel(private val container: AppContainer) : ViewModel() {
    private val life = container.lifeRepository

    val state: StateFlow<JapaState> = combine(
        life.observeJapa(),
        life.observeJapaTotal(),
        life.observeJapaSessionCount(),
    ) { recent, total, sessionCount ->
        JapaState(
            today = recent.filter { it.timestamp >= TimeUtils.startOfDayMillis() }.sumOf { it.count },
            total = total,
            sessions = sessionCount,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JapaState())

    val voiceEnabled: StateFlow<Boolean> = container.settingsRepository.settingsFlow
        .map { it.voiceEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val message = MutableStateFlow<String?>(null)

    fun save(count: Int, mantra: String, durationSec: Int) = viewModelScope.launch {
        if (count <= 0) return@launch
        life.addJapa(count = count, mantra = mantra, durationSec = durationSec)
        container.sfx.success()
        message.value = "$count repetitions saved."
    }

    fun consumeMessage() {
        message.value = null
    }

    companion object {
        val Factory = VM.factory { JapaViewModel(it) }
    }
}
