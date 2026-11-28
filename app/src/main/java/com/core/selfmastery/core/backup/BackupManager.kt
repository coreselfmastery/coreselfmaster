package com.core.selfmastery.core.backup

import android.content.Context
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.alarm.AlarmScheduler
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.database.entity.AudioTrack
import com.core.selfmastery.core.database.entity.DailyMetricEntity
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.FocusSessionEntity
import com.core.selfmastery.core.database.entity.JapaSessionEntity
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.MusicCategory
import com.core.selfmastery.core.database.entity.Playlist
import com.core.selfmastery.core.database.entity.PlaylistTrackCrossRef
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.ReminderEntity
import com.core.selfmastery.core.database.entity.RoutineLogEntity
import com.core.selfmastery.core.database.entity.SubtaskEntity
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackCategoryCrossRef
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.widget.WidgetUpdater
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Owner-controlled backup and restore (spec §20: "Backup and restore",
 * "Data export"). Design rules, matching the Master Directive:
 *
 *  - Export writes a single JSON document the owner picks via SAF; the app
 *    never uploads anything anywhere.
 *  - Journal entries are exported EXACTLY as stored — AES-GCM encrypted with
 *    a Keystore key that never leaves this device. They restore fine on the
 *    same install; on another device they remain sealed. The UI says so.
 *  - Imported audio files are NOT copied — music metadata references SAF
 *    URIs, which stay valid per Android's persisted-permission rules.
 *  - Restore is additive and id-preserving with IGNORE on conflicts: rows
 *    that already exist (same id) are kept untouched, so restoring twice or
 *    restoring into an existing install never destroys data.
 *  - After a restore, alarms and reminders are re-armed and widgets refresh.
 */
class BackupManager(private val context: Context, private val container: AppContainer) {

    companion object {
        const val FORMAT = "core-self-mastery-backup"
        const val FORMAT_VERSION = 1
    }

    // ------------------------------------------------------------------ export

