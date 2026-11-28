package com.core.selfmastery.feature.life

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.navigation.Destinations

/**
 * One place to see and grant every permission the life tracker can use.
 * Nothing is requested silently; each row explains what it buys and what it
 * never does (no microphone, no contacts, no internet).
 */
@Composable
fun PermissionsScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { refresh++ }

    val cameraGranted = refresh.let {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }
    val activityGranted = refresh.let {
        Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION,
        ) == PackageManager.PERMISSION_GRANTED
    }
    val notificationGranted = refresh.let { container.notificationHelper.canPostNotifications() }
    val exactGranted = refresh.let { container.alarmScheduler.canScheduleExact }
    val usageGranted = refresh.let { container.appUsageRepository.hasAccess() }
    val fullScreenGranted = refresh.let { container.notificationHelper.canUseFullScreen() }
    val stepSensor = refresh.let { container.stepTracker.state.value.available }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "LIFE • PERMISSIONS",
                title = "Permission center",
                subtitle = "You decide what this phone is allowed to see.",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
        }

        item {
            CoreCard {
                Text(
                    "CORE has no INTERNET permission. Nothing on this screen sends data anywhere. " +
                        "Every permission below only lets the app read or write on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionHeader("Notifications") }
        item {
            PermissionCard(
                title = "Notifications",
                granted = notificationGranted,
                why = "Breathing, water, meal and progress-photo reminders.",
                action = "Allow notifications",
                onAction = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        runtimeLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    } else {
                        openAppNotificationSettings(context)
                    }
                },
            )
        }
        item {
            PermissionCard(
                title = "Exact alarms",
                granted = exactGranted,
                why = "The five-minute breathing and meal reminders fire on time instead of drifting.",
                action = "Allow exact alarms",
                onAction = {
                    if (Build.VERSION.SDK_INT >= 31) {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }
                    }
                },
                enabled = Build.VERSION.SDK_INT >= 31,
            )
        }
        item {
            PermissionCard(
                title = "Full-screen wake alarm",
                granted = fullScreenGranted,
                why = "Lets the alarm screen appear over the lock screen on Android 14 and newer.",
                action = "Allow full-screen alarms",
                onAction = {
                    if (Build.VERSION.SDK_INT >= 34) {
                        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                            .setData(Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }
                    }
                },
                enabled = Build.VERSION.SDK_INT >= 34,
            )
        }

        item { SectionHeader("Camera & activity") }
        item {
            PermissionCard(
                title = "Camera",
                granted = cameraGranted,
                why = "Morning weight photos and after-workout photos. Images are copied into app-private storage.",
                action = "Allow camera",
                onAction = {
                    runtimeLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                },
            )
        }
        item {
            PermissionCard(
                title = "Step counter",
                granted = activityGranted && stepSensor,
                why = "Reads the phone's hardware step counter so the Life page can show today's movement. " +
                    "The app never records location.",
                action = if (activityGranted) "Sensor unavailable" else "Allow activity",
                onAction = {
                    if (Build.VERSION.SDK_INT >= 29) {
                        runtimeLauncher.launch(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION))
                    }
                },
                enabled = Build.VERSION.SDK_INT >= 29 && !activityGranted && stepSensor,
            )
        }
        item {
            PermissionCard(
                title = "Usage access",
                granted = usageGranted,
                why = "Shows how many minutes each app was in the foreground today and over seven days. " +
                    "No content, screenshots or keystrokes are read.",
                action = "Open usage access",
                onAction = {
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                    runCatching { context.startActivity(intent) }
                },
            )
        }

        item { SectionHeader("Gallery import") }
        item {
            CoreCard {
                Text(
                    "Gallery import uses Android's system photo picker. CORE receives only the one " +
                        "image you choose, then copies it into its own storage. No broad photo-library " +
                        "permission is requested.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                Button(
                    onClick = {
                        runtimeLauncher.launch(
                            arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.ACTIVITY_RECOGNITION,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Ask all runtime permissions") }
                TextButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + context.packageName),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("App settings") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    granted: Boolean,
    why: String,
    action: String,
    onAction: () -> Unit,
    enabled: Boolean = true,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (granted) "Granted" else "Not granted",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    why,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (!granted) {
                TextButton(onClick = onAction, enabled = enabled) { Text(action) }
            }
        }
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(intent) }
}
