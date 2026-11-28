package com.core.selfmastery.feature.life

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.core.selfmastery.core.database.entity.PhotoCategory
import com.core.selfmastery.core.database.entity.ProgressPhotoEntity
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Photo gallery state: one Flow from Room, category filtering in memory and
 * a latest-weight read from the body log. No image is uploaded anywhere.
 */
class GalleryViewModel(private val container: AppContainer) : ViewModel() {
    private val life = container.lifeRepository
    private val photos = life.observePhotos()
    private val metrics = life.observeMetrics(limit = 2)

    val filter = MutableStateFlow<String?>(null)

    val allPhotos: StateFlow<List<ProgressPhotoEntity>> = photos.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val visiblePhotos: StateFlow<List<ProgressPhotoEntity>> =
        combine(photos, filter) { list, category ->
            if (category == null) list else list.filter { it.category == category }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val latestWeight: StateFlow<Float?> = metrics
        .combine(photos) { list, _ -> list.firstOrNull { it.weightKg != null }?.weightKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val message = MutableStateFlow<String?>(null)

    fun setFilter(category: String?) {
        filter.value = category
    }

    fun consumeMessage() {
        message.value = null
    }

    fun notify(text: String) {
        message.value = text
    }

    fun addCaptured(
        filePath: String,
        category: String,
        caption: String?,
        weightKg: Float?,
    ) = viewModelScope.launch {
        life.addPhoto(
            filePath = filePath,
            category = category,
            caption = caption,
            weightKg = weightKg,
        )
        if (weightKg != null && weightKg > 0f) {
            life.updateToday(weightKg = weightKg)
        }
        message.value = "Photo saved."
    }

    fun importAndAdd(
        uri: Uri,
        category: String,
        caption: String?,
        weightKg: Float?,
    ) = viewModelScope.launch {
        val file = container.photoStore.importFrom(uri)
        if (file == null) {
            message.value = "Could not import that image."
            return@launch
        }
        life.addPhoto(
            filePath = file.absolutePath,
            category = category,
            caption = caption,
            weightKg = weightKg,
        )
        if (weightKg != null && weightKg > 0f) {
            life.updateToday(weightKg = weightKg)
        }
        message.value = "Photo imported."
    }

    fun delete(photo: ProgressPhotoEntity) = viewModelScope.launch {
        life.deletePhoto(photo)
        message.value = "Photo deleted."
    }

    fun discard(path: String?) = container.photoStore.delete(path)

    companion object {
        val Factory = VM.factory { GalleryViewModel(it) }
    }
}

data class AddMeta(
    val category: String = PhotoCategory.WEIGHT,
    val caption: String = "",
    val weight: String = "",
) {
    fun weightOrNull(): Float? = weight.trim().replace(',', '.').toFloatOrNull()
}