    suspend fun export(): String {
        val db = container.database
        val settings = container.settingsRepository.settingsFlow.first()

        val root = JSONObject().apply {
            put("format", FORMAT)
            put("formatVersion", FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("appVersion", "0.9.0")

            put("settings", JSONObject().apply {
                put("onboardingComplete", settings.onboardingComplete)
                put("displayName", settings.displayName)
                put("themeMode", settings.themeMode.name)
                put("accentHex", settings.accentHex)
                put("waterTargetMl", settings.waterTargetMl)
                put("bedtimeMin", settings.bedtimeMin)
                put("waketimeMin", settings.waketimeMin)
                put("voiceEnabled", settings.voiceEnabled)
                put("voiceRate", settings.voiceRate.toDouble())
                put("voicePitch", settings.voicePitch.toDouble())
                put("soundEffectsEnabled", settings.soundEffectsEnabled)
                put("pledgeText", settings.pledgeText)
                put("sleepChecklistDate", settings.sleepChecklistDate)
                put("sleepChecklistMask", settings.sleepChecklistMask)
            })

            put("discipline", JSONArray(db.disciplineDao().snapshot().map { it.toJson() }))
            put("urges", JSONArray(db.urgeDao().snapshot().map { it.toJson() }))
            put("water", JSONArray(db.waterDao().snapshot().map { it.toJson() }))
            put("tasks", JSONArray(db.taskDao().snapshot().map { it.toJson() }))
            put("subtasks", JSONArray(db.subtaskDao().snapshot().map { it.toJson() }))
            put("journal", JSONArray(db.journalDao().snapshot().map { it.toJson() }))
            put("workouts", JSONArray(db.workoutDao().snapshot().map { it.toJson() }))
            put("practice", JSONArray(db.practiceDao().snapshot().map { it.toJson() }))
            put("meals", JSONArray(db.mealDao().snapshot().map { it.toJson() }))
            put(
                "music", JSONObject().apply {
                    put("tracks", JSONArray(db.musicDao().snapshotTracks().map { it.toJson() }))
                    put("categories", JSONArray(db.musicDao().snapshotCategories().map { it.toJson() }))
                    put("trackCategories", JSONArray(db.musicDao().snapshotTrackCategories().map { it.toJson() }))
                    put("playlists", JSONArray(db.musicDao().snapshotPlaylists().map { it.toJson() }))
                    put("playlistTracks", JSONArray(db.musicDao().snapshotPlaylistTracks().map { it.toJson() }))
                }
            )
            put("alarms", JSONArray(db.alarmDao().snapshot().map { it.toJson() }))
            put("reminders", JSONArray(db.reminderDao().snapshot().map { it.toJson() }))
            put("focus", JSONArray(db.focusDao().snapshot().map { it.toJson() }))
            put("dailyMetrics", JSONArray(db.lifeDao().snapshotMetrics().map { it.toJson() }))
            put("japa", JSONArray(db.lifeDao().snapshotJapa().map { it.toJson() }))
            put("routines", JSONArray(db.lifeDao().snapshotRoutines().map { it.toJson() }))
        }
        return root.toString(2)
    }

    // ------------------------------------------------------------------ import

    data class ImportResult(
        val tasks: Int,
        val water: Int,
        val discipline: Int,
        val journal: Int,
        val workouts: Int,
        val practice: Int,
        val meals: Int,
        val tracks: Int,
        val alarms: Int,
        val reminders: Int,
        val focus: Int,
        val urges: Int,
        val metrics: Int,
        val japa: Int,
        val routines: Int,
    ) {
        val total: Int get() = tasks + water + discipline + journal + workouts + practice +
            meals + tracks + alarms + reminders + focus + urges + metrics + japa + routines
    }

    suspend fun import(json: String): ImportResult {
        val root = JSONObject(json)
        check(root.optString("format") == FORMAT) { "Not a CORE SELF MASTERY backup file" }
        val db = container.database

        // Order matters for foreign keys: tracks/categories/playlists before
        // their cross-references; tasks before subtasks.
        val music = root.optJSONObject("music") ?: JSONObject()
        val tracks = db.musicDao()
            .restoreTracks(music.optEntities("tracks") { audioTrackFromJson(it) })
            .count { it > 0 }
        db.musicDao().restoreCategories(music.optEntities("categories") { musicCategoryFromJson(it) })
        db.musicDao().restoreTrackCategories(music.optEntities("trackCategories") { trackCategoryFromJson(it) })
        db.musicDao().restorePlaylists(music.optEntities("playlists") { playlistFromJson(it) })
        db.musicDao().restorePlaylistTracks(music.optEntities("playlistTracks") { playlistTrackFromJson(it) })

        val tasks = db.taskDao().restore(root.optEntities("tasks") { taskFromJson(it) }).count { it > 0 }
        db.subtaskDao().restore(root.optEntities("subtasks") { subtaskFromJson(it) })
        val water = db.waterDao().restore(root.optEntities("water") { waterEntryFromJson(it) }).count { it > 0 }
        val discipline = db.disciplineDao().restore(root.optEntities("discipline") { disciplineEntryFromJson(it) }).count { it > 0 }
        val journal = db.journalDao().restore(root.optEntities("journal") { journalEntryFromJson(it) }).count { it > 0 }
        val workouts = db.workoutDao().restore(root.optEntities("workouts") { workoutFromJson(it) }).count { it > 0 }
        val practice = db.practiceDao().restore(root.optEntities("practice") { practiceFromJson(it) }).count { it > 0 }
        val meals = db.mealDao().restore(root.optEntities("meals") { mealEntryFromJson(it) }).count { it > 0 }
        val alarms = db.alarmDao().restore(root.optEntities("alarms") { alarmFromJson(it) }).count { it > 0 }
        val reminders = db.reminderDao().restore(root.optEntities("reminders") { reminderFromJson(it) }).count { it > 0 }
        val focus = db.focusDao().restore(root.optEntities("focus") { focusFromJson(it) }).count { it > 0 }
        val urges = db.urgeDao().restore(root.optEntities("urges") { urgeEventFromJson(it) }).count { it > 0 }
        val metrics = root.optEntities("dailyMetrics") { dailyMetricFromJson(it) }
        db.lifeDao().restoreMetrics(metrics)
        val japa = db.lifeDao().restoreJapa(root.optEntities("japa") { japaFromJson(it) }).count { it > 0 }
        val routines = db.lifeDao().restoreRoutines(root.optEntities("routines") { routineLogFromJson(it) }).count { it > 0 }

        restoreSettings(root.optJSONObject("settings"))

        // Re-arm schedules and refresh widgets so restored alarms go live.
        val settings = container.settingsRepository.settingsFlow.first()
        AlarmScheduler.rescheduleAll(context, settings)
        WidgetUpdater.refreshAll(context)

        return ImportResult(
            tasks = tasks,
            water = water,
            discipline = discipline,
            journal = journal,
            workouts = workouts,
            practice = practice,
            meals = meals,
            tracks = tracks,
            alarms = alarms,
            reminders = reminders,
            focus = focus,
            urges = urges,
            metrics = metrics.size,
            japa = japa,
            routines = routines,
        )
    }

    private suspend fun restoreSettings(json: JSONObject?) {
        if (json == null) return
        val repo: SettingsRepository = container.settingsRepository
        if (json.has("onboardingComplete")) {
            repo.setOnboardingComplete(json.optBoolean("onboardingComplete", true))
        }
        json.optString("displayName").takeIf { it.isNotEmpty() }?.let { repo.setDisplayName(it) }
        json.optString("themeMode").takeIf { it.isNotEmpty() }?.let {
            repo.setThemeMode(runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM))
        }
        json.optString("accentHex").takeIf { it.isNotEmpty() }?.let { repo.setAccentHex(it) }
        json.optInt("waterTargetMl", -1).takeIf { it > 0 }?.let { repo.setWaterTargetMl(it) }
        json.optInt("bedtimeMin", -1).takeIf { it in 0..1439 }?.let { repo.setBedtimeMin(it) }
        json.optInt("waketimeMin", -1).takeIf { it in 0..1439 }?.let { repo.setWaketimeMin(it) }
        json.optString("pledgeText").takeIf { it.isNotEmpty() }?.let { repo.setPledgeText(it) }
        if (json.has("voiceEnabled")) repo.setVoiceEnabled(json.optBoolean("voiceEnabled", true))
        json.optDouble("voiceRate", 0.0).takeIf { it in 0.5..1.6 }?.let { repo.setVoiceRate(it.toFloat()) }
        json.optDouble("voicePitch", 0.0).takeIf { it in 0.55..1.2 }?.let { repo.setVoicePitch(it.toFloat()) }
        if (json.has("soundEffectsEnabled")) repo.setSoundEffects(json.optBoolean("soundEffectsEnabled", true))
        val checklistDate = json.optString("sleepChecklistDate")
        if (checklistDate.isNotEmpty()) {
            repo.setSleepChecklist(checklistDate, json.optInt("sleepChecklistMask", 0))
        }
    }
}

