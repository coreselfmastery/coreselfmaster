package com.core.selfmastery.feature.tools

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.tools.CompassEngine
import com.core.selfmastery.core.tools.NetworkToolbox
import com.core.selfmastery.core.tools.TorchController
import com.core.selfmastery.core.tools.WifiSnapshot
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

class ToolsViewModel(private val container: AppContainer) : ViewModel() {

    val compass = CompassEngine(container.context)
    val torch = TorchController(container.context)
    val net = NetworkToolbox(container.context)

    val wifi = MutableStateFlow<WifiSnapshot?>(null)
    val scanning = MutableStateFlow(false)

    val notice = MutableStateFlow<String?>(null)

    fun refreshWifi() {
        if (scanning.value) return
        scanning.value = true
        viewModelScope.launch {
            wifi.value = runCatching { net.wifiSnapshot() }.getOrNull()
            scanning.value = false
        }
    }

    // --- network tool results ------------------------------------------
    val pingResult = MutableStateFlow<NetworkToolbox.PingResult?>(null)
    val scanResult = MutableStateFlow<NetworkToolbox.PortScanResult?>(null)
    val dnsResult = MutableStateFlow<NetworkToolbox.DnsResult?>(null)
    val toolBusy = MutableStateFlow(false)

    fun ping(host: String) = runTool { pingResult.value = net.ping(host) }
    fun scanPorts(host: String) = runTool { scanResult.value = net.scanPorts(host) }
    fun resolve(host: String) = runTool { dnsResult.value = net.resolve(host) }

    private fun runTool(block: suspend () -> Unit) {
        if (toolBusy.value) return
        toolBusy.value = true
        viewModelScope.launch {
            runCatching { block() }
            toolBusy.value = false
        }
    }

    // --- flashlight -----------------------------------------------------
    fun setTorch(mode: TorchController.Mode) {
        torch.set(mode, viewModelScope)
        notice.value = when (mode) {
            TorchController.Mode.OFF -> null
            TorchController.Mode.SOS -> "SOS pattern running — visible for miles at night"
            TorchController.Mode.MORSE -> "Blinking C-O-R-E in Morse"
            else -> "Flashlight: ${mode.label.lowercase()}"
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ToolsViewModel(container) as T
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun ToolsScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as com.core.selfmastery.CoreApp).container }
    val vm: ToolsViewModel = viewModel(factory = ToolsViewModel.Factory(container))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "TOOLBOX",
                title = "Real tools, no toys",
                subtitle = "Compass • flashlight • WiFi recon • network tools • recorder",
                onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
            )
        }

        item { SectionHeader("Compass") }
        item { CompassCard(vm) }

        item { SectionHeader("Flashlight") }
        item { FlashlightCard(vm) }

        item { SectionHeader("Who is on my WiFi") }
        item { WifiCard(vm) }

        item { SectionHeader("Network tools") }
        item { NetworkToolsCard(vm) }

        item { SectionHeader("CORE Shield — VPN ad-block") }
        item { ShieldCard() }

        item { SectionHeader("App limits (social-media control)") }
        item { AppLimitsCard(container) }

        item { SectionHeader("Screen recorder") }
        item { ScreenRecorderCard(onNavigate) }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------------------------------------------------------------------
// CORE Shield — the built-in VPN ad-blocker
// ---------------------------------------------------------------------------

