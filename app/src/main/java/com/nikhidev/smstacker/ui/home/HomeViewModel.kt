package com.nikhidev.smstacker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.SettingsRepository
import com.nikhidev.smstacker.data.SoundMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val wallpaperExists: Boolean = false
)

sealed interface HomeEvent {
    data class ShowMessage(val message: String) : HomeEvent
}

class HomeViewModel(
    private val repository: SettingsRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>()
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = repository.settingsFlow
        .map { settings ->
            HomeUiState(
                settings = settings,
                wallpaperExists = repository.getWallpaperFile().exists()
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(wallpaperExists = repository.getWallpaperFile().exists())
        )

    fun setSoundEnabled(mode: SoundMode, enabled: Boolean) {
        viewModelScope.launch {
            repository.setSoundEnabled(mode, enabled)
        }
    }

    fun updateSoundCommand(mode: SoundMode, newValue: String) {
        viewModelScope.launch {
            if (newValue.isEmpty()) {
                val fallback = when (mode) {
                    SoundMode.SILENT -> "#"
                    SoundMode.VOLUME -> "@"
                    SoundMode.VIBRATE -> "!"
                }
                repository.setSoundCommand(mode, fallback)
                _events.emit(HomeEvent.ShowMessage("Text Cannot be empty"))
            } else {
                repository.setSoundCommand(mode, newValue)
            }
        }
    }

    fun setLocationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLocationEnabled(enabled)
        }
    }

    fun setWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !repository.getWallpaperFile().exists()) {
                _events.emit(HomeEvent.ShowMessage("Please set wallpaper first"))
                return@launch
            }
            repository.setWallpaperEnabled(enabled)
        }
    }

    fun updateFindPhoneCommand(newValue: String) {
        viewModelScope.launch {
            if (newValue.isEmpty()) {
                repository.setFindPhoneCommand("%")
                _events.emit(HomeEvent.ShowMessage("Text Cannot be empty"))
            } else {
                repository.setFindPhoneCommand(newValue)
            }
        }
    }

    class Factory(private val repository: SettingsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