// ---------------------------------------------------------------------------
// JSON mapping helpers (org.json — no extra dependencies, Android built-in).
// ---------------------------------------------------------------------------

private fun <T> JSONObject.optEntities(key: String, build: (JSONObject) -> T): List<T> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        runCatching { build(array.getJSONObject(i)) }.getOrNull()
    }
}

private fun DisciplineEntry.toJson() = JSONObject()
    .put("date", date).put("checkedIn", checkedIn).put("relapsed", relapsed)
    .put("urgesResisted", urgesResisted).put("mood", mood ?: JSONObject.NULL)
    .put("note", note ?: JSONObject.NULL).put("updatedAt", updatedAt)

private fun UrgeEventEntity.toJson() = JSONObject()
    .put("id", id).put("timestamp", timestamp).put("intensity", intensity)
    .put("trigger", trigger).put("resisted", resisted)
    .put("durationSec", durationSec).put("note", note)

private fun urgeEventFromJson(o: JSONObject) = UrgeEventEntity(
    id = 0,
    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
    intensity = o.optInt("intensity", 3).coerceIn(1, 5),
    trigger = o.optString("trigger"),
    resisted = o.optBoolean("resisted", true),
    durationSec = o.optInt("durationSec", 0),
    note = o.optString("note"),
)

