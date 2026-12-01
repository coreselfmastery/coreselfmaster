package com.core.selfmastery.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.core.selfmastery.core.database.dao.AiActionDao
import com.core.selfmastery.core.database.dao.AiUsageDao
import com.core.selfmastery.core.database.dao.AlarmDao
import com.core.selfmastery.core.database.dao.AppLimitDao
import com.core.selfmastery.core.database.dao.BodyLogDao
import com.core.selfmastery.core.database.dao.DisciplineDao
import com.core.selfmastery.core.database.dao.FocusDao
import com.core.selfmastery.core.database.dao.GoalDao
import com.core.selfmastery.core.database.dao.GoalLogDao
import com.core.selfmastery.core.database.dao.JournalDao
import com.core.selfmastery.core.database.dao.LifeDao
import com.core.selfmastery.core.database.dao.MealDao
import com.core.selfmastery.core.database.dao.MusicDao
import com.core.selfmastery.core.database.dao.NotificationLogDao
import com.core.selfmastery.core.database.dao.PlaceDao
import com.core.selfmastery.core.database.dao.PracticeDao
import com.core.selfmastery.core.database.dao.ReminderDao
import com.core.selfmastery.core.database.dao.SmokeFreeDao
import com.core.selfmastery.core.database.dao.SubtaskDao
import com.core.selfmastery.core.database.dao.TaskDao
import com.core.selfmastery.core.database.dao.UrgeDao
import com.core.selfmastery.core.database.dao.VaultDao
import com.core.selfmastery.core.database.dao.WaterDao
import com.core.selfmastery.core.database.dao.WorkoutDao
import com.core.selfmastery.core.database.entity.AiActionEntity
import com.core.selfmastery.core.database.entity.AiUsageEntity
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.AppLimitEntity
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.database.entity.BodyLogEntity
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.FocusSessionEntity
import com.core.selfmastery.core.database.entity.GoalEntity
import com.core.selfmastery.core.database.entity.GoalLogEntity
import com.core.selfmastery.core.database.entity.DailyMetricEntity
import com.core.selfmastery.core.database.entity.JapaSessionEntity
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.MusicCategory
import com.core.selfmastery.core.database.entity.NotificationLogEntity
import com.core.selfmastery.core.database.entity.PlaceVisitEntity
import com.core.selfmastery.core.database.entity.Playlist
import com.core.selfmastery.core.database.entity.PlaylistTrackCrossRef
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.database.entity.RoutineLogEntity
import com.core.selfmastery.core.database.entity.SmokeFreeEntity
import com.core.selfmastery.core.database.entity.SubtaskEntity
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackCategoryCrossRef
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import com.core.selfmastery.core.database.entity.VaultEntry
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.database.entity.WorkoutSession

