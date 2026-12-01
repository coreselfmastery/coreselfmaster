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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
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

    /** v1.0 app lock: cleared when the owner unlocks with biometric/PIN this session. */
    private val appLockUnlocked = mutableStateOf(false)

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
            LaunchedEffect(current.voiceEnabled, current.voicePreset, current.voiceLanguage) {
                voice.configure(
                    enabled = current.voiceEnabled,
                    preset = com.core.selfmastery.core.voice.VoicePreset.fromName(current.voicePreset),
                    languageTag = current.voiceLanguage,
                )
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
                        } else if (!appLockUnlocked.value && current.appLockEnabled) {
                            AppLockGate(onUnlocked = { appLockUnlocked.value = true })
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

    override fun onStop() {
        super.onStop()
        // App lock re-arms whenever the app leaves the foreground, so someone
        // picking the phone up later always faces the gate again.
        appLockUnlocked.value = false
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

    /**
     * v1.0 app lock: biometric (fingerprint/face) with device-credential
     * fallback (PIN/pattern/password). The unlock flag resets whenever the
     * task stops being visible, so the gate always re-arms.
     */
    @Composable
    private fun AppLockGate(onUnlocked: () -> Unit) {
        val context = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                Text(
                    "CORE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Locked",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                androidx.compose.material3.Button(
                    onClick = {
                        val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                        val prompt = androidx.biometric.BiometricPrompt(
                            this@MainActivity,
                            executor,
                            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(
                                    result: androidx.biometric.BiometricPrompt.AuthenticationResult,
                                ) {
                                    onUnlocked()
                                }
                            },
                        )
                        val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock CORE")
                            .setSubtitle("Your data stays private to this phone")
                            .setAllowedAuthenticators(
                                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                            )
                            .build()
                        prompt.authenticate(info)
                    },
                    modifier = Modifier.padding(top = 24.dp),
                ) {
                    Text("Unlock")
                }
            }
        }
    }
}
