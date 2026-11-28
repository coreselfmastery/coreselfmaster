package com.core.selfmastery.feature.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.DisciplineRepository
import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.data.JournalRepository
import com.core.selfmastery.core.data.UrgeRepository
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DisciplineUiState(
    val dashboard: DisciplineStats.Dashboard = DisciplineStats.Dashboard(0, 0, 0, false, false, 0, 7),
    val history: List<DisciplineEntry> = emptyList(),
    val urges: List<UrgeEventEntity> = emptyList(),
)

class DisciplineViewModel(container: AppContainer) : ViewModel() {

    private val disciplineRepo: DisciplineRepository = container.disciplineRepository
    private val journalRepo: JournalRepository = container.journalRepository
    private val urgeRepo: UrgeRepository = container.urgeRepository

    val settings = container.settingsRepository.settingsFlow

    val uiState: StateFlow<DisciplineUiState> = combine(
        disciplineRepo.observeDashboard(),
        disciplineRepo.observeRecentEntries(120),
        urgeRepo.observeRecent(240),
    ) { dashboard, history, urges ->
        DisciplineUiState(dashboard, history, urges)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DisciplineUiState())

    fun checkIn(mood: Int?, note: String?) =
        viewModelScope.launch { disciplineRepo.checkInToday(mood, note) }

    fun recordRelapse(note: String?, triggers: String) = viewModelScope.launch {
        disciplineRepo.recordRelapse(note, triggers)
        journalRepo.add(
            title = "New beginning",
            text = buildString {
                append("Reset recorded. ")
                if (!triggers.isBlank()) append("Triggers noted: $triggers. ")
                append("Progress is preserved; the journey continues.")
            },
            mood = null,
            tags = "reset",
            kind = JournalEntry.KIND_DISCIPLINE,
        )
    }

    fun urgeResisted(reflection: String?) = viewModelScope.launch {
        disciplineRepo.recordUrgeResisted()
        if (!reflection.isNullOrBlank()) {
            journalRepo.add(
                title = "Urge overcome",
                text = reflection,
                mood = null,
                tags = "emergency,victory",
                kind = JournalEntry.KIND_DISCIPLINE,
            )
        }
    }

    /**
     * Records one urge episode. Resisted urges count toward the streak; a slip
     * is recorded honestly without deleting history.
     */
    fun logUrge(
        intensity: Int,
        trigger: String,
        resisted: Boolean,
        durationSec: Int = 0,
        note: String = "",
    ) = viewModelScope.launch {
        urgeRepo.log(intensity, trigger, resisted, durationSec, note)
        if (resisted) {
            disciplineRepo.recordUrgeResisted()
        } else {
            disciplineRepo.recordRelapse(note.ifBlank { "Urge slip" }, trigger)
            journalRepo.add(
                title = "Back to the path",
                text = "Urge logged with honesty. Trigger: ${trigger.ifBlank { "unknown" }}. " +
                    "A slip is data, not a verdict.",
                mood = null,
                tags = "reset,urge",
                kind = JournalEntry.KIND_DISCIPLINE,
            )
        }
    }

    fun deleteUrge(id: Long) = viewModelScope.launch { urgeRepo.delete(id) }

    fun logEmergencyNote(text: String) = viewModelScope.launch {
        if (text.isNotBlank()) {
            journalRepo.add(
                title = "Emergency journal",
                text = text,
                mood = null,
                tags = "emergency",
                kind = JournalEntry.KIND_DISCIPLINE,
            )
        }
    }

    companion object {
        val Factory = VM.factory { DisciplineViewModel(it) }
    }
}

/** Pure mapping used by the history grid. */
enum class DayStatus { COMMITTED, RELAPSED, MISSED, TODAY_OPEN, EMPTY }

fun statusFor(date: LocalDate, entries: Map<String, DisciplineEntry>): DayStatus {
    val entry = entries[date.toString()]
    return when {
        entry == null && date == LocalDate.now() -> DayStatus.TODAY_OPEN
        entry?.relapsed == true -> DayStatus.RELAPSED
        entry != null && entry.checkedIn -> DayStatus.COMMITTED
        entry != null -> DayStatus.MISSED
        date == LocalDate.now() -> DayStatus.TODAY_OPEN
        date.isAfter(LocalDate.now()) -> DayStatus.EMPTY
        else -> DayStatus.MISSED
    }
}

fun historyWindow(days: Int = 56): List<LocalDate> {
    val today = LocalDate.now()
    return (days - 1 downTo 0).map { today.minusDays(it.toLong()) }
}

fun formatRelativeDay(date: LocalDate): String =
    when (date) {
        LocalDate.now() -> "Today"
        LocalDate.now().minusDays(1) -> "Yesterday"
        else -> TimeUtils.formatFullDate(date)
    }