private fun disciplineEntryFromJson(o: JSONObject) = DisciplineEntry(
    date = o.getString("date"),
    checkedIn = o.getBoolean("checkedIn"),
    relapsed = o.getBoolean("relapsed"),
    urgesResisted = o.getInt("urgesResisted"),
    mood = if (o.isNull("mood")) null else o.getInt("mood"),
    note = if (o.isNull("note")) null else o.getString("note"),
    updatedAt = o.getLong("updatedAt"),
)

private fun WaterEntry.toJson() = JSONObject()
    .put("id", id).put("timestamp", timestamp).put("amountMl", amountMl).put("drinkType", drinkType)

private fun waterEntryFromJson(o: JSONObject) = WaterEntry(
    id = o.getLong("id"), timestamp = o.getLong("timestamp"),
    amountMl = o.getInt("amountMl"), drinkType = o.optString("drinkType", "WATER"),
)

private fun TaskEntity.toJson() = JSONObject()
    .put("id", id).put("title", title).put("notes", notes ?: JSONObject.NULL)
    .put("priority", priority).put("dueAt", dueAt ?: JSONObject.NULL).put("category", category)
    .put("completed", completed).put("completedAt", completedAt ?: JSONObject.NULL)
    .put("createdAt", createdAt).put("recurrence", recurrence).put("sortOrder", sortOrder)

private fun taskFromJson(o: JSONObject) = TaskEntity(
    id = o.getLong("id"), title = o.getString("title"),
    notes = if (o.isNull("notes")) null else o.getString("notes"),
    priority = o.optInt("priority", 1),
    dueAt = if (o.isNull("dueAt")) null else o.getLong("dueAt"),
    category = o.optString("category", "personal"),
    completed = o.optBoolean("completed", false),
    completedAt = if (o.isNull("completedAt")) null else o.getLong("completedAt"),
    createdAt = o.getLong("createdAt"),
    recurrence = o.optString("recurrence", "NONE"),
    sortOrder = o.optInt("sortOrder", 0),
)

private fun SubtaskEntity.toJson() = JSONObject()
    .put("id", id).put("taskId", taskId).put("title", title).put("done", done).put("position", position)

private fun subtaskFromJson(o: JSONObject) = SubtaskEntity(
    id = o.getLong("id"), taskId = o.getLong("taskId"), title = o.getString("title"),
    done = o.optBoolean("done", false), position = o.optInt("position", 0),
)

private fun JournalEntry.toJson() = JSONObject()
    .put("id", id).put("createdAt", createdAt).put("title", title ?: JSONObject.NULL)
    .put("text", text).put("mood", mood ?: JSONObject.NULL).put("tags", tags).put("kind", kind)

/** Text stays exactly as stored (encrypted). */
private fun journalEntryFromJson(o: JSONObject) = JournalEntry(
    id = o.getLong("id"), createdAt = o.getLong("createdAt"),
    title = if (o.isNull("title")) null else o.getString("title"),
    text = o.getString("text"),
    mood = if (o.isNull("mood")) null else o.getInt("mood"),
    tags = o.optString("tags", ""), kind = o.optString("kind", JournalEntry.KIND_JOURNAL),
)

private fun WorkoutSession.toJson() = JSONObject()
    .put("id", id).put("date", date).put("name", name).put("durationMin", durationMin)
    .put("totalSets", totalSets).put("exerciseSummary", exerciseSummary)
    .put("notes", notes ?: JSONObject.NULL).put("createdAt", createdAt)

