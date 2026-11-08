package com.ifce.adveditor.feature.editor

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ifce.adveditor.R
import com.ifce.adveditor.data.model.AudioDescription
import com.ifce.adveditor.data.model.VideoProject
import com.ifce.adveditor.data.repository.VideoLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoLibraryRepository(application)
    private val _uiState = MutableStateFlow(EditorUiState(isLoading = true))
    private val _messages = Channel<String>(Channel.BUFFERED)

    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()
    val messages = _messages.receiveAsFlow()

    private var nextDescriptionId = 1L
    private var nextSeekRequestId = 1L

    init {
        loadCurrentVideo()
    }

    fun importVideo(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isImporting = true)
            try {
                val result = withContext(Dispatchers.IO) { repository.importVideo(uri) }
                val videos = withContext(Dispatchers.IO) { repository.listProjects() }
                val selectedVideo = videos.firstOrNull {
                    it.name.equals(result.fileName, ignoreCase = true)
                } ?: videos.firstOrNull()

                _uiState.value = EditorUiState(video = selectedVideo)
                if (result.wasCopied) {
                    showMessage(R.string.video_imported, result.fileName)
                } else {
                    showMessage(R.string.video_already_exists, result.fileName)
                }
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isImporting = false)
                val message = when (error) {
                    is VideoLibraryRepository.InvalidVideoException -> R.string.invalid_video_file
                    is VideoLibraryRepository.LibraryAccessException -> R.string.library_access_error
                    else -> R.string.video_import_error
                }
                showMessage(message)
            }
        }
    }

    fun updatePlaybackPosition(videoUri: Uri, positionMs: Long) {
        if (_uiState.value.video?.videoUri != videoUri) return
        _uiState.value = _uiState.value.copy(playbackPositionMs = positionMs.coerceAtLeast(0L))
    }

    fun updateVideoDuration(videoUri: Uri, durationMs: Long) {
        val currentState = _uiState.value
        if (currentState.video?.videoUri != videoUri || durationMs <= 0L) return
        if (currentState.videoDurationMs == durationMs) return
        _uiState.value = currentState.copy(videoDurationMs = durationMs)
    }

    fun updateDescriptionText(text: String) {
        _uiState.value = _uiState.value.copy(descriptionText = text)
    }

    fun updateDescriptionTime(text: String) {
        _uiState.value = _uiState.value.copy(
            descriptionTimeText = text,
            descriptionFollowsPlayback = false,
        )
    }

    fun saveDescription() {
        val currentState = _uiState.value
        val text = currentState.descriptionText.trim()
        if (currentState.video == null) return
        if (text.isEmpty()) {
            postMessage(R.string.empty_description)
            return
        }

        val timeMs = if (currentState.descriptionFollowsPlayback) {
            currentState.playbackPositionMs
        } else {
            parseAdvTime(currentState.descriptionTimeText)
        }
        if (timeMs == null || timeMs < 0L) {
            postMessage(R.string.invalid_description_time)
            return
        }
        if (currentState.videoDurationMs > 0L && timeMs > currentState.videoDurationMs) {
            postMessage(R.string.description_time_after_video)
            return
        }

        val editingId = currentState.editingDescriptionId
        val description = AudioDescription(
            id = editingId ?: nextDescriptionId++,
            timeMs = timeMs,
            text = text,
            speed = currentState.descriptionSpeed,
            volume = currentState.descriptionVolume,
        )
        val otherDescriptions = currentState.descriptions.filterNot { it.id == editingId }
        val hasNearbyDescription = otherDescriptions.any {
            abs(it.timeMs - timeMs) < NEARBY_DESCRIPTION_INTERVAL_MS
        }
        val updatedDescriptions = (otherDescriptions + description).sortedBy { it.timeMs }

        _uiState.value = currentState.resetDescriptionEditor().copy(
            descriptions = updatedDescriptions,
            hasUnsavedChanges = true,
        )
        postMessage(
            if (editingId == null) R.string.description_added else R.string.description_updated,
        )
        if (hasNearbyDescription) {
            postMessage(R.string.nearby_description_warning)
        }
    }

    fun editDescription(descriptionId: Long) {
        val currentState = _uiState.value
        val description = currentState.descriptions.firstOrNull { it.id == descriptionId } ?: return
        _uiState.value = currentState.copy(
            playbackPositionMs = description.timeMs,
            descriptionText = description.text,
            descriptionTimeText = formatAdvTime(description.timeMs),
            descriptionFollowsPlayback = false,
            descriptionSpeed = description.speed,
            descriptionVolume = description.volume,
            editingDescriptionId = description.id,
            seekRequest = PlayerSeekRequest(
                id = nextSeekRequestId++,
                positionMs = description.timeMs,
            ),
        )
    }

    fun cancelDescriptionEditing() {
        _uiState.value = _uiState.value.resetDescriptionEditor()
    }

    fun deleteDescription() {
        val currentState = _uiState.value
        val editingId = currentState.editingDescriptionId ?: return
        _uiState.value = currentState.resetDescriptionEditor().copy(
            descriptions = currentState.descriptions.filterNot { it.id == editingId },
            hasUnsavedChanges = true,
        )
        postMessage(R.string.description_deleted)
    }

    fun storagePermissionDenied() {
        viewModelScope.launch {
            showMessage(R.string.storage_permission_denied)
        }
    }

    private fun loadCurrentVideo() {
        viewModelScope.launch {
            if (!repository.canAccessLibrary()) {
                _uiState.value = EditorUiState()
                return@launch
            }

            try {
                val video = withContext(Dispatchers.IO) {
                    repository.listProjects().firstOrNull()
                }
                _uiState.value = EditorUiState(video = video)
            } catch (_: VideoLibraryRepository.LibraryAccessException) {
                _uiState.value = EditorUiState()
                showMessage(R.string.library_access_error)
            }
        }
    }

    private suspend fun showMessage(@StringRes resourceId: Int, vararg args: Any) {
        _messages.send(getApplication<Application>().getString(resourceId, *args))
    }

    private fun postMessage(@StringRes resourceId: Int) {
        viewModelScope.launch { showMessage(resourceId) }
    }
}

