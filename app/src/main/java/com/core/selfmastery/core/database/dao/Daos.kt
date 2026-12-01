package com.core.selfmastery.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.core.selfmastery.core.database.entity.AiActionEntity
import com.core.selfmastery.core.database.entity.AiUsageEntity
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.FocusSessionEntity
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.MusicCategory
import com.core.selfmastery.core.database.entity.NotificationLogEntity
import com.core.selfmastery.core.database.entity.Playlist
import com.core.selfmastery.core.database.entity.PlaylistTrackCrossRef
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.database.entity.BodyLogEntity
import com.core.selfmastery.core.database.entity.SubtaskEntity
import com.core.selfmastery.core.database.entity.SmokeFreeEntity
import com.core.selfmastery.core.database.entity.VaultEntry
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackCategoryCrossRef
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.database.entity.WorkoutSession
import kotlinx.coroutines.flow.Flow

@Dao
interface DisciplineDao {
    @Query("SELECT * FROM discipline_entries ORDER BY date DESC")
    fun observeAll(): Flow<List<DisciplineEntry>>

    @Query("SELECT * FROM discipline_entries ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DisciplineEntry>>

    @Query("SELECT * FROM discipline_entries WHERE date = :date LIMIT 1")
    suspend fun findByDate(date: String): DisciplineEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DisciplineEntry)

    @Query("SELECT COUNT(*) FROM discipline_entries")
    suspend fun count(): Int

    // --- Backup snapshot / restore (full table, no limits) -------------------

    @Query("SELECT * FROM discipline_entries")
    suspend fun snapshot(): List<DisciplineEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<DisciplineEntry>): List<Long>
}

@Dao
interface WaterDao {
    @Insert
    suspend fun insert(entry: WaterEntry): Long

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entries WHERE timestamp BETWEEN :from AND :to")
    fun observeTotalBetween(from: Long, to: Long): Flow<Int>

