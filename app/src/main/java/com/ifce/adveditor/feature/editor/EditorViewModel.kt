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
import com.ifce.adveditor.data.repository.AdvRepository
import com.ifce.adveditor.data.parser.AdvTime
import com.ifce.adveditor.data.parser.AdvFormatException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoLibraryRepository(application)
    private val advRepository = AdvRepository(application)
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
        if (_uiState.value.isBusy) return
        if (_uiState.value.hasUnsavedChanges || _uiState.value.hasDraftChanges) {
            _uiState.value = _uiState.value.copy(pendingAction = PendingEditorAction.ChangeVideo(uri))
            return
        }
        performImport(uri)
    }

    private fun performImport(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isImporting = true)
            try {
                val result = withContext(Dispatchers.IO) { repository.importVideo(uri) }
                val videos = withContext(Dispatchers.IO) { repository.listProjects() }
                val selectedVideo = videos.firstOrNull {
                    it.name.equals(result.fileName, ignoreCase = true)
                } ?: videos.firstOrNull()

                openProject(selectedVideo)
                if (result.wasCopied) {
                    showMessage(R.string.video_imported, result.fileName)
                } else {
                    showMessage(R.string.video_already_exists, result.fileName)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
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
        if (!_uiState.value.canEdit) return
        _uiState.value = _uiState.value.copy(descriptionText = text)
    }

    fun updateDescriptionTime(text: String) {
        if (!_uiState.value.canEdit) return
        _uiState.value = _uiState.value.copy(
            descriptionTimeText = text,
            descriptionFollowsPlayback = false,
        )
    }

    fun saveDescription(): Boolean {
        val currentState = _uiState.value
        if (!currentState.canEdit) return false
        val text = currentState.descriptionText.trim()
        if (currentState.video == null) return false
        if (text.isEmpty()) {
            postMessage(R.string.empty_description)
            return false
        }

        val timeMs = if (currentState.descriptionFollowsPlayback) {
            currentState.playbackPositionMs
        } else {
            AdvTime.parse(currentState.descriptionTimeText)
        }
        if (timeMs == null || timeMs < 0L) {
            postMessage(R.string.invalid_description_time)
            return false
        }
        if (currentState.videoDurationMs > 0L && timeMs > currentState.videoDurationMs) {
            postMessage(R.string.description_time_after_video)
            return false
        }

        val editingId = currentState.editingDescriptionId
        val original = currentState.descriptions.firstOrNull { it.id == editingId }
        val preservedDuration = original
            ?.let { (it.endTimeMs - it.timeMs).coerceAtLeast(0L) }
            ?: 0L
        val calculatedEndTime = timeMs + preservedDuration
        val endTimeMs = if (currentState.videoDurationMs > 0L) {
            calculatedEndTime.coerceAtMost(currentState.videoDurationMs)
        } else {
            calculatedEndTime
        }
        val description = AudioDescription(
            id = editingId ?: nextDescriptionId++,
            timeMs = timeMs,
            endTimeMs = endTimeMs,
            text = text,
            speed = currentState.descriptionSpeed,
            volume = currentState.descriptionVolume,
            pitch = currentState.descriptionPitch,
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
        return true
    }

    fun editDescription(descriptionId: Long) {
        if (!_uiState.value.canEdit) return
        if (_uiState.value.hasDraftChanges) {
            _uiState.value = _uiState.value.copy(pendingAction = PendingEditorAction.Edit(descriptionId))
            return
        }
        selectDescription(descriptionId)
    }

    private fun selectDescription(descriptionId: Long) {
        val currentState = _uiState.value
        val description = currentState.descriptions.firstOrNull { it.id == descriptionId } ?: return
        _uiState.value = currentState.copy(
            playbackPositionMs = description.timeMs,
            descriptionText = description.text,
            descriptionTimeText = AdvTime.format(description.timeMs),
            descriptionFollowsPlayback = false,
            descriptionSpeed = description.speed,
            descriptionVolume = description.volume,
            descriptionPitch = description.pitch,
            editingDescriptionId = description.id,
            seekRequest = PlayerSeekRequest(
                id = nextSeekRequestId++,
                positionMs = description.timeMs,
            ),
        )
    }

    fun cancelDescriptionEditing() {
        if (!_uiState.value.canEdit) return
        if (_uiState.value.hasDraftChanges) {
            _uiState.value = _uiState.value.copy(pendingAction = PendingEditorAction.Cancel)
            return
        }
        _uiState.value = _uiState.value.resetDescriptionEditor()
    }

    fun deleteDescription() {
        if (!_uiState.value.canEdit) return
        val editingId = _uiState.value.editingDescriptionId ?: return
        deleteDescription(editingId)
    }

    fun deleteDescription(descriptionId: Long) {
        if (!_uiState.value.canEdit) return
        val currentState = _uiState.value
        if (currentState.descriptions.none { it.id == descriptionId }) return

        val updatedState = if (currentState.editingDescriptionId == descriptionId) {
            currentState.resetDescriptionEditor()
        } else {
            currentState
        }
        _uiState.value = updatedState.copy(
            descriptions = currentState.descriptions.filterNot { it.id == descriptionId },
            hasUnsavedChanges = true,
        )
        postMessage(R.string.description_deleted)
    }

    fun dismissDiscard() {
        _uiState.value = _uiState.value.copy(pendingAction = null)
    }

    fun requestExit() {
        _uiState.value = _uiState.value.copy(pendingAction = PendingEditorAction.Exit)
    }

    fun confirmDiscard(onExit: () -> Unit) {
        val action = _uiState.value.pendingAction ?: return
        dismissDiscard()
        when (action) {
            is PendingEditorAction.ChangeVideo -> performImport(action.uri)
            is PendingEditorAction.Edit -> selectDescription(action.id)
            PendingEditorAction.Cancel -> _uiState.value = _uiState.value.resetDescriptionEditor()
            PendingEditorAction.Exit -> onExit()
        }
    }

    fun authorizeFolder(uri: Uri) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                withContext(Dispatchers.IO) { advRepository.authorize(uri) }
                val state = _uiState.value
                if (state.hasUnsavedChanges || state.hasDraftChanges) {
                    _uiState.value = state.copy(isLoading = false, needsFolderAccess = false)
                } else {
                    openProject(state.video)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _uiState.value = _uiState.value.copy(isLoading = false)
                _messages.send(error.message ?: "Não foi possível autorizar Movies/videos.")
            }
        }
    }

    fun retryLoad() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch { openProject(_uiState.value.video) }
    }

    fun saveAdv() {
        if (!_uiState.value.canEdit) return
        if (_uiState.value.hasDraftChanges && !saveDescription()) return
        val snapshot = _uiState.value
        val project = snapshot.video ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            try {
                withContext(Dispatchers.IO) {
                    advRepository.saveProject(project, snapshot.descriptions)
                }
                _uiState.value = _uiState.value.copy(isSaving = false, hasUnsavedChanges = false)
                showMessage(R.string.project_saved, project.name, project.advName)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _uiState.value = _uiState.value.copy(isSaving = false, needsFolderAccess = !advRepository.hasAccess())
                if (error is AdvFormatException) _messages.send(error.message.orEmpty())
                else showMessage(R.string.project_save_error)
            }
        }
    }

    private suspend fun openProject(video: VideoProject?) {
        _uiState.value = EditorUiState(video = video, isLoading = true)
        val access = advRepository.hasAccess()
        if (!access || video == null) {
            _uiState.value = EditorUiState(video = video, needsFolderAccess = !access)
            return
        }
        try {
            val descriptions = withContext(Dispatchers.IO) { advRepository.load(video) }
            nextDescriptionId = (descriptions.maxOfOrNull { it.id } ?: 0L) + 1
            _uiState.value = EditorUiState(video = video, descriptions = descriptions)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            _uiState.value = EditorUiState(
                video = video,
                loadError = if (error is AdvFormatException) error.message else
                    getApplication<Application>().getString(R.string.adv_load_error),
                needsFolderAccess = !advRepository.hasAccess(),
            )
        }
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
                openProject(video)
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
    val descriptionVolume: Int = 200,
    val descriptionPitch: Int = 50,
    val editingDescriptionId: Long? = null,
    val descriptions: List<AudioDescription> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val seekRequest: PlayerSeekRequest? = null,
    val isLoading: Boolean = false,
    val isImporting: Boolean = false,
    val isSaving: Boolean = false,
    val needsFolderAccess: Boolean = false,
    val loadError: String? = null,
    val pendingAction: PendingEditorAction? = null,
) {
    val isBusy: Boolean get() = isLoading || isImporting || isSaving
    val canEdit: Boolean get() = video != null && !isBusy && !needsFolderAccess && loadError == null
    val hasDraftChanges: Boolean get() {
        val original = descriptions.firstOrNull { it.id == editingDescriptionId }
        return if (original == null) descriptionText.isNotBlank() else
            descriptionText != original.text || AdvTime.parse(descriptionTimeText) != original.timeMs
    }
}

sealed interface PendingEditorAction {
    data class ChangeVideo(val uri: Uri) : PendingEditorAction
    data class Edit(val id: Long) : PendingEditorAction
    data object Cancel : PendingEditorAction
    data object Exit : PendingEditorAction
}

data class PlayerSeekRequest(
    val id: Long,
    val positionMs: Long,
)

private fun EditorUiState.resetDescriptionEditor(): EditorUiState = copy(
    descriptionText = "",
    descriptionTimeText = "",
    descriptionFollowsPlayback = true,
    descriptionSpeed = 70,
    descriptionVolume = 200,
    descriptionPitch = 50,
    editingDescriptionId = null,
)

private const val NEARBY_DESCRIPTION_INTERVAL_MS = 1_000L
