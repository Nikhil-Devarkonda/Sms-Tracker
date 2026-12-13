package com.nikhidev.smstacker.ui.wallpaper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.data.FindPhoneSettings
import com.nikhidev.smstacker.data.SettingsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class WallpaperUiState(
    val message: String = FindPhoneSettings.DEFAULT_WALLPAPER_MESSAGE,
    val isSaving: Boolean = false
)

sealed interface WallpaperEvent {
    data class ShowMessage(val message: String) : WallpaperEvent
    data object SavedAndNavigateBack : WallpaperEvent
}

class WallpaperViewModel(
    private val repository: SettingsRepository,
    private val renderWallpaper: suspend (message: String, outputFile: File) -> Result<File>
) : ViewModel() {

    private val _uiState = MutableStateFlow(WallpaperUiState())
    val uiState: StateFlow<WallpaperUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WallpaperEvent>()
    val events: SharedFlow<WallpaperEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val saved = repository.settingsFlow.first().findPhone.wallpaperMessage
            _uiState.update { it.copy(message = saved) }
        }
    }

    fun onMessageChange(newMessage: String) {
        _uiState.update { it.copy(message = newMessage) }
    }

    fun saveWallpaper() {
        val currentMessage = _uiState.value.message
        if (currentMessage.isEmpty()) {
            viewModelScope.launch {
                _events.emit(WallpaperEvent.ShowMessage("Message cannot be empty"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = renderWallpaper(currentMessage, repository.getWallpaperFile())
            result.fold(
                onSuccess = {
                    repository.setWallpaperMessage(currentMessage)
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(WallpaperEvent.ShowMessage("Lock Screen Wallpaper set successfully"))
                    _events.emit(WallpaperEvent.SavedAndNavigateBack)
                },
                onFailure = {
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(WallpaperEvent.ShowMessage("Error while setting your wallpaper"))
                }
            )
        }
    }

    class Factory(
        private val repository: SettingsRepository,
        private val renderWallpaper: suspend (message: String, outputFile: File) -> Result<File>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WallpaperViewModel(repository, renderWallpaper) as T
        }
    }
}
