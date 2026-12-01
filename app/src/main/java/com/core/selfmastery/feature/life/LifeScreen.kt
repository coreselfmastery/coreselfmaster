package com.core.selfmastery.feature.life

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.database.entity.PhotoCategory
import com.core.selfmastery.core.database.entity.Routines
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.CoreHero
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ProgressRing
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.design.components.SectionHeader
import com.core.selfmastery.core.design.components.Sparkline
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.navigation.Destinations
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * One page for the whole day: hydration, breath, steps, food, body metrics,
 * routines, Japa, photos, screen time and a 30-day activity map. Every number
 * is measured from local data; nothing is copied from a cloud service.
 */
@Composable
fun LifeScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val vm: LifeViewModel = viewModel(factory = LifeViewModel.Factory)
    val ui by vm.state.collectAsStateWithLifecycle()
    val message by vm.uiMessage.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var weightText by rememberSaveable { mutableStateOf("") }
    var sleepText by rememberSaveable { mutableStateOf("") }
    var mood by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }

    LaunchedEffect(ui.todayMetric?.date) {
        val metric = ui.todayMetric ?: return@LaunchedEffect
        if (weightText.isBlank()) weightText = metric.weightKg?.let { "%.1f".format(it) } ?: ""
        if (sleepText.isBlank()) {
            sleepText = metric.sleepMinutes?.let { "%.1f".format(it / 60f) } ?: ""
        }
        if (mood == 0) mood = metric.mood ?: 0
    }

    LaunchedEffect(ui.steps.steps) {
        delay(2_500)
        vm.persistSteps(ui.steps.steps)
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.consumeMessage()
    }

    DisposableEffect(Unit) {
        container.stepTracker.start()
        vm.refreshUsage()
        onDispose { container.stepTracker.stop() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                ScreenHeader(
                    eyebrow = "LIFE",
                    title = "Your whole day",
                    subtitle = TimeUtils.formatFullDate(now.toLocalDate()),
                )
            }

            item {
                CoreHero {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                TimeUtils.greetingForNow(now),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "One page for body, breath and proof of work.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (ui.score >= 0.8f) "Strong rhythm. Keep the promise."
                                else "Small actions, repeated, become identity.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        ProgressRing(
                            progress = ui.score,
                            label = "${(ui.score * 100).toInt()}%",
                            subLabel = "today",
                            size = 104.dp,
                            stroke = 9.dp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickStat("Water", "${ui.waterTodayMl} ml", Modifier.weight(1f))
                        QuickStat("Steps", "${ui.steps.steps}", Modifier.weight(1f))
                        QuickStat("Breath", "${ui.breathingTodayMin} min", Modifier.weight(1f))
                    }
                }
            }

            item { SectionTitle("Log now", "Water, breath and movement count today.") }
            item {
                HydrationQuickCard(
                    ui = ui,
                    onAdd = { vm.addWater(it) },
                    onOpen = { onNavigate(Destinations.HYDRATION) },
                )
            }
            item {
                BreathingCard(
                    ui = ui,
                    onBreathe = { onNavigate(Destinations.breathing("box")) },
                    onVoice = { onNavigate(Destinations.SETTINGS) },
                )
            }
            item {
                StepsCard(
                    ui = ui,
                    onPermissions = { onNavigate(Destinations.PERMISSIONS) },
                    onRefresh = { container.stepTracker.start() },
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MealsCard(
                        count = ui.mealsToday.size,
                        onOpen = { onNavigate(Destinations.NUTRITION) },
                        modifier = Modifier.weight(1f),
                    )
                    PhotoQuickCard(
                        path = ui.photos.firstOrNull()?.filePath,
                        count = ui.photos.size,
                        onOpen = { onNavigate(Destinations.GALLERY) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item { SectionHeader("Morning body log") }
            item {
                BodyLogCard(
                    weight = weightText,
                    sleep = sleepText,
                    mood = mood,
                    latestWeight = ui.latestWeight,
                    metrics = ui.metrics,
                    onWeight = { weightText = it },
                    onSleep = { sleepText = it },
                    onMood = { mood = it },
                    onSave = {
                        vm.saveBody(weightText, sleepText, mood.takeIf { it > 0 })
                    },
                )
            }

            // v1.1: the body & hygiene quick-log the owner designed — pee/poop
            // (with the Bristol scale), immunity foods, hair wash and bath days.
            item {
                val bodyLogs by vm.bodyLogsToday.collectAsStateWithLifecycle()
                CoreCard {
                    Text("Body & hygiene log", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "One tap each. Pee, poop (with Bristol type), garlic, ginger, cloves, " +
                            "hair wash and bath — the streak engine turns these into daily patterns.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.PEE) },
                            label = { Text("Pee") },
                        )
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.POOP) },
                            label = { Text("Poop") },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.GARLIC) },
                            label = { Text("Garlic") },
                        )
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.GINGER) },
                            label = { Text("Ginger") },
                        )
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.CLOVE) },
                            label = { Text("Cloves") },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.HAIR_WASH) },
                            label = { Text("Hair wash") },
                        )
                        androidx.compose.material3.FilterChip(
                            selected = false,
                            onClick = { vm.logBody(com.core.selfmastery.core.database.entity.BodyLogKind.BATH) },
                            label = { Text("Bath") },
                        )
                    }
                    if (bodyLogs.isNotEmpty()) {
                        Text(
                            "Logged today: " + bodyLogs.joinToString { log ->
                                when (log.kind) {
                                    com.core.selfmastery.core.database.entity.BodyLogKind.PEE -> "pee"
                                    com.core.selfmastery.core.database.entity.BodyLogKind.POOP ->
                                        "poop" + (log.bristol?.let { " (type $it)" } ?: "")
                                    com.core.selfmastery.core.database.entity.BodyLogKind.GARLIC -> "garlic"
                                    com.core.selfmastery.core.database.entity.BodyLogKind.GINGER -> "ginger"
                                    com.core.selfmastery.core.database.entity.BodyLogKind.CLOVE -> "cloves"
                                    com.core.selfmastery.core.database.entity.BodyLogKind.HAIR_WASH -> "hair wash"
                                    com.core.selfmastery.core.database.entity.BodyLogKind.BATH -> "bath"
                                    else -> log.kind.lowercase()
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { SectionHeader("Daily tracker") }
            item {
                CoreCard {
                    Text("Last seven days", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Water, breathing minutes and screen time. Empty days are honest too.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
                    val labels = days.map {
                        it.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
                    }
                    MiniBarChart(
                        title = "Water",
                        values = ui.waterWeek.takeLast(7).map { it.totalMl },
                        labels = labels,
                        goal = ui.waterTargetMl,
                        unit = "ml",
                    )
                    Spacer(Modifier.height(14.dp))
                    MiniBarChart(
                        title = "Breathing",
                        values = ui.breathingByDay,
                        labels = labels,
                        goal = ui.breathingGoalMin,
                        unit = "min",
                    )
                    Spacer(Modifier.height(14.dp))
                    MiniBarChart(
                        title = "Screen time",
                        values = ui.usage.dailyMinutes,
                        labels = labels,
                        goal = 120,
                        unit = "min",
                    )
                }
            }
            item {
                CalendarHeatmapCard(days = ui.activityDays)
            }

            item { SectionHeader("Progress photos") }
            item {
                CoreCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Proof of work", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ui.photos.size} photos • ${ui.photosThisWeek} this week • latest " +
                                    (ui.latestWeight?.let { "%.1f kg".format(it) } ?: "no weight"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onNavigate(Destinations.GALLERY) }) {
                            Text("Open")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (ui.photos.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onNavigate(Destinations.GALLERY) },
                        ) {
                            Icon(
                                Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Take the first morning photo.")
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ui.photos.take(10), key = { it.id }) { photo ->
                                Box(
                                    Modifier
                                        .size(82.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onNavigate(Destinations.GALLERY) },
                                ) {
                                    LocalPhoto(
                                        photo.filePath,
                                        Modifier.fillMaxSize(),
                                        requestedSizePx = 256,
                                    )
                                    Text(
                                        PhotoCategory.label(photo.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .background(Color.Black.copy(alpha = 0.42f))
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Routine") }
            item {
                RoutineCard(
                    doneIds = ui.routinesToday,
                    onToggle = { id, done -> vm.toggleRoutine(id, done) },
                )
            }

            item { SectionHeader("Japa") }
            item {
                CoreCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${ui.japaToday} today", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ui.japaTotal} repetitions stored locally",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { vm.addJapa(108) }) { Text("+108") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onNavigate(Destinations.JAPA) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Open counter") }
                        OutlinedButton(
                            onClick = { vm.addJapa(27) },
                            modifier = Modifier.weight(1f),
                        ) { Text("+27") }
                    }
                }
            }

            item { SectionHeader("Where the time went") }
            item {
                ScreenTimeCard(
                    ui = ui,
                    onPermissions = { onNavigate(Destinations.PERMISSIONS) },
                    onRefresh = { vm.refreshUsage() },
                )
            }

            // v1.1: the life toolkit — vault, browser, toolbox, map, goals.
            item { SectionHeader("Toolkit") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolkitTile(
                        title = "Secure Vault",
                        subtitle = "AES-256, biometric lock",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Destinations.VAULT) },
                    )
                    ToolkitTile(
                        title = "Browser",
                        subtitle = "Tabs, split view, ad-block",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Destinations.BROWSER) },
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                    ToolkitTile(
                        title = "Toolbox",
                        subtitle = "Compass, torch, network, limits",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Destinations.TOOLS) },
                    )
                    ToolkitTile(
                        title = "Map & world",
                        subtitle = "Places, home, world clocks",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Destinations.MAP) },
                    )
                }
            }
            item {
                ToolkitTile(
                    title = "Goals & streaks",
                    subtitle = "Targets with the make-up-day rule: miss a 3-day chain and tomorrow is double or the streak resets.",
                    onClick = { onNavigate(Destinations.GOALS) },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            item {
                Text(
                    "All life data is stored in this app's private database. " +
                        "Photos stay in app-private storage. No network permission, no sync.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickStat(label: String, value: String, modifier: Modifier = Modifier) {
    CoreCard(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** v1.1 toolkit tile: one tap into vault / browser / toolbox / map / goals. */
@Composable
private fun ToolkitTile(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    com.core.selfmastery.core.design.components.CoreClickableCard(onClick = onClick, modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    SectionHeader(title)
    Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 2.dp),
    )
}

@Composable
private fun HydrationQuickCard(ui: LifeUi, onAdd: (Int) -> Unit, onOpen: () -> Unit) {
    val animated by animateFloatAsState(
        targetValue = ui.waterProgress,
        animationSpec = tween(650),
        label = "waterProgress",
    )
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.LocalDrink,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Hydration", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${ui.waterTodayMl} of ${ui.waterTargetMl} ml • ${(ui.waterProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("${ui.waterTodayMl / 250} glasses", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { animated },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onAdd(250) }, modifier = Modifier.weight(1f)) { Text("+250 ml") }
            Button(onClick = { onAdd(500) }, modifier = Modifier.weight(1f)) { Text("+500 ml") }
            TextButton(onClick = onOpen) { Text("Details") }
        }
    }
}

@Composable
private fun BreathingCard(ui: LifeUi, onBreathe: () -> Unit, onVoice: () -> Unit) {
    val animated by animateFloatAsState(
        targetValue = ui.breathingProgress,
        animationSpec = tween(650),
        label = "breathProgress",
    )
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.SelfImprovement,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Deep breathing", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${ui.breathingTodayMin} of ${ui.breathingGoalMin} min today • " +
                        "${ui.breathingWeekSessions} sessions this week",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("${ui.breathingTodayMin} min", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { animated },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBreathe, modifier = Modifier.weight(1f)) {
                Text("Start 5-minute session")
            }
            TextButton(onClick = onVoice) { Text("Voice") }
        }
    }
}

