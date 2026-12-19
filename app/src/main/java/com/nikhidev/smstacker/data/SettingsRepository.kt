package com.nikhidev.smstacker.data

import kotlinx.coroutines.flow.Flow
import java.io.File

interface SettingsRepository {
    val settingsFlow: Flow<AppSettings>

    suspend fun setSoundEnabled(mode: SoundMode, enabled: Boolean)
    suspend fun setSoundCommand(mode: SoundMode, command: String)
    suspend fun setFindPhoneCommand(command: String)
    suspend fun setLocationEnabled(enabled: Boolean)
    suspend fun setWallpaperEnabled(enabled: Boolean)
    suspend fun setWallpaperMessage(message: String)
    suspend fun setSimRemovalEnabled(enabled: Boolean)
    suspend fun setSimTriggerCondition(condition: SimTriggerCondition)
    suspend fun setSimAlarm(uri: String?, name: String)
    suspend fun setSimFlashlightEnabled(enabled: Boolean)
    suspend fun setSimSwapSmsEnabled(enabled: Boolean)
    suspend fun setTrustedContactNumber(number: String)
    suspend fun setTrustedSimSubscriptionIds(ids: Set<Int>)
    suspend fun setLastTamperLog(log: String)
    suspend fun setSimBaselineStates(states: Map<Int, Int>)
    suspend fun setDarkMode(enabled: Boolean)
    fun getWallpaperFile(): File
}
