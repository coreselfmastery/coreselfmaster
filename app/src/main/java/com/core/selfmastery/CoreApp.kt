package com.core.selfmastery

import android.app.Application
import com.core.selfmastery.core.nudge.ChronoNudgeWorker
import com.core.selfmastery.core.nudge.TimeAwareNudges
import com.core.selfmastery.core.nudge.currentBatteryState
import com.core.selfmastery.di.AppContainer

class CoreApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // v1.1 — time-aware automation: chrono nudges + app-limit enforcement.
        runCatching { ChronoNudgeWorker.schedule(this) }

        // v1.1 — charging announcements (opt-in via Settings; registers
        // quietly either way so a settings flip needs no restart).
        runCatching { TimeAwareNudges.registerChargingMonitor(this) }
        runCatching {
            val (level, charging) = currentBatteryState(this)
            TimeAwareNudges.maybeAnnounceFull(this, level, charging)
        }
    }
}
