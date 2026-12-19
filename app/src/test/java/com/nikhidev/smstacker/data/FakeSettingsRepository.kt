package com.nikhidev.smstacker.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

class FakeSettingsRepository(
    private val wallpaperFile: File = File(System.getProperty("java.io.tmpdir"), "fake_lock_wallpaper.jpg")
) : SettingsRepository {

    private val state = MutableStateFlow(AppSettings())
    override val settingsFlow: Flow<AppSettings> = state

    override suspend fun setSoundEnabled(mode: SoundMode, enabled: Boolean) {
        state.update { current ->
            val sound = current.soundVibrate
            val updated = when (mode) {
                SoundMode.SILENT -> sound.copy(silentEnabled = enabled)
                SoundMode.VOLUME -> sound.copy(volumeEnabled = enabled)
                SoundMode.VIBRATE -> sound.copy(vibrateEnabled = enabled)
            }
            current.copy(soundVibrate = updated)
        }
    }

    override suspend fun setSoundCommand(mode: SoundMode, command: String) {
        state.update { current ->
            val sound = current.soundVibrate
            val updated = when (mode) {
                SoundMode.SILENT -> sound.copy(silentCommand = command)
                SoundMode.VOLUME -> sound.copy(volumeCommand = command)
                SoundMode.VIBRATE -> sound.copy(vibrateCommand = command)
            }
            current.copy(soundVibrate = updated)
        }
    }

    override suspend fun setFindPhoneCommand(command: String) {
        state.update { it.copy(findPhone = it.findPhone.copy(command = command)) }
    }

    override suspend fun setLocationEnabled(enabled: Boolean) {
        state.update { it.copy(findPhone = it.findPhone.copy(locationEnabled = enabled)) }
    }

    override suspend fun setWallpaperEnabled(enabled: Boolean) {
        state.update { it.copy(findPhone = it.findPhone.copy(wallpaperEnabled = enabled)) }
    }

    override suspend fun setWallpaperMessage(message: String) {
        state.update { it.copy(findPhone = it.findPhone.copy(wallpaperMessage = message)) }
    }

    override suspend fun setSimRemovalEnabled(enabled: Boolean) {
        state.update { it.copy(simGuard = it.simGuard.copy(simRemovalEnabled = enabled)) }
    }

    override suspend fun setSimTriggerCondition(condition: SimTriggerCondition) {
        state.update { it.copy(simGuard = it.simGuard.copy(simTriggerCondition = condition)) }
    }

    override suspend fun setSimAlarm(uri: String?, name: String) {
        state.update { it.copy(simGuard = it.simGuard.copy(simAlarmUri = uri, simAlarmName = name)) }
    }

    override suspend fun setSimFlashlightEnabled(enabled: Boolean) {
        state.update { it.copy(simGuard = it.simGuard.copy(simFlashlightEnabled = enabled)) }
    }

    override suspend fun setSimSwapSmsEnabled(enabled: Boolean) {
        state.update { it.copy(simGuard = it.simGuard.copy(simSwapSmsEnabled = enabled)) }
    }

    override suspend fun setTrustedContactNumber(number: String) {
        state.update { it.copy(simGuard = it.simGuard.copy(trustedContactNumber = number)) }
    }

    override suspend fun setTrustedSimSubscriptionIds(ids: Set<Int>) {
        state.update { it.copy(simGuard = it.simGuard.copy(trustedSimSubscriptionIds = ids)) }
    }

    override suspend fun setLastTamperLog(log: String) {
        state.update { it.copy(simGuard = it.simGuard.copy(lastTamperLog = log)) }
    }

    override suspend fun setSimBaselineStates(states: Map<Int, Int>) {
        state.update { it.copy(simGuard = it.simGuard.copy(simBaselineStates = states)) }
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        state.update { it.copy(darkMode = enabled) }
    }

    override fun getWallpaperFile(): File = wallpaperFile
}