    @Query("SELECT * FROM water_entries WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<WaterEntry>>

    @Query("SELECT * FROM water_entries WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<WaterEntry>>

    @Query("DELETE FROM water_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM water_entries")
    suspend fun snapshot(): List<WaterEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<WaterEntry>): List<Long>
}

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("UPDATE tasks SET completed = :completed, completedAt = :completedAt WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean, completedAt: Long?)

    /**
     * Completes the current instance (kept in history) and inserts a fresh
     * active occurrence with the due date moved forward. Runs in one transaction.
     */
    @Transaction
    suspend fun completeAndSpawnNext(task: TaskEntity, nextDueAt: Long, now: Long) {
        setCompleted(task.id, true, now)
        insert(
            task.copy(
                id = 0,
                dueAt = nextDueAt,
                completed = false,
                completedAt = null,
                createdAt = now,
            )
        )
    }

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM tasks WHERE completed = 0 ORDER BY priority DESC, dueAt IS NULL, dueAt ASC, createdAt DESC")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE completed = 1 ORDER BY completedAt DESC LIMIT 50")
    fun observeCompleted(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 30")
    fun search(query: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks")
    suspend fun snapshot(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(tasks: List<TaskEntity>): List<Long>
}

@Dao
interface SubtaskDao {
    @Insert
    suspend fun insert(subtask: SubtaskEntity): Long

    @Query("UPDATE subtasks SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    fun observeForTask(taskId: Long): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    suspend fun forTask(taskId: Long): List<SubtaskEntity>

    @Query("SELECT * FROM subtasks")
    suspend fun snapshot(): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(subtasks: List<SubtaskEntity>): List<Long>
}

@Dao
interface JournalDao {
    @Insert
    suspend fun insert(entry: JournalEntry): Long

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM journal_entries ORDER BY createdAt DESC LIMIT 300")
    fun observeAll(): Flow<List<JournalEntry>>

    @Query("SELECT * FROM journal_entries WHERE text LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 50")
    fun search(query: String): Flow<List<JournalEntry>>

    @Query("SELECT * FROM journal_entries")
    suspend fun snapshot(): List<JournalEntry>

    /** Journal is inserted exactly as stored (encrypted) — restore is only readable on the same install. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<JournalEntry>): List<Long>
}

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(session: WorkoutSession): Long

    @Query("SELECT * FROM workout_sessions ORDER BY createdAt DESC LIMIT 200")
    fun observeAll(): Flow<List<WorkoutSession>>

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM workout_sessions")
    suspend fun snapshot(): List<WorkoutSession>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(sessions: List<WorkoutSession>): List<Long>
}

@Dao
interface PracticeDao {
    @Insert
    suspend fun insert(session: PracticeSession): Long

    @Query("SELECT * FROM practice_sessions ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<PracticeSession>>

    @Query("SELECT * FROM practice_sessions WHERE timestamp >= :since")
    fun observeSince(since: Long): Flow<List<PracticeSession>>

    @Query("SELECT * FROM practice_sessions")
    suspend fun snapshot(): List<PracticeSession>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(sessions: List<PracticeSession>): List<Long>
}

@Dao
interface MealDao {
    @Insert
    suspend fun insert(entry: MealEntry): Long

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM meal_entries WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<MealEntry>>

    @Query("SELECT * FROM meal_entries WHERE timestamp >= :since ORDER BY timestamp DESC LIMIT 300")
    fun observeSince(since: Long): Flow<List<MealEntry>>

    @Query("SELECT * FROM meal_entries")
    suspend fun snapshot(): List<MealEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<MealEntry>): List<Long>
}

@Dao
interface MusicDao {
    // --- Tracks ------------------------------------------------------------
    @Insert
    suspend fun insert(track: AudioTrack): Long

    @Query("DELETE FROM audio_tracks WHERE id = :id")
    suspend fun deleteTrack(id: Long)

    @Query("UPDATE audio_tracks SET title = :title WHERE id = :id")
    suspend fun renameTrack(id: Long, title: String)

    @Query("UPDATE audio_tracks SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: Long)

    @Query("SELECT * FROM audio_tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<AudioTrack>>

    @Query("SELECT * FROM audio_tracks ORDER BY addedAt DESC")
    fun observeRecentlyAdded(): Flow<List<AudioTrack>>

    @Query("SELECT * FROM audio_tracks WHERE title LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC LIMIT 30")
    fun searchTracks(query: String): Flow<List<AudioTrack>>

    // --- Categories ----------------------------------------------------------
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: MusicCategory): Long

    @Query("SELECT * FROM music_categories ORDER BY builtin DESC, sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeCategories(): Flow<List<MusicCategory>>

    @Query("SELECT * FROM music_categories WHERE name = :name LIMIT 1")
    suspend fun findCategoryByName(name: String): MusicCategory?

    @Query("DELETE FROM music_categories WHERE id = :id AND builtin = 0")
    suspend fun deleteCustomCategory(id: Long)

    @Query("SELECT COUNT(*) FROM music_categories")
    suspend fun categoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrackCategory(cross: TrackCategoryCrossRef)

    @Query("DELETE FROM track_categories WHERE trackId = :trackId AND categoryId = :categoryId")
    suspend fun removeTrackCategory(trackId: Long, categoryId: Long)

    @Query(
        "SELECT audio_tracks.* FROM audio_tracks " +
            "JOIN track_categories ON audio_tracks.id = track_categories.trackId " +
            "WHERE track_categories.categoryId = :categoryId " +
            "ORDER BY audio_tracks.title COLLATE NOCASE ASC"
    )
    fun observeTracksInCategory(categoryId: Long): Flow<List<AudioTrack>>

    @Query("SELECT categoryId FROM track_categories WHERE trackId = :trackId")
    fun observeCategoryIdsFor(trackId: Long): Flow<List<Long>>

    @Query("SELECT * FROM track_categories")
    fun observeAllTrackCategories(): Flow<List<TrackCategoryCrossRef>>

    @Query("SELECT * FROM playlist_tracks")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    // --- Playlists -----------------------------------------------------------
    @Insert
    suspend fun insertPlaylist(playlist: Playlist): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    fun observePlaylists(): Flow<List<Playlist>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(cross: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removePlaylistTrack(playlistId: Long, trackId: Long)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun playlistTrackCount(playlistId: Long): Int

    @Query("SELECT * FROM audio_tracks")
    suspend fun snapshotTracks(): List<AudioTrack>

    @Query("SELECT * FROM music_categories")
    suspend fun snapshotCategories(): List<MusicCategory>

    @Query("SELECT * FROM track_categories")
    suspend fun snapshotTrackCategories(): List<TrackCategoryCrossRef>

    @Query("SELECT * FROM playlists")
    suspend fun snapshotPlaylists(): List<Playlist>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun snapshotPlaylistTracks(): List<PlaylistTrackCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreTracks(tracks: List<AudioTrack>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreCategories(categories: List<MusicCategory>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreTrackCategories(refs: List<TrackCategoryCrossRef>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restorePlaylists(playlists: List<Playlist>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restorePlaylistTracks(refs: List<PlaylistTrackCrossRef>): List<Long>

    @Query(
        "SELECT audio_tracks.* FROM audio_tracks " +
            "JOIN playlist_tracks ON audio_tracks.id = playlist_tracks.trackId " +
            "WHERE playlist_tracks.playlistId = :playlistId " +
            "ORDER BY playlist_tracks.position ASC, audio_tracks.addedAt ASC"
    )
    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>>
}

@Dao
interface AlarmDao {
    @Insert
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE alarms SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE enabled = 1 ORDER BY hour ASC, minute ASC")
    fun observeEnabled(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms")
    suspend fun snapshot(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(alarms: List<AlarmEntity>): List<Long>
}

@Dao
interface ReminderDao {
    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("SELECT * FROM reminders ORDER BY minuteOfDay ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE enabled = 1 ORDER BY minuteOfDay ASC")
    fun observeEnabled(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun snapshot(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(reminders: List<ReminderEntity>): List<Long>
}

@Dao
interface FocusDao {
    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT 200")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :since")
    fun observeSince(since: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions")
    suspend fun snapshot(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(sessions: List<FocusSessionEntity>): List<Long>
}

@Dao
interface AiActionDao {
    @Insert
    suspend fun insert(action: AiActionEntity): Long

    @Query("SELECT * FROM ai_actions ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<AiActionEntity>>

    @Query("DELETE FROM ai_actions")
    suspend fun clear()
}

/**
 * Notification audit trail (schema v4). Rows are written by
 * [com.core.selfmastery.core.alarm.NotificationHelper] for every posted
 * notification and shown in Settings → Notifications.
 */
@Dao
interface NotificationLogDao {
    @Insert
    suspend fun insert(entry: NotificationLogEntity)

    @Query("SELECT * FROM notification_log ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<NotificationLogEntity>>

    @Query("DELETE FROM notification_log WHERE timestamp < :before")
    suspend fun prune(before: Long)

    @Query("DELETE FROM notification_log")
    suspend fun clear()
}

@Dao
interface UrgeDao {
    @Insert
    suspend fun insert(event: UrgeEventEntity): Long

    @Query("SELECT * FROM urge_events ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<UrgeEventEntity>>

    @Query("SELECT * FROM urge_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<UrgeEventEntity>>

    @Query("DELETE FROM urge_events WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM urge_events")
    suspend fun snapshot(): List<UrgeEventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(events: List<UrgeEventEntity>): List<Long>
}

// ---------------------------------------------------------------------------
// v1.0 — The All-Rounder DAOs
// ---------------------------------------------------------------------------

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_entries ORDER BY favorite DESC, title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<VaultEntry>>

    @Query("SELECT * FROM vault_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): VaultEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: VaultEntry): Long

    @Query("DELETE FROM vault_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM vault_entries")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM vault_entries")
    suspend fun snapshot(): List<VaultEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<VaultEntry>): List<Long>
}

@Dao
interface BodyLogDao {
    @Insert
    suspend fun insert(entry: BodyLogEntity): Long

    @Query("SELECT * FROM body_logs WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<BodyLogEntity>>

    @Query("SELECT COUNT(*) FROM body_logs WHERE kind = :kind AND timestamp >= :since")
    suspend fun countSince(kind: String, since: Long): Int

    @Query("DELETE FROM body_logs WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM body_logs")
    suspend fun snapshot(): List<BodyLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<BodyLogEntity>): List<Long>
}

@Dao
interface SmokeFreeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SmokeFreeEntity)

    @Query("SELECT * FROM smoke_free_days ORDER BY date DESC")
    fun observeAll(): Flow<List<SmokeFreeEntity>>

    @Query("SELECT * FROM smoke_free_days WHERE date = :date LIMIT 1")
    suspend fun findByDate(date: String): SmokeFreeEntity?

    @Query("SELECT * FROM smoke_free_days")
    suspend fun snapshot(): List<SmokeFreeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<SmokeFreeEntity>): List<Long>
}

@Dao
interface AiUsageDao {
    @Query("SELECT * FROM ai_usage WHERE date >= :since ORDER BY date DESC")
    fun observeSince(since: String): Flow<List<AiUsageEntity>>

    @Query("SELECT * FROM ai_usage WHERE date = :date LIMIT 1")
    suspend fun findByDate(date: String): AiUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AiUsageEntity)

    /** Month-to-date totals across providers. */
    @Query(
        "SELECT COALESCE(SUM(requests),0) AS requests, " +
            "COALESCE(SUM(inputTokens),0) AS inputTokens, " +
            "COALESCE(SUM(outputTokens),0) AS outputTokens " +
            "FROM ai_usage WHERE date >= :since"
    )
    suspend fun totalsSince(since: String): AiUsageTotals

    @Query("SELECT * FROM ai_usage")
    suspend fun snapshot(): List<AiUsageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(entries: List<AiUsageEntity>): List<Long>
}

/** Aggregate usage row (Room POJO — column aliases must match these names). */
data class AiUsageTotals(
    val requests: Int = 0,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
)
