package com.core.selfmastery

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.design.theme.CoreTheme
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.core.widget.WidgetUpdater
import com.core.selfmastery.feature.onboarding.OnboardingScreen
import com.core.selfmastery.navigation.CsmApp

class MainActivity : FragmentActivity() {

    companion object {
        /**
         * Extra that home-screen widgets attach when they open the app:
         * the in-app route to navigate to (e.g. Destinations.ALARMS).
         */
        const val EXTRA_ROUTE = "route"
    }

    /** Route requested by a widget launch; consumed by CsmApp once navigated. */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = intent?.getStringExtra(EXTRA_ROUTE)

        setContent {
            val app = application as CoreApp
            val settings by app.container.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = null)

            val current = settings
            if (current == null) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize(),
                ) {}
                return@setContent
            }

            val darkTheme = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            // Keep status/navigation bar icons readable when the owner forces a
            // theme that differs from the system setting.
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
                com.core.selfmastery.core.util.TimeUtils.use24Hour = !current.use12HourFormat
            }

            val voice = app.container.coreVoice
            LaunchedEffect(current.voiceEnabled, current.voiceRate, current.voicePitch) {
                voice.configure(current.voiceEnabled, current.voiceRate, current.voicePitch)
            }
            LaunchedEffect(current.soundEffectsEnabled, current.breatheSoundEnabled) {
                app.container.sfx.enabled = current.soundEffectsEnabled
                app.container.breathCue.enabled = current.breatheSoundEnabled
            }

            CompositionLocalProvider(LocalCoreVoice provides voice) {
                CoreTheme(
                    darkTheme = darkTheme,
                    accentColorHex = current.accentHex,
                    reducedMotion = current.reduceMotion,
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        if (!current.onboardingComplete) {
                            OnboardingScreen(
                                initialName = current.displayName,
                                initialPledge = current.pledgeText,
                                initialTheme = current.themeMode,
                                initialReduceMotion = current.reduceMotion,
                            )
                        } else {
                            NotificationPermissionGate()
                            CsmApp(
                                pendingRoute = pendingRoute.value,
                                onRouteConsumed = { pendingRoute.value = null },
                            )
                        }
                    }
                }
            }

            // Self-healing: re-arm all reminders whenever settings settle.
            // Idempotent and cheap — guarantees recovery after force-stop or update.
            LaunchedEffect(current) {
                com.core.selfmastery.core.alarm.AlarmScheduler.rescheduleAll(
                    this@MainActivity,
                    current,
                )
            }

            // Widgets show live data: refresh every time the app comes to the
            // foreground, and keep the low-frequency safety-net worker armed.
            LaunchedEffect(Unit) {
                WidgetUpdater.schedulePeriodicRefresh(this@MainActivity)
                runCatching { WidgetUpdater.refreshAll(this@MainActivity) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Widget tap while the app is already open (launchMode = singleTop).
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    /**
     * Asks once for POST_NOTIFICATIONS on Android 13+; reminders stay muted if declined.
     */
    @Composable
    private fun NotificationPermissionGate() {
        var askedBefore by remember { mutableStateOf(false) }
        var showRationale by remember { mutableStateOf(false) }

        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            askedBefore = true
            if (!granted) showRationale = true
        }

        LaunchedEffect(Unit) {
            val helper = (application as CoreApp).container.notificationHelper
            if (!helper.canPostNotifications() && !askedBefore) {
                if (Build.VERSION.SDK_INT >= 33) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        if (showRationale) {
            AlertDialog(
                onDismissRequest = { showRationale = false },
                title = { Text("Notifications are off") },
                text = {
                    Text(
                        "Hydration, wind-down and discipline reminders need notification permission. " +
                            "You can enable them later from system settings."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showRationale = false }) { Text("Got it") }
                },
            )
        }
    }
}
