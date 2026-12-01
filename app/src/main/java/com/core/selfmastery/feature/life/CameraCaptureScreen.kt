package com.core.selfmastery.feature.life

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.core.selfmastery.CoreApp
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * IN-APP CAMERA CAPTURE (v1.1).
 *
 * Why this exists: the old flow handed the photo to the phone's external
 * camera app through a FileProvider round-trip. On low-RAM phones (the owner
 * runs a Samsung A20, 3 GB) Android can kill our process while the external
 * camera is in front; the pending file handle is lost and the app "closes"
 * when the owner taps take-photo. This screen keeps everything in one
 * process: CameraX preview + capture, app-private storage, no external app,
 * no FileProvider, no crash. Permission denial is a calm UI state with a
 * direct path to system settings — never a crash.
 */
@Composable
fun CameraCaptureScreen(onClose: (capturedPath: String?) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val container = (context.applicationContext as CoreApp).container

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var capturing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var frontLens by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { runCatching { cameraExecutor.shutdown() } } }

    if (!hasPermission) {
        LaunchedEffect(Unit) { permissionLauncher.launch(Manifest.permission.CAMERA) }
        PermissionRefusal(
            onSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null)),
                    )
                }
            },
            onClose = { onClose(null) },
        )
        return
    }

    // The bound capture use-case, set by the AndroidView factory.
    val captureRef = remember { AtomicReference<ImageCapture?>(null) }
    val torchRef = remember { AtomicReference<((Boolean) -> Unit)?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF090A0D))) {
        // Rebinding by key: flipping the lens rebuilds the whole camera graph.
        key(frontLens) {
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
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            provider.unbindAll()
                            val camera = provider.bindToLifecycle(
                                lifecycleOwner,
                                if (frontLens) CameraSelector.DEFAULT_FRONT_CAMERA
                                else CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture,
                            )
                            captureRef.set(capture)
                            torchRef.set { on: Boolean ->
                                runCatching { camera.cameraControl.enableTorch(on) }
                            }
                            torchRef.get()?.invoke(torchOn)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top bar: close + torch + flip.
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onClose(null) },
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .size(44.dp),
            ) {
                Icon(Icons.Outlined.Close, "Close camera", tint = Color.White)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = {
                        torchOn = !torchOn
                        torchRef.get()?.invoke(torchOn)
                    },
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .size(44.dp),
                ) {
                    Icon(
                        if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        "Toggle torch",
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = {
                        torchOn = false
                        frontLens = !frontLens
                    },
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .size(44.dp),
                ) {
                    Icon(Icons.Filled.Cameraswitch, "Flip camera", tint = Color.White)
                }
            }
        }

        // Bottom bar: capture.
        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            errorText?.let {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            if (capturing) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else {
                Button(
                    onClick = {
                        val capture = captureRef.get() ?: return@Button
                        val file: File = container.photoStore.newCameraFile()
                        capturing = true
                        errorText = null
                        val options = ImageCapture.OutputFileOptions.Builder(file).build()
                        capture.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                    capturing = false
                                    onClose(file.absolutePath)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    capturing = false
                                    errorText = "Capture failed — try again."
                                    runCatching { file.delete() }
                                }
                            },
                        )
                    },
                    shape = CircleShape,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.size(78.dp),
                ) {
                    Icon(
                        Icons.Outlined.PhotoCamera,
                        "Take photo",
                        tint = Color(0xFF101114),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Photos stay on this phone",
                color = Color(0xFF7F8591),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun PermissionRefusal(onSettings: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.PhotoCamera,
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
            "CORE never photographs or uploads anything on its own — the camera " +
                "only works when you press the button, and photos stay on this phone. " +
                "Allow it once in Settings and the camera will work every time.",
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