data class EditorUiState(
    val video: VideoProject? = null,
    val playbackPositionMs: Long = 0L,
    val videoDurationMs: Long = 0L,
    val descriptionText: String = "",
    val descriptionTimeText: String = "",
    val descriptionFollowsPlayback: Boolean = true,
    val descriptionSpeed: Int = 70,
    val descriptionVolume: Int = 100,
    val editingDescriptionId: Long? = null,
    val descriptions: List<AudioDescription> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val seekRequest: PlayerSeekRequest? = null,
    val isLoading: Boolean = false,
    val isImporting: Boolean = false,
)

data class PlayerSeekRequest(
    val id: Long,
    val positionMs: Long,
)

private fun EditorUiState.resetDescriptionEditor(): EditorUiState = copy(
    descriptionText = "",
    descriptionTimeText = "",
    descriptionFollowsPlayback = true,
    descriptionSpeed = 70,
    descriptionVolume = 100,
    editingDescriptionId = null,
)

private fun parseAdvTime(value: String): Long? {
    val match = ADV_TIME_PATTERN.matchEntire(value.trim()) ?: return null
    val hours = match.groupValues[1].toLongOrNull() ?: return null
    val minutes = match.groupValues[2].toLongOrNull() ?: return null
    val seconds = match.groupValues[3].toLongOrNull() ?: return null
    val milliseconds = match.groupValues[4].toLongOrNull() ?: return null
    if (minutes > 59 || seconds > 59) return null

    return hours * 3_600_000 + minutes * 60_000 + seconds * 1_000 + milliseconds
}

private fun formatAdvTime(timeMs: Long): String {
    val safeTime = timeMs.coerceAtLeast(0L)
    val hours = safeTime / 3_600_000
    val minutes = safeTime / 60_000 % 60
    val seconds = safeTime / 1_000 % 60
    val milliseconds = safeTime % 1_000
    return String.format(
        Locale.ROOT,
        "%02d:%02d:%02d,%03d",
        hours,
        minutes,
        seconds,
        milliseconds,
    )
}

private val ADV_TIME_PATTERN = Regex("(\\d+):(\\d{2}):(\\d{2}),(\\d{3})")
private const val NEARBY_DESCRIPTION_INTERVAL_MS = 1_000L