@Composable
private fun ShieldCard() {
    val context = LocalContext.current
    var running by remember { mutableStateOf(com.core.selfmastery.core.net.CoreShieldVpnService.running.get()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var prepared by remember { mutableStateOf(com.core.selfmastery.core.net.CoreShieldVpnService.prepared(context)) }

    // Refresh the running flag while this screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            running = com.core.selfmastery.core.net.CoreShieldVpnService.running.get()
            kotlinx.coroutines.delay(1500)
        }
    }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            prepared = true
            com.core.selfmastery.core.net.CoreShieldVpnService.start(context)
            running = true
        } else {
            notice = "VPN consent declined — CORE Shield stays off."
        }
    }

    CoreCard {
        Icon(Icons.Outlined.Lan, null, tint = MaterialTheme.colorScheme.primary)
        Text("Blocks ads and trackers in EVERY app on this phone", style = MaterialTheme.typography.titleMedium)
        Text(
            "A real Android VPN that touches only DNS: ad/tracker domains answer " +
                "0.0.0.0 on-device, everything else goes straight to Quad9/Cloudflare. " +
                "No proxy, no logging, no tracking — and normal traffic speed is unchanged.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        notice?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (running) "Shield on" else "Shield off", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (running) "System-wide ad-block active" else "Off — traffic leaves as-is",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = running,
                onCheckedChange = { want ->
                    notice = null
                    if (want) {
                        if (prepared) {
                            com.core.selfmastery.core.net.CoreShieldVpnService.start(context)
                            running = true
                        } else {
                            runCatching {
                                android.net.VpnService.prepare(context)
                            }.getOrNull()?.let { consentLauncher.launch(it) }
                                ?: run {
                                    // Already prepared (returned null).
                                    prepared = true
                                    com.core.selfmastery.core.net.CoreShieldVpnService.start(context)
                                    running = true
                                }
                        }
                    } else {
                        com.core.selfmastery.core.net.CoreShieldVpnService.stop(context)
                        running = false
                    }
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// App limits — social-media control
// ---------------------------------------------------------------------------

@Composable
private fun AppLimitsCard(container: com.core.selfmastery.di.AppContainer) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var limits by remember { mutableStateOf<List<com.core.selfmastery.core.database.entity.AppLimitEntity>>(emptyList()) }
    var topApps by remember { mutableStateOf<List<com.core.selfmastery.core.life.AppUsageItem>>(emptyList()) }
    var usageAvailable by remember { mutableStateOf(false) }
    var pickApp by remember { mutableStateOf<com.core.selfmastery.core.life.AppUsageItem?>(null) }
    var minutes by remember { mutableStateOf("30") }

    LaunchedEffect(Unit) {
        scope.launch {
            container.appLimitRepository.observeAll().collect { limits = it }
        }
    }
    LaunchedEffect(Unit) {
        scope.launch {
            val summary = container.appUsageRepository.load()
            usageAvailable = summary.available
            topApps = summary.todayApps
        }
    }

    CoreCard {
        Icon(Icons.Outlined.Devices, null, tint = MaterialTheme.colorScheme.primary)
        Text("Own your screen time", style = MaterialTheme.typography.titleMedium)
        Text(
            "Pick the apps that eat your day (social media first), set a daily minute " +
                "budget, and CORE speaks up — once per app per day — when you cross it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        limits.forEach { limit ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(limit.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${limit.minutesPerDay} min/day budget",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = {
                    scope.launch { container.appLimitRepository.remove(limit.packageName) }
                }) { Text("Remove") }
            }
        }
        if (!usageAvailable) {
            Text(
                "Grant Usage Access (system setting) to pick apps — the toggle is in Life → Permissions.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (topApps.isNotEmpty()) {
            Text(
                "Most used today — tap to limit:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            topApps.take(5).forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${app.minutes} min today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { pickApp = app }) { Text("Limit") }
                }
            }
        }
    }

    pickApp?.let { app ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pickApp = null },
            title = { Text("Daily limit — ${app.label}") },
            text = {
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Minutes per day") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    val m = minutes.toIntOrNull() ?: 30
                    scope.launch {
                        container.appLimitRepository.set(app.packageName, app.label, m)
                    }
                    pickApp = null
                }) { Text("Set limit") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pickApp = null }) { Text("Cancel") }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Compass
// ---------------------------------------------------------------------------

