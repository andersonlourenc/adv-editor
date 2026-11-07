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

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoLibraryRepository(application)
    private val _uiState = MutableStateFlow(EditorUiState(isLoading = true))
    private val _messages = Channel<String>(Channel.BUFFERED)

    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()
    val messages = _messages.receiveAsFlow()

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

    fun updateDescriptionText(text: String) {
        _uiState.value = _uiState.value.copy(descriptionText = text)
    }

    fun addDescription() {
        val currentState = _uiState.value
        val text = currentState.descriptionText.trim()
        if (currentState.video == null || text.isEmpty()) return

        val description = AudioDescription(
            timeMs = currentState.playbackPositionMs,
            text = text,
        )
        _uiState.value = currentState.copy(
            descriptionText = "",
            descriptions = (currentState.descriptions + description).sortedBy { it.timeMs },
        )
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
}

data class EditorUiState(
    val video: VideoProject? = null,
    val playbackPositionMs: Long = 0L,
    val descriptionText: String = "",
    val descriptions: List<AudioDescription> = emptyList(),
    val isLoading: Boolean = false,
    val isImporting: Boolean = false,
)
