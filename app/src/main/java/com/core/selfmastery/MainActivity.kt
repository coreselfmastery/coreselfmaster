package com.core.selfmastery

import android.Manifest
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.core.selfmastery.core.data.ThemeMode
import com.core.selfmastery.core.design.theme.CoreTheme
import com.core.selfmastery.navigation.CsmApp

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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

            CoreTheme(darkTheme = darkTheme, accentColorHex = current.accentHex) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    NotificationPermissionGate()
                    CsmApp()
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
        }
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
