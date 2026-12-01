package com.core.selfmastery.feature.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.data.PlaceRepository
import com.core.selfmastery.core.database.entity.PlaceVisitEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.IconBadge
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.VM
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * MAP & WORLD — the owner's own atlas: an open-source map (osmdroid, OSM
 * tiles), a private place log kept on the device, a "home" anchor with live
 * distance, and a world clock strip so the time-aware assistant can reason
 * about the whole planet's "now".
 *
 * Privacy: location is read ONLY while this screen is open, and every saved
 * place stays in the app's private database — never synced anywhere unless
 * the owner turns cloud sync on.
 */
class MapViewModel(private val repo: PlaceRepository) : ViewModel() {

    private val _places = MutableStateFlow<List<PlaceVisitEntity>>(emptyList())
    val places: StateFlow<List<PlaceVisitEntity>> = _places

    private val _home = MutableStateFlow<PlaceVisitEntity?>(null)
    val home: StateFlow<PlaceVisitEntity?> = _home

    init {
        viewModelScope.launch {
            repo.observeRecent().collect { _places.value = it }
        }
        viewModelScope.launch {
            _home.value = repo.home()
        }
    }

    fun savePlace(label: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            repo.save(label, lat, lon)
        }
    }

    fun setHome(label: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            repo.setHome(label, lat, lon)
            _home.value = repo.home()
        }
    }

    fun delete(placeId: Long) {
        viewModelScope.launch { repo.delete(placeId) }
    }

    companion object {
        val Factory = VM.factory { c -> MapViewModel(c.placeRepository) }
    }
}

private val WORLD_CLOCKS = listOf(
    "Dhaka" to "Asia/Dhaka",
    "New York" to "America/New_York",
    "London" to "Europe/London",
    "Dubai" to "Asia/Dubai",
    "Tokyo" to "Asia/Tokyo",
    "Sydney" to "Australia/Sydney",
)

@Composable
fun MapScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: MapViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = MapViewModel.Factory)
    val places by vm.places.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var currentLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var newPlaceLabel by remember { mutableStateOf("") }
    var mapCenterSet by remember { mutableStateOf(false) }
    var initialCenter by remember { mutableStateOf<GeoPoint?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasLocationPermission = grants.values.any { it }
    }

    if (!hasLocationPermission) {
        LaunchedEffect(Unit) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Live location while the screen is open — nothing runs in the background.
    DisposableEffect(hasLocationPermission) {
        var listener: LocationListener? = null
        if (hasLocationPermission) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            listener = LocationListener { loc: Location ->
                currentLocation = GeoPoint(loc.latitude, loc.longitude)
            }
            runCatching {
                lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                    currentLocation = GeoPoint(it.latitude, it.longitude)
                }
                lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 10_000L, 25f, listener)
                runCatching {
                    lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)?.let {
                        if (currentLocation == null) currentLocation = GeoPoint(it.latitude, it.longitude)
                    }
                }
            }
        }
        onDispose {
            runCatching {
                if (listener != null) {
                    (context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)
                        ?.removeUpdates(listener)
                }
            }
        }
    }

    // osmdroid: keep its cache inside the app's private storage.
    LaunchedEffect(Unit) {
        runCatching {
            Configuration.getInstance().apply {
                osmdroidBasePath = context.filesDir.resolve("osmdroid")
                osmdroidTileCache = context.cacheDir.resolve("osmdroid_tiles")
                userAgentValue = context.packageName
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = "CORE • MAP",
                title = "Map & world",
                subtitle = "Browse the planet, anchor home, keep your own place log — all private.",
                onBack = onBack,
            )
        }

        item {
            CoreCard(Modifier.padding(top = 8.dp)) {
                // The world clock strip — CORE's global time awareness.
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WORLD_CLOCKS.size) { index ->
                        val (city, zone) = WORLD_CLOCKS[index]
                        val now = runCatching {
                            LocalDateTime.now(ZoneId.of(zone))
                        }.getOrNull()
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Column(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(city, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    now?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (city == "Dhaka") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(340.dp),
            ) {
                AndroidView(
                    factory = { ctx ->
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(9.5)
                            initialCenter = currentLocation
                                ?: home?.let { GeoPoint(it.latitude, it.longitude) }
                                ?: GeoPoint(23.8103, 90.4125)
                            controller.setCenter(initialCenter)
                        }
                    },
                    update = { map ->
                        if (!mapCenterSet) {
                            mapCenterSet = true
                        }
                        // Rebuild markers when data changes.
                        map.overlays.removeAll { it is Marker }
                        home?.let {
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(it.latitude, it.longitude)
                                    title = "Home — ${it.label}"
                                },
                            )
                        }
                        places.filter { !it.isHome }.forEach { p ->
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(p.latitude, p.longitude)
                                    title = p.label
                                },
                            )
                        }
                        currentLocation?.let {
                            map.overlays.add(
                                Marker(map).apply {
                                    position = it
                                    title = "You"
                                },
                            )
                        }
                        map.invalidate()
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        item {
            CoreCard(Modifier.padding(top = 12.dp)) {
                Text("Save a place", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = newPlaceLabel,
                    onValueChange = { newPlaceLabel = it.take(40) },
                    label = { Text("Name (gym, market, quiet spot…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val gp = currentLocation ?: return@Button
                            val label = newPlaceLabel.trim().ifBlank { "Place" }
                            vm.savePlace(label, gp.latitude, gp.longitude)
                            newPlaceLabel = ""
                        },
                        enabled = currentLocation != null,
                    ) {
                        Icon(Icons.Filled.Place, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save current spot")
                    }
                    OutlinedButton(
                        onClick = {
                            val gp = currentLocation ?: return@OutlinedButton
                            val label = newPlaceLabel.trim().ifBlank { "Home" }
                            vm.setHome(label, gp.latitude, gp.longitude)
                            newPlaceLabel = ""
                        },
                        enabled = currentLocation != null,
                    ) {
                        Icon(Icons.Filled.Home, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Set as home")
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(Uri.fromParts("package", context.packageName, null)),
                                )
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.MyLocation, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasLocationPermission) "Location on" else "Allow location")
                    }
                }
                if (currentLocation != null) {
                    Text(
                        "GPS: %.4f, %.4f".format(currentLocation!!.latitude, currentLocation!!.longitude),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                home?.let {
                    val gp = currentLocation
                    if (gp != null) {
                        Text(
                            "Distance from home: ${haversineKm(gp.latitude, gp.longitude, it.latitude, it.longitude)} km",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        if (!hasLocationPermission) {
            item {
                CoreCard(Modifier.padding(top = 10.dp)) {
                    Icon(Icons.Outlined.Explore, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Location is off",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "CORE reads the GPS only while this screen is open and never in the background. " +
                            "Allow location once to anchor home, log places and see live distances.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Text(
                "Your places (${places.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
            )
        }
        items(places.size) { index ->
            val p = places[index]
            CoreCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        if (p.isHome) Icons.Filled.Home else Icons.Filled.Place,
                        size = 36.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (p.isHome) "Home — ${p.label}" else p.label,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            "%.4f, %.4f  •  %s".format(
                                p.latitude,
                                p.longitude,
                                java.time.Instant.ofEpochMilli(p.timestamp)
                                    .atZone(ZoneId.systemDefault()).toLocalDate().toString(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { vm.delete(p.id) }) { Text("Remove") }
                }
            }
        }
    }
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): String {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    val km = 2 * r * atan2(sqrt(a), sqrt(1 - a))
    return if (km < 1) "%.0f m".format(km * 1000) else "%.1f".format(km)
}
