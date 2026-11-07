package com.ifce.adveditor.feature.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ifce.adveditor.R
import com.ifce.adveditor.data.model.VideosFolder
import com.ifce.adveditor.data.repository.VideosFolderRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideosFolderRepository(application)
    private val _uiState = MutableStateFlow(LibraryUiState(isLoading = true))
    private val _messages = Channel<String>(Channel.BUFFERED)

    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    val messages = _messages.receiveAsFlow()

    init {
        loadFolder()
    }

    fun configureFolder(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val folder = withContext(Dispatchers.IO) {
                    repository.configureFolder(uri)
                }
                _uiState.value = LibraryUiState(folder = folder)
                _messages.send(getApplication<Application>().getString(R.string.folder_selected))
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
                val message = when (error) {
                    is VideosFolderRepository.InvalidVideosFolderException -> {
                        R.string.invalid_videos_folder
                    }
                    else -> R.string.folder_access_error
                }
                _messages.send(getApplication<Application>().getString(message))
            }
        }
    }

    private fun loadFolder() {
        viewModelScope.launch {
            val folder = withContext(Dispatchers.IO) { repository.loadFolder() }
            _uiState.value = LibraryUiState(folder = folder)
        }
    }
}

data class LibraryUiState(
    val folder: VideosFolder? = null,
    val isLoading: Boolean = false,
)
