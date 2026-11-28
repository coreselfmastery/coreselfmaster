package com.core.selfmastery.feature.life

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.CoreApp
import com.core.selfmastery.core.database.entity.PhotoCategory
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.design.components.CoreCard
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.navigation.Destinations
import java.io.File

/**
 * Local photo gallery. Camera files and picked images are copied into
 * app-private storage, so no broad gallery permission is required.
 */
@Composable
fun GalleryScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as CoreApp).container
    val vm: GalleryViewModel = viewModel(factory = GalleryViewModel.Factory)
    val photos by vm.visiblePhotos.collectAsStateWithLifecycle()
    val allPhotos by vm.allPhotos.collectAsStateWithLifecycle()
    val latestWeight by vm.latestWeight.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var showAdd by remember { mutableStateOf(false) }
    var meta by remember { mutableStateOf(AddMeta()) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var detail by remember { mutableStateOf<ProgressPhotoEntity?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingFile
        if (success && file != null) {
            vm.addCaptured(file.absolutePath, meta.category, meta.caption, meta.weightOrNull())
        } else {
            vm.discard(file?.absolutePath)
        }
        pendingFile = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            runCatching {
                val file = container.photoStore.newCameraFile()
                pendingFile = file
                cameraLauncher.launch(container.photoStore.uriFor(file))
            }.onFailure { vm.notify("Could not open the camera.") }
        } else {
            vm.notify("Camera permission is needed for progress photos.")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            vm.importAndAdd(uri, meta.category, meta.caption, meta.weightOrNull())
        }
    }

    fun openCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                val file = container.photoStore.newCameraFile()
                pendingFile = file
                cameraLauncher.launch(container.photoStore.uriFor(file))
            }.onFailure {
                vm.discard(pendingFile?.absolutePath)
                vm.notify("Could not open the camera.")
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.consumeMessage()
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ScreenHeader(
                    eyebrow = "LIFE • GALLERY",
                    title = "Progress in pictures",
                    subtitle = "Morning weight, work, meals and moments — kept only on this phone.",
                    onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                CoreCard(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Stat("Photos", allPhotos.size.toString(), Modifier.weight(1f))
                        Stat(
                            "Weight",
                            latestWeight?.let { "%.1f kg".format(it) } ?: "—",
                            Modifier.weight(1f),
                        )
                        Stat(
                            "Days",
                            allPhotos.map {
                                TimeUtils.isoOf(
                                    java.time.Instant.ofEpochMilli(it.timestamp)
                                        .atZone(java.time.ZoneId.systemDefault())
                                        .toLocalDate(),
                                )
                            }.distinct().size.toString(),
                            Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                meta = AddMeta(category = filter ?: PhotoCategory.WEIGHT)
                                showAdd = true
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.AddAPhoto, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(Destinations.LIFE) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Life dashboard") }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter == null,
                            onClick = { vm.setFilter(null) },
                            label = { Text("All") },
                        )
                    }
                    items(PhotoCategory.ALL.size) { index ->
                        val category = PhotoCategory.ALL[index]
                        FilterChip(
                            selected = filter == category,
                            onClick = { vm.setFilter(category) },
                            label = { Text(PhotoCategory.label(category)) },
                        )
                    }
                }
            }

            if (photos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CoreCard(Modifier.padding(top = 10.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text("No photos yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Take a morning weight photo or an after-gym photo. " +
                                    "Every image stays in this app's private storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { showAdd = true }) { Text("Add first photo") }
                        }
                    }
                }
            } else {
                items(photos, key = { it.id }) { photo ->
                    PhotoCell(photo = photo, onClick = { detail = photo })
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(80.dp))
            }
        }
    }

    if (showAdd) {
        AddPhotoDialog(
            meta = meta,
            onMetaChange = { meta = it },
            onDismiss = { showAdd = false },
            onCamera = {
                showAdd = false
                openCamera()
            },
            onGallery = {
                showAdd = false
                galleryLauncher.launch("image/*")
            },
        )
    }

    detail?.let { photo ->
        PhotoDetailDialog(
            photo = photo,
            onDismiss = { detail = null },
            onDelete = {
                vm.delete(photo)
                detail = null
            },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PhotoCell(photo: ProgressPhotoEntity, onClick: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        LocalPhoto(photo.filePath, Modifier.fillMaxSize(), requestedSizePx = 320)
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(6.dp),
        ) {
            Column {
                Text(
                    PhotoCategory.label(photo.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    TimeUtils.formatDay(photo.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AddPhotoDialog(
    meta: AddMeta,
    onMetaChange: (AddMeta) -> Unit,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add progress photo") },
        text = {
            Column {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PhotoCategory.ALL.size) { index ->
                        val category = PhotoCategory.ALL[index]
                        FilterChip(
                            selected = meta.category == category,
                            onClick = { onMetaChange(meta.copy(category = category)) },
                            label = { Text(PhotoCategory.label(category)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = meta.weight,
                    onValueChange = { onMetaChange(meta.copy(weight = it)) },
                    label = { Text("Weight today (kg, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = meta.caption,
                    onValueChange = { onMetaChange(meta.copy(caption = it)) },
                    label = { Text("Caption (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = onCamera) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Camera")
            }
        },
        dismissButton = {
            TextButton(onClick = onGallery) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Gallery")
            }
        },
    )
}

@Composable
private fun PhotoDetailDialog(
    photo: ProgressPhotoEntity,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(PhotoCategory.label(photo.category)) },
        text = {
            Column {
                LocalPhoto(
                    photo.filePath,
                    Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(14.dp)),
                    requestedSizePx = 900,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    TimeUtils.formatDay(photo.timestamp) + " • " +
                        TimeUtils.formatTime(photo.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                photo.weightKg?.let {
                    Text("Weight: %.1f kg".format(it), style = MaterialTheme.typography.bodyMedium)
                }
                photo.caption?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
                photo.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}
