package com.core.selfmastery.core.life

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * App-private image storage. Camera and gallery images are copied here, so
 * the gallery still works after the original picker permission expires.
 */
class PhotoStore(private val context: Context) {

    val directory: File by lazy {
        File(context.filesDir, "progress_photos").apply { mkdirs() }
    }

    fun newCameraFile(): File = File(directory, "camera_${System.currentTimeMillis()}.jpg")

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )

    suspend fun importFrom(uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(directory, "import_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Could not open image")
            target
        }.getOrNull()
    }

    fun delete(path: String?) {
        if (!path.isNullOrBlank()) runCatching { File(path).delete() }
    }
}
