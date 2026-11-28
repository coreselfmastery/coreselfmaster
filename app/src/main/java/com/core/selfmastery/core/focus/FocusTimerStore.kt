package com.core.selfmastery.core.focus

import android.content.Context

/**
 * A tiny persisted snapshot of the running focus block. The timer belongs to the
 * owner, not to a Composable, so it must survive process death and app restarts.
 *
 * SharedPreferences is intentional here: one small record, synchronous reads on
 * the main thread, and no database migration. Room is still the history store.
 */
data class FocusSnapshot(
    val startedAt: Long,
    val endsAt: Long,
    val plannedMin: Int,
    val onBreak: Boolean,
    val taskId: Long? = null,
)

class FocusTimerStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("focus_timer", Context.MODE_PRIVATE)
    private val lock = Any()

    fun snapshot(): FocusSnapshot? = synchronized(lock) { read() }

    fun start(startedAt: Long, endsAt: Long, plannedMin: Int, onBreak: Boolean, taskId: Long?) {
        synchronized(lock) {
            prefs.edit()
                .putBoolean(KEY_RUNNING, true)
                .putLong(KEY_STARTED_AT, startedAt)
                .putLong(KEY_ENDS_AT, endsAt)
                .putInt(KEY_PLANNED_MIN, plannedMin.coerceIn(1, 180))
                .putBoolean(KEY_ON_BREAK, onBreak)
                .putLong(KEY_TASK_ID, taskId ?: NO_TASK)
                .apply()
        }
    }

    /** The view-model knows the block ended; do not wait for wall-clock drift. */
    fun finish(): FocusSnapshot? = synchronized(lock) {
        val current = read() ?: return null
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
        current
    }

    /** The receiver only claims a block that is actually past its end time. */
    fun takeFinished(now: Long = System.currentTimeMillis()): FocusSnapshot? = synchronized(lock) {
        val current = read() ?: return null
        if (current.endsAt > now) return null
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
        current
    }

    fun stop() {
        synchronized(lock) {
            prefs.edit().putBoolean(KEY_RUNNING, false).apply()
        }
    }

    private fun read(): FocusSnapshot? {
        if (!prefs.getBoolean(KEY_RUNNING, false)) return null
        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        val endsAt = prefs.getLong(KEY_ENDS_AT, 0L)
        val planned = prefs.getInt(KEY_PLANNED_MIN, 25)
        if (startedAt <= 0L || endsAt <= startedAt) return null
        return FocusSnapshot(
            startedAt = startedAt,
            endsAt = endsAt,
            plannedMin = planned,
            onBreak = prefs.getBoolean(KEY_ON_BREAK, false),
            taskId = prefs.getLong(KEY_TASK_ID, NO_TASK).takeIf { it > 0L },
        )
    }

    private companion object {
        const val KEY_RUNNING = "running"
        const val KEY_STARTED_AT = "started_at"
        const val KEY_ENDS_AT = "ends_at"
        const val KEY_PLANNED_MIN = "planned_min"
        const val KEY_ON_BREAK = "on_break"
        const val KEY_TASK_ID = "task_id"
        const val NO_TASK = -1L
    }
}