private fun workoutFromJson(o: JSONObject) = WorkoutSession(
    id = o.getLong("id"), date = o.getString("date"), name = o.getString("name"),
    durationMin = o.getInt("durationMin"), totalSets = o.getInt("totalSets"),
    exerciseSummary = o.getString("exerciseSummary"),
    notes = if (o.isNull("notes")) null else o.getString("notes"),
    createdAt = o.getLong("createdAt"),
)

private fun PracticeSession.toJson() = JSONObject()
    .put("id", id).put("timestamp", timestamp).put("type", type)
    .put("technique", technique).put("durationSec", durationSec)

private fun practiceFromJson(o: JSONObject) = PracticeSession(
    id = o.getLong("id"), timestamp = o.getLong("timestamp"), type = o.getString("type"),
    technique = o.getString("technique"), durationSec = o.getInt("durationSec"),
)

private fun MealEntry.toJson() = JSONObject()
    .put("id", id).put("timestamp", timestamp).put("mealType", mealType)
    .put("description", description).put("calories", calories ?: JSONObject.NULL)
    .put("proteinG", proteinG ?: JSONObject.NULL)

private fun mealEntryFromJson(o: JSONObject) = MealEntry(
    id = o.getLong("id"), timestamp = o.getLong("timestamp"), mealType = o.getString("mealType"),
    description = o.getString("description"),
    calories = if (o.isNull("calories")) null else o.getInt("calories"),
    proteinG = if (o.isNull("proteinG")) null else o.getInt("proteinG"),
)

private fun AudioTrack.toJson() = JSONObject()
    .put("id", id).put("title", title).put("uri", uri)
    .put("isFavorite", isFavorite).put("addedAt", addedAt)

private fun audioTrackFromJson(o: JSONObject) = AudioTrack(
    id = o.getLong("id"), title = o.getString("title"), uri = o.getString("uri"),
    isFavorite = o.optBoolean("isFavorite", false), addedAt = o.getLong("addedAt"),
)

private fun MusicCategory.toJson() = JSONObject()
    .put("id", id).put("name", name).put("builtin", builtin).put("sortOrder", sortOrder)

private fun musicCategoryFromJson(o: JSONObject) = MusicCategory(
    id = o.getLong("id"), name = o.getString("name"),
    builtin = o.optBoolean("builtin", false), sortOrder = o.optInt("sortOrder", 0),
)

private fun TrackCategoryCrossRef.toJson() = JSONObject()
    .put("trackId", trackId).put("categoryId", categoryId)

private fun trackCategoryFromJson(o: JSONObject) = TrackCategoryCrossRef(
    trackId = o.getLong("trackId"), categoryId = o.getLong("categoryId"),
)

private fun Playlist.toJson() = JSONObject().put("id", id).put("name", name).put("createdAt", createdAt)

private fun playlistFromJson(o: JSONObject) = Playlist(
    id = o.getLong("id"), name = o.getString("name"), createdAt = o.getLong("createdAt"),
)

private fun PlaylistTrackCrossRef.toJson() = JSONObject()
    .put("playlistId", playlistId).put("trackId", trackId).put("position", position)

private fun playlistTrackFromJson(o: JSONObject) = PlaylistTrackCrossRef(
    playlistId = o.getLong("playlistId"), trackId = o.getLong("trackId"),
    position = o.optInt("position", 0),
)

private fun AlarmEntity.toJson() = JSONObject()
    .put("id", id).put("label", label).put("hour", hour).put("minute", minute)
    .put("daysMask", daysMask).put("enabled", enabled).put("vibrate", vibrate)
    .put("challenge", challenge).put("challengeLevel", challengeLevel)
    .put("snoozeMinutes", snoozeMinutes).put("ringMinutes", ringMinutes)
    .put("gradualVolume", gradualVolume).put("createdAt", createdAt)