@Database(
    entities = [
        DisciplineEntry::class,
        WaterEntry::class,
        TaskEntity::class,
        SubtaskEntity::class,
        JournalEntry::class,
        WorkoutSession::class,
        PracticeSession::class,
        MealEntry::class,
        AudioTrack::class,
        MusicCategory::class,
        TrackCategoryCrossRef::class,
        Playlist::class,
        PlaylistTrackCrossRef::class,
        AlarmEntity::class,
        ReminderEntity::class,
        FocusSessionEntity::class,
        AiActionEntity::class,
        NotificationLogEntity::class,
        UrgeEventEntity::class,
        ProgressPhotoEntity::class,
        DailyMetricEntity::class,
        JapaSessionEntity::class,
        RoutineLogEntity::class,
        VaultEntry::class,
        BodyLogEntity::class,
        SmokeFreeEntity::class,
        AiUsageEntity::class,
        GoalEntity::class,
        GoalLogEntity::class,
        PlaceVisitEntity::class,
        AppLimitEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class CoreDatabase : RoomDatabase() {
    abstract fun disciplineDao(): DisciplineDao
    abstract fun waterDao(): WaterDao
    abstract fun taskDao(): TaskDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun journalDao(): JournalDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun practiceDao(): PracticeDao
    abstract fun mealDao(): MealDao
    abstract fun musicDao(): MusicDao
    abstract fun alarmDao(): AlarmDao
    abstract fun reminderDao(): ReminderDao
    abstract fun focusDao(): FocusDao
    abstract fun aiActionDao(): AiActionDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun urgeDao(): UrgeDao
    abstract fun lifeDao(): LifeDao
    abstract fun vaultDao(): VaultDao
    abstract fun bodyLogDao(): BodyLogDao
    abstract fun smokeFreeDao(): SmokeFreeDao
    abstract fun aiUsageDao(): AiUsageDao
    abstract fun goalDao(): GoalDao
    abstract fun goalLogDao(): GoalLogDao
    abstract fun placeDao(): PlaceDao
    abstract fun appLimitDao(): AppLimitDao

    companion object {

        /**
         * v1 -> v2 (v0.1.0 -> v0.2.0). Non-destructive by design:
         * - Music: single-category `tracks` becomes `audio_tracks` +
         *   `music_categories` + `track_categories` (many-to-many) +
         *   `playlists` + `playlist_tracks`. Old category strings are
         *   preserved as category rows and linked; no audio re-import needed.
         * - Tasks: adds `recurrence` and `sortOrder` columns; new `subtasks`.
         * - New independent systems: `alarms`, `reminders`, `focus_sessions`.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `audio_tracks` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `uri` TEXT NOT NULL, " +
                        "`isFavorite` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO audio_tracks (id, title, uri, isFavorite, addedAt) " +
                        "SELECT id, title, uri, isFavorite, addedAt FROM tracks"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `music_categories` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `builtin` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_music_categories_name` ON `music_categories` (`name`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_categories` (" +
                        "`trackId` INTEGER NOT NULL, `categoryId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`trackId`, `categoryId`), " +
                        "FOREIGN KEY(`trackId`) REFERENCES `audio_tracks`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`categoryId`) REFERENCES `music_categories`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_categories_trackId` ON `track_categories` (`trackId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_categories_categoryId` ON `track_categories` (`categoryId`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_tracks` (" +
                        "`playlistId` INTEGER NOT NULL, `trackId` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlistId`, `trackId`), " +
                        "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`trackId`) REFERENCES `audio_tracks`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId` ON `playlist_tracks` (`trackId`)"
                )

                // Seed the built-in categories.
                MusicCategory.BUILTIN.forEachIndexed { index, name ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO music_categories (name, builtin, sortOrder) VALUES (?, 1, ?)",
                        arrayOf(name, index)
                    )
                }

                // Carry over v1 category strings as user categories and link them.
                val cursor = db.query("SELECT DISTINCT category FROM tracks")
                val oldCategories = mutableListOf<String>()
                while (cursor.moveToNext()) oldCategories.add(cursor.getString(0))
                cursor.close()
                for (old in oldCategories) {
                    val mapped = MusicCategory.fromV1(old)
                    db.execSQL(
                        "INSERT OR IGNORE INTO music_categories (name, builtin, sortOrder) VALUES (?, 0, 500)",
                        arrayOf(mapped)
                    )
                }
                db.execSQL(
                    "INSERT OR IGNORE INTO track_categories (trackId, categoryId) " +
                        "SELECT t.id, c.id FROM tracks t JOIN music_categories c " +
                        "ON c.name COLLATE NOCASE = t.category COLLATE NOCASE"
                )
                db.execSQL("DROP TABLE tracks")

                // Tasks: new columns + subtasks.
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `subtasks` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`taskId` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                        "`done` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_subtasks_taskId` ON `subtasks` (`taskId`)"
                )

                // Alarms.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `alarms` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`label` TEXT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, " +
                        "`daysMask` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "`vibrate` INTEGER NOT NULL, `challenge` TEXT NOT NULL, " +
                        "`challengeLevel` INTEGER NOT NULL, `snoozeMinutes` INTEGER NOT NULL, " +
                        "`ringMinutes` INTEGER NOT NULL, `gradualVolume` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )

                // Custom reminders.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`label` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`minuteOfDay` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL, " +
                        "`enabled` INTEGER NOT NULL, `vibrate` INTEGER NOT NULL, " +
                        "`snoozeMinutes` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )

                // Focus sessions.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `focus_sessions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, `plannedMin` INTEGER NOT NULL, " +
                        "`actualMin` INTEGER NOT NULL, `taskId` INTEGER, `completed` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v2 -> v3 (v0.2.0 -> v0.3.0). Non-destructive: adds the `ai_actions`
         * history table used by the CORE AI console. Nothing else changes.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ai_actions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `input` TEXT NOT NULL, " +
                        "`intent` TEXT NOT NULL, `summary` TEXT NOT NULL, " +
                        "`success` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v3 -> v4 (v0.3.0 -> v0.4.0). Non-destructive: adds the
         * `notification_log` audit trail used by the notification history.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notification_log` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `channel` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, `text` TEXT NOT NULL)"
                )
            }
        }

        /**
         * v4 -> v5 (v0.5.0 -> v0.6.0). Adds the urge journal used by the
         * brahmacharya analytics. Purely additive; existing rows untouched.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `urge_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `intensity` INTEGER NOT NULL, " +
                        "`trigger` TEXT NOT NULL, `resisted` INTEGER NOT NULL, " +
                        "`durationSec` INTEGER NOT NULL, `note` TEXT NOT NULL)"
                )
            }
        }

        /**
         * v5 -> v6 (v0.9.0). Additive: progress photos, daily metrics, Japa
         * sessions and routine checklist rows. Existing data is untouched.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `progress_photos` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                        "`filePath` TEXT NOT NULL, `caption` TEXT, `weightKg` REAL, `note` TEXT)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_progress_photos_timestamp` ON `progress_photos` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_progress_photos_category` ON `progress_photos` (`category`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_metrics` (" +
                        "`date` TEXT PRIMARY KEY NOT NULL, `weightKg` REAL, " +
                        "`sleepMinutes` INTEGER, `steps` INTEGER NOT NULL, " +
                        "`mood` INTEGER, `note` TEXT, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `japa_sessions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `mantra` TEXT NOT NULL, " +
                        "`count` INTEGER NOT NULL, `durationSec` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_japa_sessions_timestamp` ON `japa_sessions` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `routine_logs` (" +
                        "`date` TEXT NOT NULL, `routineId` TEXT NOT NULL, " +
                        "`completedAt` INTEGER NOT NULL, PRIMARY KEY(`date`, `routineId`))"
                )
            }
        }

        /**
         * v6 -> v7 (v1.0.0 The All-Rounder). Additive: encrypted vault entries,
         * body elimination logs and smoke-free day rows. Existing data untouched.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vault_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`category` TEXT NOT NULL, `title` TEXT NOT NULL, `username` TEXT NOT NULL, " +
                        "`secretEnc` TEXT NOT NULL, `url` TEXT NOT NULL, `notesEnc` TEXT NOT NULL, " +
                        "`favorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_vault_entries_category` ON `vault_entries` (`category`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `kind` TEXT NOT NULL, `bristol` INTEGER)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_body_logs_timestamp` ON `body_logs` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `smoke_free_days` (" +
                        "`date` TEXT PRIMARY KEY NOT NULL, `smokeFree` INTEGER NOT NULL, " +
                        "`cigarettesSmoked` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ai_usage` (" +
                        "`date` TEXT PRIMARY KEY NOT NULL, `provider` TEXT NOT NULL, " +
                        "`requests` INTEGER NOT NULL, `inputTokens` INTEGER NOT NULL, " +
                        "`outputTokens` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v7 -> v8 (v1.1.0 wave 3). Additive: goals with logs (make-up-day
         * streak engine), saved places for the map, per-app daily limits.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `goals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `unit` TEXT NOT NULL, " +
                        "`dailyTarget` INTEGER NOT NULL, `builtin` INTEGER NOT NULL, " +
                        "`archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `goal_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`goalId` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_goal_logs_goalId` ON `goal_logs` (`goalId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_goal_logs_date` ON `goal_logs` (`date`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `place_visits` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `label` TEXT NOT NULL, " +
                        "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                        "`isHome` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_place_visits_timestamp` ON `place_visits` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `app_limits` (" +
                        "`packageName` TEXT PRIMARY KEY NOT NULL, " +
                        "`label` TEXT NOT NULL, `minutesPerDay` INTEGER NOT NULL, " +
                        "`lastNudgeDate` TEXT NOT NULL)"
                )
            }
        }

        fun build(context: Context): CoreDatabase =
            Room.databaseBuilder(context, CoreDatabase::class.java, "core_self_mastery.db")
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                )
                .build()
    }
}
