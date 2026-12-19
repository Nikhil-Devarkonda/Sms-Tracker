package com.nikhidev.smstacker.ui.wallpaper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.ActivityLogRepository
import com.nikhidev.smstacker.data.FindPhoneSettings
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.NoOpActivityLogRepository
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
    private val logRepository: ActivityLogRepository = NoOpActivityLogRepository,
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
            val previousMessage = repository.settingsFlow.first().findPhone.wallpaperMessage
            _uiState.update { it.copy(isSaving = true) }
            val result = renderWallpaper(currentMessage, repository.getWallpaperFile())
            result.fold(
                onSuccess = {
                    repository.setWallpaperMessage(currentMessage)
                    logRepository.log(
                        ActivityLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            category = LogCategory.SETTINGS,
                            severity = LogSeverity.INFO,
                            eventType = LogEventTypes.WALLPAPER_SAVED,
                            title = "Lock Screen Wallpaper Updated",
                            summary = "Custom lost-phone message saved to lock_wallpaper.jpg",
                            triggerSource = LogTriggerSources.USER_IN_APP,
                            messageText = currentMessage,
                            oldValue = if (previousMessage != currentMessage) previousMessage else null,
                            newValue = if (previousMessage != currentMessage) currentMessage else null,
                            outcome = LogOutcomes.SUCCESS,
                            deviceContext = "Wallpaper Generator"
                        )
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(WallpaperEvent.ShowMessage("Lock Screen Wallpaper set successfully"))
                    _events.emit(WallpaperEvent.SavedAndNavigateBack)
                },
                onFailure = { e ->
                    logRepository.log(
                        ActivityLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            category = LogCategory.SETTINGS,
                            severity = LogSeverity.ALERT,
                            eventType = LogEventTypes.WALLPAPER_SAVE_FAILED,
                            title = "Wallpaper Save Failed",
                            summary = e.message ?: "Failed to render lock screen wallpaper",
                            triggerSource = LogTriggerSources.USER_IN_APP,
                            messageText = currentMessage,
                            outcome = LogOutcomes.FAILED_ERROR
                        )
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(WallpaperEvent.ShowMessage("Error while setting your wallpaper"))
                }
            )
        }
    }

    class Factory(
        private val repository: SettingsRepository,
        private val logRepository: ActivityLogRepository = NoOpActivityLogRepository,
        private val renderWallpaper: suspend (message: String, outputFile: File) -> Result<File>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WallpaperViewModel(repository, logRepository, renderWallpaper) as T
        }
    }
}