private fun alarmFromJson(o: JSONObject) = AlarmEntity(
    id = o.getLong("id"), label = o.getString("label"), hour = o.getInt("hour"),
    minute = o.getInt("minute"), daysMask = o.getInt("daysMask"),
    enabled = o.optBoolean("enabled", true), vibrate = o.optBoolean("vibrate", true),
    challenge = o.optString("challenge", "NONE"), challengeLevel = o.optInt("challengeLevel", 1),
    snoozeMinutes = o.optInt("snoozeMinutes", 9), ringMinutes = o.optInt("ringMinutes", 15),
    gradualVolume = o.optBoolean("gradualVolume", true), createdAt = o.getLong("createdAt"),
)

private fun ReminderEntity.toJson() = JSONObject()
    .put("id", id).put("label", label).put("category", category).put("minuteOfDay", minuteOfDay)
    .put("daysMask", daysMask).put("enabled", enabled).put("vibrate", vibrate)
    .put("snoozeMinutes", snoozeMinutes).put("createdAt", createdAt)

private fun reminderFromJson(o: JSONObject) = ReminderEntity(
    id = o.getLong("id"), label = o.getString("label"), category = o.optString("category", "Custom"),
    minuteOfDay = o.getInt("minuteOfDay"), daysMask = o.getInt("daysMask"),
    enabled = o.optBoolean("enabled", true), vibrate = o.optBoolean("vibrate", true),
    snoozeMinutes = o.optInt("snoozeMinutes", 5), createdAt = o.getLong("createdAt"),
)

private fun FocusSessionEntity.toJson() = JSONObject()
    .put("id", id).put("startedAt", startedAt).put("plannedMin", plannedMin)
    .put("actualMin", actualMin).put("taskId", taskId ?: JSONObject.NULL).put("completed", completed)

private fun focusFromJson(o: JSONObject) = FocusSessionEntity(
    id = o.getLong("id"), startedAt = o.getLong("startedAt"), plannedMin = o.getInt("plannedMin"),
    actualMin = o.getInt("actualMin"),
    taskId = if (o.isNull("taskId")) null else o.getLong("taskId"),
    completed = o.optBoolean("completed", false),
)

private fun DailyMetricEntity.toJson() = JSONObject()
    .put("date", date).put("weightKg", weightKg ?: JSONObject.NULL)
    .put("sleepMinutes", sleepMinutes ?: JSONObject.NULL).put("steps", steps)
    .put("mood", mood ?: JSONObject.NULL).put("note", note ?: JSONObject.NULL)
    .put("updatedAt", updatedAt)

private fun dailyMetricFromJson(o: JSONObject) = DailyMetricEntity(
    date = o.getString("date"),
    weightKg = if (o.isNull("weightKg")) null else o.getDouble("weightKg").toFloat(),
    sleepMinutes = if (o.isNull("sleepMinutes")) null else o.getInt("sleepMinutes"),
    steps = o.optInt("steps", 0),
    mood = if (o.isNull("mood")) null else o.getInt("mood"),
    note = if (o.isNull("note")) null else o.getString("note"),
    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
)

private fun JapaSessionEntity.toJson() = JSONObject()
    .put("id", id).put("timestamp", timestamp).put("mantra", mantra)
    .put("count", count).put("durationSec", durationSec)

private fun japaFromJson(o: JSONObject) = JapaSessionEntity(
    id = 0,
    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
    mantra = o.optString("mantra", "Om Namah Shivaya"),
    count = o.optInt("count", 0),
    durationSec = o.optInt("durationSec", 0),
)

private fun RoutineLogEntity.toJson() = JSONObject()
    .put("date", date).put("routineId", routineId).put("completedAt", completedAt)

private fun routineLogFromJson(o: JSONObject) = RoutineLogEntity(
    date = o.getString("date"),
    routineId = o.getString("routineId"),
    completedAt = o.optLong("completedAt", System.currentTimeMillis()),
)