@Composable
private fun StepsCard(ui: LifeUi, onPermissions: () -> Unit, onRefresh: () -> Unit) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Outlined.DirectionsWalk,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Steps", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !ui.steps.available -> "No hardware step counter on this phone."
                        !ui.steps.granted -> "Activity permission is needed for step counting."
                        else -> "${ui.steps.steps} of ${ui.settings.stepsGoal} • ~%.2f km".format(
                            ui.steps.steps * 0.00075f,
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ui.steps.available && ui.steps.granted) {
                Text("${(ui.stepProgress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (ui.steps.available && ui.steps.granted) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { ui.stepProgress },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.steps.available && !ui.steps.granted) {
                Button(onClick = onPermissions) { Text("Allow step access") }
            } else {
                TextButton(onClick = onRefresh) { Text("Refresh sensor") }
            }
            Text(
                ui.steps.sensorName.ifBlank { "Sensor" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
private fun MealsCard(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    CoreCard(modifier) {
        Icon(
            Icons.Outlined.Restaurant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(6.dp))
        Text("$count meals", style = MaterialTheme.typography.titleMedium)
        Text(
            "logged today",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onOpen) { Text("Log food") }
    }
}

@Composable
private fun PhotoQuickCard(path: String?, count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    CoreCard(modifier) {
        if (path != null) {
            LocalPhoto(
                path,
                Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(10.dp)),
                requestedSizePx = 320,
            )
        } else {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text("No photo yet", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$count progress photos",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onOpen) { Text("Gallery") }
    }
}

@Composable
private fun BodyLogCard(
    weight: String,
    sleep: String,
    mood: Int,
    latestWeight: Float?,
    metrics: List<com.core.selfmastery.core.database.entity.DailyMetricEntity>,
    onWeight: (String) -> Unit,
    onSleep: (String) -> Unit,
    onMood: (Int) -> Unit,
    onSave: () -> Unit,
) {
    CoreCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = weight,
                onValueChange = onWeight,
                label = { Text("Weight kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = sleep,
                onValueChange = onSleep,
                label = { Text("Sleep hours") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Mood", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { value ->
                PillChip(
                    text = value.toString(),
                    selected = mood == value,
                    onClick = { onMood(if (mood == value) 0 else value) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onSave) { Text("Save body log") }
            Spacer(Modifier.width(10.dp))
            Text(
                latestWeight?.let { "Latest %.1f kg".format(it) } ?: "No weight yet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val weights = metrics.filter { it.weightKg != null }.take(7)
        if (weights.size >= 2) {
            Spacer(Modifier.height(8.dp))
            val values = weights.map { it.weightKg!! }
            val low = values.min()
            Sparkline(
                values = values.reversed().map { it - low + 1f },
                accent = MaterialTheme.colorScheme.secondary,
                accessibilityLabel = "Weight trend over ${values.size} entries",
            )
            val change = values.first() - values.last()
            Text(
                "Recent: " + weights.reversed().joinToString("  •  ") {
                    "${it.date.takeLast(5)} ${"%.1f".format(it.weightKg)}"
                } + "   (" + (if (change >= 0) "+" else "") + "%.1f kg)".format(change),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "Sleep and weight are self-reported, not measured by a sensor.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MiniBarChart(
    title: String,
    values: List<Int>,
    labels: List<String>,
    goal: Int,
    unit: String,
) {
    val max = maxOf(goal, values.maxOrNull() ?: 0, 1)
    Column {
        Row {
            Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                "goal $goal $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            values.forEachIndexed { index, value ->
                val fraction = (value.toFloat() / max).coerceIn(0.02f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (value > 0) value.toString() else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        Modifier.fillMaxWidth().height(48.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.62f)
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    if (value >= goal) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                ),
                        )
                    }
                    Text(
                        labels.getOrElse(index) { "" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarHeatmapCard(days: List<DayActivity>) {
    CoreCard {
        Text("30-day activity map", style = MaterialTheme.typography.titleMedium)
        Text(
            "A day gets a mark for movement, breath, water, photo, routine or Japa. " +
                "This is a consistency map, not a score of your worth.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        days.chunked(7).forEach { week ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            ) {
                week.forEach { day ->
                    val alpha = when (day.score) {
                        0 -> 0.06f
                        1 -> 0.20f
                        2 -> 0.35f
                        3 -> 0.52f
                        4 -> 0.70f
                        5 -> 0.86f
                        else -> 1f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day.date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day.score >= 3) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Less",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            (0..5).forEach { score ->
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(
                                alpha = 0.06f + score * 0.17f,
                            ),
                        ),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                "More",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RoutineCard(doneIds: Set<String>, onToggle: (String, Boolean) -> Unit) {
    CoreCard {
        val done = Routines.ALL.count { it.id in doneIds }
        Text("$done of ${Routines.ALL.size} complete", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { done.toFloat() / Routines.ALL.size },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        )
        Spacer(Modifier.height(6.dp))
        Routines.ALL.forEach { routine ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = routine.id in doneIds,
                    onCheckedChange = { checked -> onToggle(routine.id, checked) },
                )
                Column(Modifier.weight(1f)) {
                    Text(routine.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        routine.timeOfDay + " • " + routine.steps.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenTimeCard(
    ui: LifeUi,
    onPermissions: () -> Unit,
    onRefresh: () -> Unit,
) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Screen time", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (ui.usage.available) {
                        "Today ${formatMinutes(ui.usage.todayMinutes)} • week ${formatMinutes(ui.usage.weekMinutes)}"
                    } else {
                        "Usage Access is not granted. Numbers stay empty until you allow it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!ui.usage.available) {
                Button(onClick = onPermissions) { Text("Allow") }
            } else {
                TextButton(onClick = onRefresh) { Text("Refresh") }
            }
        }
        if (ui.usage.available) {
            Spacer(Modifier.height(8.dp))
            if (ui.usage.todayApps.isEmpty()) {
                Text(
                    "No app usage recorded yet today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val max = (ui.usage.todayApps.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
                ui.usage.todayApps.take(4).forEach { app ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            formatMinutes(app.minutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.width(72.dp).height(6.dp).clip(CircleShape)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(app.minutes.toFloat() / max)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                            )
                        }
                    }
                }
            }
            Text(
                "Measured on this phone by Android Usage Access. No screenshots, no content.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    if (minutes < 60) return "$minutes min"
    return "%d h %02d m".format(minutes / 60, minutes % 60)
}
