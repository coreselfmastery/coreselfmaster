package com.core.selfmastery.feature.fitness

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.data.AppSettings
import com.core.selfmastery.core.database.entity.WorkoutSession
import com.core.selfmastery.core.fitness.Landmarks
import com.core.selfmastery.core.fitness.PosePoint
import com.core.selfmastery.core.fitness.PoseRepCounter
import com.core.selfmastery.core.fitness.RepExercise
import com.core.selfmastery.core.voice.LocalCoreVoice
import com.core.selfmastery.core.voice.VoicePreset
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

/**
 * VISION REP COUNTER — point the phone at yourself and CORE counts the reps
 * by watching your body. On-device pose detection (ML Kit), the pure-Kotlin
 * rep state machine, and the deep CORE voice calling out every rep so the
 * owner never has to count or touch the phone mid-set.
 *
 * Privacy: no frame is ever stored or uploaded — the stream is analysed in
 * memory and dropped. The skeleton "coach window" is drawn from live joint
 * positions only.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun VisionRepCounterScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val container = (context.applicationContext as CoreApp).container
    val voice = LocalCoreVoice.current
    val settings by container.settingsRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = AppSettings())

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var exercise by remember { mutableStateOf(RepExercise.PUSHUP) }
    var target by remember { mutableStateOf(10) }
    var reps by remember { mutableStateOf(0) }
    var angleNow by remember { mutableStateOf(0) }
    var skeleton by remember { mutableStateOf<Map<Int, PosePoint>>(emptyMap()) }
    var sessionStart by remember { mutableStateOf(0L) }
    var spokenHalf by remember { mutableStateOf(false) }
    var spokenTarget by remember { mutableStateOf(false) }
    var savedNote by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    val counter = remember(exercise, target) { PoseRepCounter(exercise, target) }
    val processing = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val detector = remember {
        PoseDetection.getClient(
            PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                .build(),
        )
    }

    LaunchedEffect(Unit) {
        sessionStart = System.currentTimeMillis()
        if (settings.voiceEnabled) {
            voice?.configure(true, VoicePreset.fromName(settings.voicePreset), settings.voiceLanguage)
        }
    }

    if (!hasPermission) {
        LaunchedEffect(Unit) { permissionLauncher.launch(Manifest.permission.CAMERA) }
        CameraPermissionBody(
            onSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null)),
                    )
                }
            },
            onClose = onClose,
        )
        return
    }

    fun speak(text: String) {
        if (settings.voiceEnabled) voice?.speak(text)
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF090A0D))) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    runCatching {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { proxy ->
                            if (processing.compareAndSet(false, true)) {
                                val media = proxy.image
                                if (media == null) {
                                    proxy.close()
                                    processing.set(false)
                                    return@setAnalyzer
                                }
                                val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                                detector.process(input)
                                    .addOnSuccessListener { pose ->
                                        val points = HashMap<Int, PosePoint>()
                                        watchedLandmarkIds.forEach { id ->
                                            pose.getPoseLandmark(id)?.let { lm ->
                                                points[id] = PosePoint(
                                                    lm.position3D.x,
                                                    lm.position3D.y,
                                                    lm.position3D.z,
                                                    lm.inFrameLikelihood,
                                                )
                                            }
                                        }
                                        val prev = counter.reps
                                        val newReps = counter.update(points)
                                        if (newReps != prev) {
                                            reps = newReps
                                            speak(
                                                if (newReps >= target) {
                                                    "Target complete. $newReps reps. Strong work."
                                                } else {
                                                    numberWords(newReps)
                                                },
                                            )
                                        }
                                        angleNow = counter.lastAngleDeg
                                        skeleton = points
                                    }
                                    .addOnCompleteListener {
                                        proxy.close()
                                        processing.set(false)
                                    }
                            }
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Milestone coaching.
        LaunchedEffect(reps, target) {
            if (target >= 6 && reps >= target / 2 && reps > 0 && !spokenHalf) {
                spokenHalf = true
                speak("Halfway there.")
            }
            if (reps >= target && target > 0 && !spokenTarget) {
                spokenTarget = true
                speak("Target complete. Excellent work.")
            }
        }

        // Top bar: title + close, exercise chips, target chips, form cue.
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "VISION COUNT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "CORE watches, counts and calls",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFF7F2E7),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .size(44.dp),
                ) {
                    Icon(Icons.Outlined.Close, "Close", tint = Color.White)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                items(RepExercise.entries.size) { index ->
                    val ex = RepExercise.entries[index]
                    FilterChip(
                        selected = ex == exercise,
                        onClick = {
                            exercise = ex
                            reps = 0
                            spokenHalf = false
                            spokenTarget = false
                        },
                        label = { Text(ex.displayName) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                listOf(10, 20, 30, 50).forEach { t ->
                    FilterChip(
                        selected = t == target,
                        onClick = {
                            target = t
                            spokenHalf = false
                            spokenTarget = false
                        },
                        label = { Text("$t reps") },
                    )
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(
                    "${exercise.cue}  •  joint angle: ${angleNow}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFA8ADB8),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Skeleton "coach window" — live stick figure from the raw joint data.
        if (skeleton.isNotEmpty()) {
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(width = 118.dp, height = 168.dp),
            ) {
                Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                    val pts = skeleton
                    if (pts.size < 4) return@Canvas
                    val xs = pts.values.map { it.x }
                    val ys = pts.values.map { it.y }
                    val minX = min(xs.min(), 0f)
                    val maxX = max(xs.max(), 1f)
                    val minY = min(ys.min(), 0f)
                    val maxY = max(ys.max(), 1f)
                    val spanX = (maxX - minX).coerceAtLeast(1f)
                    val spanY = (maxY - minY).coerceAtLeast(1f)
                    fun map(p: PosePoint): Offset {
                        val nx = ((p.x - minX) / spanX).coerceIn(0f, 1f)
                        val ny = ((p.y - minY) / spanY).coerceIn(0f, 1f)
                        return Offset(nx * size.width, (1f - ny) * size.height)
                    }
                    PoseRepCounter.SKELETON.forEach { (a, b) ->
                        val pa = pts[a] ?: return@forEach
                        val pb = pts[b] ?: return@forEach
                        drawLine(
                            color = Color(0xFF2DD4BF).copy(alpha = 0.9f),
                            start = map(pa),
                            end = map(pb),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round,
                        )
                    }
                    pts.values.forEach { p ->
                        drawCircle(color = Color(0xFF7FF7EE), radius = 7f, center = map(p))
                    }
                }
            }
        }

        // Big live count + actions.
        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "$reps",
                style = MaterialTheme.typography.displayLarge,
                color = if (reps >= target) MaterialTheme.colorScheme.primary else Color(0xFFF7F2E7),
            )
            Text(
                if (reps >= target) "Target complete" else "of $target ${exercise.displayName.lowercase()}",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFA8ADB8),
            )
            savedNote?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        reps = 0
                        spokenHalf = false
                        spokenTarget = false
                        sessionStart = System.currentTimeMillis()
                    },
                ) {
                    Icon(Icons.Filled.Refresh, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
                Button(
                    onClick = {
                        if (reps > 0) {
                            val minutes = ((System.currentTimeMillis() - sessionStart) / 60_000L)
                                .coerceAtLeast(1L).toInt()
                            val exName = exercise.displayName
                            val repsNow = reps
                            container.appScope.launch {
                                container.workoutRepository.save(
                                    WorkoutSession(
                                        date = java.time.LocalDate.now().toString(),
                                        name = "$exName (vision)",
                                        durationMin = minutes,
                                        totalSets = 1,
                                        exerciseSummary = "$exName: $repsNow reps",
                                        notes = "Counted by on-device pose detection",
                                    ),
                                )
                            }
                            speak("Session saved. $repsNow reps recorded.")
                            savedNote = "Saved — $repsNow reps"
                        } else {
                            onClose()
                        }
                    },
                ) { Text(if (reps > 0) "Save set" else "Close") }
            }
        }
    }
}

/** Landmark ids CORE watches. */
private val watchedLandmarkIds = listOf(
    Landmarks.NOSE,
    Landmarks.LEFT_SHOULDER, Landmarks.RIGHT_SHOULDER,
    Landmarks.LEFT_ELBOW, Landmarks.RIGHT_ELBOW,
    Landmarks.LEFT_WRIST, Landmarks.RIGHT_WRIST,
    Landmarks.LEFT_HIP, Landmarks.RIGHT_HIP,
    Landmarks.LEFT_KNEE, Landmarks.RIGHT_KNEE,
    Landmarks.LEFT_ANKLE, Landmarks.RIGHT_ANKLE,
)

/** Spoken number words 1..50 — the coach says "seven", not "7". */
private fun numberWords(n: Int): String = when (n) {
    in 1..20 -> listOf(
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
        "eighteen", "nineteen", "twenty",
    )[n - 1]
    in 21..59 -> {
        val tens = listOf("", "", "twenty", "thirty", "forty", "fifty")[(n / 10).coerceAtLeast(2)]
        val rest = n % 10
        if (rest == 0) tens else "$tens ${numberWords(rest)}"
    }
    else -> n.toString()
}

@Composable
private fun CameraPermissionBody(onSettings: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.Videocam,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "Camera permission needed",
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFF7F2E7),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "CORE counts your reps entirely on this phone — no frame is ever " +
                "saved or uploaded. Allow the camera once in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA8ADB8),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onSettings) { Text("Open Settings") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onClose) { Text("Not now") }
    }
}