@Composable
private fun CompassCard(vm: ToolsViewModel) {
    if (!vm.compass.hasCompass) {
        CoreCard {
            Icon(Icons.Outlined.CompassCalibration, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text("No magnetometer on this phone — the compass needs one.")
        }
        return
    }
    val reading by vm.compass.readings()
        .collectAsStateWithLifecycle(initialValue = com.core.selfmastery.core.tools.CompassReading(0f, 0f, 0f, 0))

    CoreCard {
        Box(
            Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(240.dp)) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = Color(0xFF1C2027), radius = r, style = Stroke(width = 3f))
                drawCircle(color = Color(0xFF2DD4BF), radius = r * 0.08f)

                // Tick marks every 30°, cardinal letters.
                for (deg in 0 until 360 step 30) {
                    val rad = Math.toRadians(deg.toDouble()).toFloat()
                    val inner = r * 0.86f
                    val outer = r * 0.98f
                    drawLine(
                        color = Color(0xFF3A4048),
                        start = Offset(center.x + inner * kotlin.math.sin(rad), center.y - inner * kotlin.math.cos(rad)),
                        end = Offset(center.x + outer * kotlin.math.sin(rad), center.y - outer * kotlin.math.cos(rad)),
                        strokeWidth = 4f,
                    )
                }

                // The needle: red toward north, teal the opposite way.
                val az = Math.toRadians(reading.azimuthDeg.toDouble()).toFloat()
                val needleLen = r * 0.82f
                drawLine(
                    color = Color(0xFFE8595E),
                    start = center,
                    end = Offset(center.x - needleLen * kotlin.math.sin(az), center.y + needleLen * kotlin.math.cos(az)),
                    strokeWidth = 7f,
                )
                drawLine(
                    color = Color(0xFF2DD4BF),
                    start = center,
                    end = Offset(center.x + needleLen * kotlin.math.sin(az), center.y - needleLen * kotlin.math.cos(az)),
                    strokeWidth = 7f,
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                "${reading.azimuthDeg.toInt()}° ${CompassEngine.headingLabel(reading.azimuthDeg)}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                CompassEngine.dipHint(reading.pitchDeg),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Flashlight
// ---------------------------------------------------------------------------

@Composable
private fun FlashlightCard(vm: ToolsViewModel) {
    val notice by vm.notice.collectAsStateWithLifecycle()

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FlashlightOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Flashlight", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (vm.torch.hasFlash) "Steady, strobe, pulse, SOS and Morse — no camera permission needed"
                    else "No flash unit found on this phone",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!vm.torch.hasFlash) return@CoreCard

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                TorchController.Mode.STEADY,
                TorchController.Mode.STROBE,
                TorchController.Mode.PULSE,
            ).forEach { mode ->
                PillChip(text = mode.label, selected = vm.torch.mode == mode, onClick = { vm.setTorch(mode) })
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PillChip(
                text = TorchController.Mode.SOS.label,
                selected = vm.torch.mode == TorchController.Mode.SOS,
                onClick = { vm.setTorch(TorchController.Mode.SOS) },
            )
            PillChip(
                text = "Morse",
                selected = vm.torch.mode == TorchController.Mode.MORSE,
                onClick = { vm.setTorch(TorchController.Mode.MORSE) },
            )
            PillChip(
                text = "Off",
                selected = vm.torch.mode == TorchController.Mode.OFF,
                onClick = { vm.setTorch(TorchController.Mode.OFF) },
            )
        }
        notice?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    // Torch off when leaving the screen — never drain the battery by accident.
    DisposableEffect(Unit) {
        onDispose { vm.setTorch(TorchController.Mode.OFF) }
    }
}

// ---------------------------------------------------------------------------
// WiFi monitor
// ---------------------------------------------------------------------------

@Composable
private fun WifiCard(vm: ToolsViewModel) {
    val wifi by vm.wifi.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshWifi() }

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Your network", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { vm.refreshWifi() }, enabled = !scanning) {
                Text(if (scanning) "Reading…" else "Refresh")
            }
        }

        val w = wifi
        if (w == null) {
            Text("Reading the phone's WiFi state…", style = MaterialTheme.typography.bodySmall)
            return@CoreCard
        }

        Text(
            buildString {
                append("SSID: ")
                append(if (w.ssid == "<unknown ssid>" || w.ssid.isBlank()) "hidden (Android privacy)" else w.ssid)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "IP ${w.ip ?: "—"} • gateway ${w.gateway ?: "—"} • ${w.linkSpeedMbps} Mbps • " +
                "${if (w.frequencyMHz > 5000) "5 GHz" else if (w.frequencyMHz > 0) "2.4 GHz" else "—"} • " +
                "signal ${"▮".repeat(w.signalLevel.coerceIn(0, 4))}${"▯".repeat(4 - w.signalLevel.coerceIn(0, 4))}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
        )

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Devices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${w.devices.size} device${if (w.devices.size == 1) "" else "s"} seen on this network (ARP cache)",
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Text(
            "Android only lets one app read this — it is the list of devices your phone has talked to. " +
                "Unknown MAC on your home network? Ask who it is before trusting it.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        w.devices.forEach { d ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .let { m ->
                            m.then(
                                Modifier
                                    .size(8.dp)
                            )
                        },
                ) {}
                Column(Modifier.weight(1f)) {
                    Text(
                        d.ip + "  " + d.mac,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        d.vendorHint + if (d.flag == "0x2") " • reachable" else " • cached",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Network tools
// ---------------------------------------------------------------------------

@Composable
private fun NetworkToolsCard(vm: ToolsViewModel) {
    var host by rememberSaveable { mutableStateOf("") }
    val busy by vm.toolBusy.collectAsStateWithLifecycle()
    val ping by vm.pingResult.collectAsStateWithLifecycle()
    val scan by vm.scanResult.collectAsStateWithLifecycle()
    val dns by vm.dnsResult.collectAsStateWithLifecycle()

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text("Diagnostics", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Ping, DNS and a small port scan — for hosts and networks you own",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text("Host or IP (e.g. 192.168.0.1)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PillChip(text = "Ping", selected = false, onClick = { if (!busy) vm.ping(host) })
            PillChip(text = "DNS", selected = false, onClick = { if (!busy) vm.resolve(host) })
            PillChip(text = "Port scan", selected = false, onClick = { if (!busy) vm.scanPorts(host) })
        }

        ping?.let { p ->
            Text(
                (if (p.ok) "✓ " else "✗ ") + p.host + (p.timeMs?.let { " — ${it} ms" } ?: " — no reply"),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (p.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        dns?.let { d ->
            Text(
                if (d.addresses.isNotEmpty()) "✓ " + d.addresses.joinToString(", ") else "✗ ${d.error}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (d.addresses.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        scan?.let { s ->
            Text(
                if (s.openPorts.isEmpty()) {
                    "0 open ports of ${s.scannedPorts.size} checked"
                } else {
                    "OPEN: " + s.openPorts.joinToString(", ") { "$it (${vm.net.portName(it)})" }
                },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (s.openPorts.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            "House rule: scan only what you own. Open ports on your router (22, 3389, 8080) are the first " +
                "thing an attacker checks — close them if you do not need them.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Screen recorder
// ---------------------------------------------------------------------------

@Composable
private fun ScreenRecorderCard(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    var recording by rememberSaveable { mutableStateOf(false) }
    var withMic by rememberSaveable { mutableStateOf(false) }

    fun startRecording(data: Intent, code: Int) {
        val intent = Intent(context, com.core.selfmastery.core.tools.ScreenRecordService::class.java).apply {
            putExtra(com.core.selfmastery.core.tools.ScreenRecordService.EXTRA_RESULT_CODE, code)
            putExtra(com.core.selfmastery.core.tools.ScreenRecordService.EXTRA_RESULT_DATA, data)
            putExtra(com.core.selfmastery.core.tools.ScreenRecordService.EXTRA_WITH_MIC, withMic)
        }
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
        recording = true
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            startRecording(data, result.resultCode)
        }
    }

    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Screen recorder", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        }
        Text(
            "Records to app-private storage — visible only to you, never uploaded. Use the mic option " +
                "to capture voice-overs while recording.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Microphone", Modifier.weight(1f))
            Switch(checked = withMic, onCheckedChange = { withMic = it }, enabled = !recording)
        }
        Button(
            onClick = {
                if (recording) {
                    context.startService(
                        Intent(context, com.core.selfmastery.core.tools.ScreenRecordService::class.java)
                            .setAction(com.core.selfmastery.core.tools.ScreenRecordService.ACTION_STOP),
                    )
                    recording = false
                } else {
                    val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    projectionLauncher.launch(manager.createScreenCaptureIntent())
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(if (recording) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (recording) "Stop recording" else "Start recording")
        }
        com.core.selfmastery.core.tools.ScreenRecordService.latestRecording(context)?.let { file ->
            Text(
                "Last: ${file.name} • ${file.length() / 1_000_000} MB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
