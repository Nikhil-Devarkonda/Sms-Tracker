package com.nikhidev.smstacker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nikhidev.smstacker.broadcast.SimAlarmController
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.ActivityLogRepository
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.NoOpActivityLogRepository
import com.nikhidev.smstacker.data.SettingsRepository
import com.nikhidev.smstacker.data.SimTriggerCondition
import com.nikhidev.smstacker.data.SoundMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val wallpaperExists: Boolean = false,
    val isSimAlarmActive: Boolean = false
)

sealed interface HomeEvent {
    data class ShowMessage(val message: String) : HomeEvent
}

class HomeViewModel(
    private val repository: SettingsRepository,
    private val logRepository: ActivityLogRepository = NoOpActivityLogRepository,
    isSimAlarmActiveFlow: Flow<Boolean> = SimAlarmController.isAlarmActive
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>()
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.settingsFlow,
        isSimAlarmActiveFlow
    ) { settings, alarmActive ->
        HomeUiState(
            settings = settings,
            wallpaperExists = repository.getWallpaperFile().exists(),
            isSimAlarmActive = alarmActive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(wallpaperExists = repository.getWallpaperFile().exists())
    )

    fun setSoundEnabled(mode: SoundMode, enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.settingsFlow.first().soundVibrate
            val previous = when (mode) {
                SoundMode.SILENT -> current.silentEnabled
                SoundMode.VOLUME -> current.volumeEnabled
                SoundMode.VIBRATE -> current.vibrateEnabled
            }
            val label = when (mode) {
                SoundMode.SILENT -> "Silent Mode"
                SoundMode.VOLUME -> "Max Ring Volume"
                SoundMode.VIBRATE -> "Vibrate Mode"
            }
            repository.setSoundEnabled(mode, enabled)
            if (previous != enabled) {
                logSettingToggle(label, previous, enabled)
            }
        }
    }

    fun updateSoundCommand(mode: SoundMode, newValue: String) {
        viewModelScope.launch {
            val current = repository.settingsFlow.first().soundVibrate
            val oldValue = when (mode) {
                SoundMode.SILENT -> current.silentCommand
                SoundMode.VOLUME -> current.volumeCommand
                SoundMode.VIBRATE -> current.vibrateCommand
            }
            val label = when (mode) {
                SoundMode.SILENT -> "Silent Command"
                SoundMode.VOLUME -> "Max Volume Command"
                SoundMode.VIBRATE -> "Vibrate Command"
            }
            if (newValue.isEmpty()) {
                val fallback = when (mode) {
                    SoundMode.SILENT -> "#"
                    SoundMode.VOLUME -> "@"
                    SoundMode.VIBRATE -> "!"
                }
                repository.setSoundCommand(mode, fallback)
                _events.emit(HomeEvent.ShowMessage("Text Cannot be empty"))
                if (oldValue != fallback) {
                    logCommandSaved(label, oldValue, fallback)
                }
            } else {
                repository.setSoundCommand(mode, newValue)
                if (oldValue != newValue) {
                    logCommandSaved(label, oldValue, newValue)
                }
            }
        }
    }

    fun setLocationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().findPhone.locationEnabled
            repository.setLocationEnabled(enabled)
            if (previous != enabled) {
                logSettingToggle("Send Location via SMS", previous, enabled)
            }
        }
    }

    fun setWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !repository.getWallpaperFile().exists()) {
                _events.emit(HomeEvent.ShowMessage("Please set wallpaper first"))
                return@launch
            }
            val previous = repository.settingsFlow.first().findPhone.wallpaperEnabled
            repository.setWallpaperEnabled(enabled)
            if (previous != enabled) {
                logSettingToggle("Lock Screen Wallpaper", previous, enabled)
            }
        }
    }

    fun updateFindPhoneCommand(newValue: String) {
        viewModelScope.launch {
            val oldValue = repository.settingsFlow.first().findPhone.command
            if (newValue.isEmpty()) {
                repository.setFindPhoneCommand("%")
                _events.emit(HomeEvent.ShowMessage("Text Cannot be empty"))
                if (oldValue != "%") {
                    logCommandSaved("Find Phone Command", oldValue, "%")
                }
            } else {
                repository.setFindPhoneCommand(newValue)
                if (oldValue != newValue) {
                    logCommandSaved("Find Phone Command", oldValue, newValue)
                }
            }
        }
    }

    fun setSimRemovalEnabled(
        enabled: Boolean,
        baselineStates: Map<Int, Int> = emptyMap(),
        trustedSubscriptionIds: Set<Int> = emptySet()
    ) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.simRemovalEnabled
            if (enabled) {
                repository.setSimBaselineStates(baselineStates)
                if (trustedSubscriptionIds.isNotEmpty()) {
                    repository.setTrustedSimSubscriptionIds(trustedSubscriptionIds)
                }
            }
            repository.setSimRemovalEnabled(enabled)
            if (previous != enabled) {
                val contextNote = if (enabled) {
                    "Baseline slots: ${baselineStates.keys.joinToString(",").ifBlank { "none" }} · Trusted Sub IDs: ${trustedSubscriptionIds.joinToString(",").ifBlank { "none" }}"
                } else {
                    null
                }
                logSettingToggle("SIM Guard", previous, enabled, contextNote)
            }
        }
    }

    fun setSimTriggerCondition(condition: SimTriggerCondition) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.simTriggerCondition
            repository.setSimTriggerCondition(condition)
            if (previous != condition) {
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SETTINGS,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.SIM_TRIGGER_CHANGED,
                        title = "SIM Trigger Condition Changed",
                        summary = "${previous.name} → ${condition.name}",
                        triggerSource = LogTriggerSources.USER_IN_APP,
                        oldValue = previous.name,
                        newValue = condition.name,
                        outcome = LogOutcomes.SUCCESS
                    )
                )
            }
        }
    }

    fun setSimAlarm(uri: String?, name: String) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.simAlarmName
            repository.setSimAlarm(uri, name)
            if (previous != name) {
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SETTINGS,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.SIM_ALARM_CHANGED,
                        title = "SIM Alarm Sound Changed",
                        summary = "$previous → $name",
                        triggerSource = LogTriggerSources.USER_IN_APP,
                        oldValue = previous,
                        newValue = name,
                        outcome = LogOutcomes.SUCCESS,
                        deviceContext = if (uri == null) "System default alarm URI" else "Custom alarm URI"
                    )
                )
            }
        }
    }

    fun setSimFlashlightEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.simFlashlightEnabled
            repository.setSimFlashlightEnabled(enabled)
            if (previous != enabled) {
                logSettingToggle("Flashlight Strobe", previous, enabled)
            }
        }
    }

    fun setSimSwapSmsEnabled(
        enabled: Boolean,
        trustedSubscriptionIds: Set<Int> = emptySet()
    ) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.simSwapSmsEnabled
            if (enabled && trustedSubscriptionIds.isNotEmpty()) {
                repository.setTrustedSimSubscriptionIds(trustedSubscriptionIds)
            }
            repository.setSimSwapSmsEnabled(enabled)
            if (previous != enabled) {
                val contextNote = if (enabled) {
                    "Trusted Sub IDs: ${trustedSubscriptionIds.joinToString(",").ifBlank { "none" }}"
                } else {
                    null
                }
                logSettingToggle("SIM-Swap Alert SMS", previous, enabled, contextNote)
            }
        }
    }

    fun setTrustedContactNumber(number: String) {
        viewModelScope.launch {
            val previous = repository.settingsFlow.first().simGuard.trustedContactNumber
            repository.setTrustedContactNumber(number)
            if (previous != number) {
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SETTINGS,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.TRUSTED_CONTACT_SAVED,
                        title = "Trusted Contact Saved",
                        summary = "${previous.ifBlank { "Not set" }} → ${number.ifBlank { "Cleared" }}",
                        triggerSource = LogTriggerSources.USER_IN_APP,
                        oldValue = previous.ifBlank { "Not set" },
                        newValue = number.ifBlank { "Cleared" },
                        outcome = LogOutcomes.SUCCESS,
                        deviceContext = "Explicit Save button"
                    )
                )
            }
        }
    }

    fun stopSimAlarm(stopAction: () -> Boolean) {
        viewModelScope.launch {
            val stopped = stopAction()
            if (!stopped) {
                _events.emit(HomeEvent.ShowMessage("Unlock phone to stop alarm"))
            }
        }
    }

    private suspend fun logSettingToggle(
        featureLabel: String,
        previous: Boolean,
        newValue: Boolean,
        deviceContext: String? = null
    ) {
        val stateLabel = if (newValue) "Enabled" else "Disabled"
        val prevLabel = if (previous) "Enabled" else "Disabled"
        logRepository.log(
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.SETTING_TOGGLED,
                title = "$featureLabel $stateLabel",
                summary = "$prevLabel → $stateLabel",
                triggerSource = LogTriggerSources.USER_IN_APP,
                oldValue = prevLabel,
                newValue = stateLabel,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = deviceContext
            )
        )
    }

    private suspend fun logCommandSaved(
        label: String,
        oldValue: String,
        newValue: String
    ) {
        logRepository.log(
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.COMMAND_SAVED,
                title = "$label Saved",
                summary = "$oldValue → $newValue",
                triggerSource = LogTriggerSources.USER_IN_APP,
                oldValue = oldValue,
                newValue = newValue,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = "Explicit Save button"
            )
        )
    }

    class Factory(
        private val repository: SettingsRepository,
        private val logRepository: ActivityLogRepository = NoOpActivityLogRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, logRepository) as T
        }
    }
}
