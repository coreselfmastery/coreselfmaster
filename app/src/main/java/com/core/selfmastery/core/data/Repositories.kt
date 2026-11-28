package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.dao.AlarmDao
import com.core.selfmastery.core.database.dao.FocusDao
import com.core.selfmastery.core.database.dao.JournalDao
import com.core.selfmastery.core.database.dao.MealDao
import com.core.selfmastery.core.database.dao.MusicDao
import com.core.selfmastery.core.database.dao.PracticeDao
import com.core.selfmastery.core.database.dao.ReminderDao
import com.core.selfmastery.core.database.dao.SubtaskDao
import com.core.selfmastery.core.database.dao.TaskDao
import com.core.selfmastery.core.database.dao.WorkoutDao
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.database.entity.FocusSessionEntity
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.MusicCategory
import com.core.selfmastery.core.database.entity.Playlist
import com.core.selfmastery.core.database.entity.PlaylistTrackCrossRef
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.Recurrence
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.database.entity.SubtaskEntity
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackCategoryCrossRef
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.util.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TaskRepository(
    private val dao: TaskDao,
    private val subtaskDao: SubtaskDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeActive(): Flow<List<TaskEntity>> = dao.observeActive()
    fun observeCompleted(): Flow<List<TaskEntity>> = dao.observeCompleted()
    fun search(query: String): Flow<List<TaskEntity>> = dao.search(query)
    fun observeSubtasks(taskId: Long): Flow<List<SubtaskEntity>> = subtaskDao.observeForTask(taskId)

    suspend fun add(
        title: String,
        notes: String?,
        priority: Int,
        dueAt: Long?,
        category: String,
        recurrence: String = Recurrence.NONE,
    ) {
        if (title.isBlank()) return
        dao.insert(
            TaskEntity(
                title = title.trim(),
                notes = notes?.trim()?.ifBlank { null },
                priority = priority,
                dueAt = dueAt,
                category = category,
                recurrence = recurrence,
            )
        )
    }

    /**
     * Completion with recurrence support: a recurring task generates its next
     * occurrence (due date advanced by the unit) while the completed instance
     * keeps its place in history. The next occurrence is a NEW row only when
     * recurrence != NONE; otherwise the task is simply marked completed.
     */
    suspend fun setCompleted(id: Long, completed: Boolean) {
        val task = dao.findById(id) ?: return
        if (!completed) {
            dao.setCompleted(id, false, null)
            return
        }
        if (task.recurrence == Recurrence.NONE || task.dueAt == null) {
            dao.setCompleted(id, true, clock())
            return
        }
        // Recurring: keep this instance completed in history and spawn a fresh
        // active occurrence with the due date advanced (single transaction).
        val nextDue = nextDueDate(task.dueAt!!, task.recurrence)
        dao.completeAndSpawnNext(task, nextDue, clock())
    }

    /** Pure next-occurrence math (also unit-tested directly). */
    fun nextDueDate(fromDueAt: Long, recurrence: String): Long {
        val base = java.time.Instant.ofEpochMilli(fromDueAt)
            .atZone(java.time.ZoneId.systemDefault())
        return when (recurrence) {
            Recurrence.DAILY -> base.plusDays(1)
            Recurrence.WEEKDAYS -> advanceToWeekday(base)
            Recurrence.WEEKLY -> base.plusWeeks(1)
            Recurrence.MONTHLY -> base.plusMonths(1)
            else -> base
        }.toInstant().toEpochMilli()
    }

    private fun advanceToWeekday(base: java.time.ZonedDateTime): java.time.ZonedDateTime {
        var next = base.plusDays(1)
        while (next.dayOfWeek == java.time.DayOfWeek.SATURDAY ||
            next.dayOfWeek == java.time.DayOfWeek.SUNDAY
        ) {
            next = next.plusDays(1)
        }
        return next
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun addSubtask(taskId: Long, title: String) {
        if (title.isBlank()) return
        val existing = subtaskDao.forTask(taskId)
        subtaskDao.insert(
            SubtaskEntity(
                taskId = taskId,
                title = title.trim(),
                position = existing.size,
            )
        )
    }

    suspend fun setSubtaskDone(id: Long, done: Boolean) = subtaskDao.setDone(id, done)
    suspend fun deleteSubtask(id: Long) = subtaskDao.delete(id)
}

/**
 * Journal entries are encrypted at rest (Android Keystore AES-GCM via
 * [com.core.selfmastery.core.security.JournalCrypto]). The crypto functions
 * are injected so the class stays unit-testable without Android; defaults
 * are identity functions.
 */
class JournalRepository(
    private val dao: JournalDao,
    private val encrypt: (String) -> String = { it },
    private val decrypt: (String) -> String? = { it },
) {
    /** Entries with text decrypted for display; undecryptable text shows a notice. */
    fun observeAll(): Flow<List<JournalEntry>> =
        dao.observeAll().map { entries -> entries.map { it.decrypted() } }

    fun search(query: String): Flow<List<JournalEntry>> =
        dao.search(query).map { entries ->
            // Search plaintext: match against decrypted text, return decrypted rows.
            entries.map { it.decrypted() }
                .filter {
                    it.text.contains(query, ignoreCase = true) ||
                        it.title?.contains(query, ignoreCase = true) == true ||
                        it.tags.contains(query, ignoreCase = true)
                }
        }

    private fun JournalEntry.decrypted(): JournalEntry = copy(
        text = decrypt(text) ?: "[locked — could not decrypt this entry]",
        title = title?.let { decrypt(it) },
    )

    suspend fun add(title: String?, text: String, mood: Int?, tags: String, kind: String) {
        if (text.isBlank() && title.isNullOrBlank()) return
        dao.insert(
            JournalEntry(
                createdAt = System.currentTimeMillis(),
                title = title?.trim()?.ifBlank { null }?.let(encrypt),
                text = encrypt(text.trim()),
                mood = mood,
                tags = tags.trim(),
                kind = kind,
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

class WorkoutRepository(private val dao: WorkoutDao) {
    fun observeAll(): Flow<List<WorkoutSession>> = dao.observeAll()

    suspend fun save(session: WorkoutSession): Long = dao.insert(session)
    suspend fun delete(id: Long) = dao.delete(id)
}

class PracticeRepository(private val dao: PracticeDao) {
    fun observeAll(): Flow<List<PracticeSession>> = dao.observeAll()
    fun observeSince(since: Long): Flow<List<PracticeSession>> = dao.observeSince(since)

    suspend fun log(type: String, technique: String, durationSec: Int) {
        if (durationSec < 5) return
        dao.insert(
            PracticeSession(
                timestamp = System.currentTimeMillis(),
                type = type,
                technique = technique,
                durationSec = durationSec,
            )
        )
    }
}

class NutritionRepository(private val dao: MealDao) {
    fun observeToday(): Flow<List<MealEntry>> =
        dao.observeBetween(TimeUtils.startOfDayMillis(), TimeUtils.endOfDayMillis())

    fun observeRecent(): Flow<List<MealEntry>> =
        dao.observeSince(System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000)

    suspend fun add(mealType: String, description: String, calories: Int?, proteinG: Int?) {
        if (description.isBlank()) return
        dao.insert(
            MealEntry(
                timestamp = System.currentTimeMillis(),
                mealType = mealType,
                description = description.trim(),
                calories = calories,
                proteinG = proteinG,
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

/**
 * Music library on the v0.2 many-to-many schema: tracks, categories,
 * playlists. One physical file can live in any number of categories and
 * playlists without duplication.
 */
class MusicRepository(private val dao: MusicDao) {

    fun observeAllTracks(): Flow<List<AudioTrack>> = dao.observeAllTracks()
    fun observeRecentlyAdded(): Flow<List<AudioTrack>> = dao.observeRecentlyAdded()
    fun observeCategories(): Flow<List<MusicCategory>> = dao.observeCategories()
    fun observePlaylists(): Flow<List<Playlist>> = dao.observePlaylists()
    fun searchTracks(query: String): Flow<List<AudioTrack>> = dao.searchTracks(query)
    fun observeTracksInCategory(categoryId: Long): Flow<List<AudioTrack>> = dao.observeTracksInCategory(categoryId)
    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>> = dao.observePlaylistTracks(playlistId)
    fun observeAllTrackCategories(): Flow<List<TrackCategoryCrossRef>> = dao.observeAllTrackCategories()
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>> = dao.observeAllPlaylistTracks()

    /** Ensures the built-in categories exist (idempotent, safe on every start). */
    suspend fun ensureBuiltinCategories() {
        if (dao.categoryCount() > 0) return
        MusicCategory.BUILTIN.forEachIndexed { index, name ->
            dao.insertCategory(MusicCategory(name = name, builtin = true, sortOrder = index))
        }
    }

    suspend fun add(title: String, uri: String, categories: List<String> = emptyList()): Long {
        val id = dao.insert(
            AudioTrack(
                title = title.ifBlank { "Untitled" },
                uri = uri,
            )
        )
        categories.forEach { assignCategory(id, it) }
        return id
    }

    suspend fun delete(id: Long) = dao.deleteTrack(id)
    suspend fun rename(id: Long, title: String) {
        if (title.isNotBlank()) dao.renameTrack(id, title.trim())
    }

    suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)

    /** Assigns a track to a category, creating the category when needed. */
    suspend fun assignCategory(trackId: Long, categoryName: String) {
        val name = categoryName.trim()
        if (name.isEmpty()) return
        val category = dao.findCategoryByName(name)
            ?: dao.insertCategory(MusicCategory(name = name, builtin = false, sortOrder = 500))
                .let { dao.findCategoryByName(name) }
            ?: return
        dao.insertTrackCategory(TrackCategoryCrossRef(trackId, category.id))
    }

    suspend fun removeCategory(trackId: Long, categoryId: Long) =
        dao.removeTrackCategory(trackId, categoryId)

    suspend fun createCategory(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1
        val existing = dao.findCategoryByName(trimmed)
        if (existing != null) return existing.id
        dao.insertCategory(MusicCategory(name = trimmed, builtin = false, sortOrder = 500))
        return dao.findCategoryByName(trimmed)?.id ?: -1
    }

    // --- Playlists -----------------------------------------------------------

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1
        return dao.insertPlaylist(Playlist(name = trimmed))
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        if (name.isNotBlank()) dao.renamePlaylist(id, name.trim())
    }

    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

    suspend fun addToPlaylist(playlistId: Long, trackId: Long) {
        val position = dao.playlistTrackCount(playlistId)
        dao.insertPlaylistTrack(PlaylistTrackCrossRef(playlistId, trackId, position))
    }

    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) =
        dao.removePlaylistTrack(playlistId, trackId)
}

/** Wake-up alarms (persistent, independent of the informational reminder engine). */
class AlarmRepository(private val dao: AlarmDao) {
    fun observeAll(): Flow<List<AlarmEntity>> = dao.observeAll()
    fun observeEnabled(): Flow<List<AlarmEntity>> = dao.observeEnabled()

    suspend fun save(alarm: AlarmEntity): Long =
        if (alarm.id == 0L) dao.insert(alarm) else dao.update(alarm).let { alarm.id }

    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)
    suspend fun findById(id: Long): AlarmEntity? = dao.findById(id)
}

/** User-created informational reminders. */
class ReminderRepository(private val dao: ReminderDao) {
    fun observeAll(): Flow<List<ReminderEntity>> = dao.observeAll()
    fun observeEnabled(): Flow<List<ReminderEntity>> = dao.observeEnabled()

    suspend fun save(reminder: ReminderEntity): Long =
        if (reminder.id == 0L) dao.insert(reminder) else dao.update(reminder).let { reminder.id }

    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)
}

/** Focus (Pomodoro / deep work) session history. */
class FocusRepository(private val dao: FocusDao) {
    fun observeAll(): Flow<List<FocusSessionEntity>> = dao.observeAll()
    fun observeSince(since: Long): Flow<List<FocusSessionEntity>> = dao.observeSince(since)

    suspend fun log(startedAt: Long, plannedMin: Int, actualMin: Int, taskId: Long?, completed: Boolean) {
        if (actualMin < 1) return
        dao.insert(
            FocusSessionEntity(
                startedAt = startedAt,
                plannedMin = plannedMin,
                actualMin = actualMin,
                taskId = taskId,
                completed = completed,
            )
        )
    }
}
