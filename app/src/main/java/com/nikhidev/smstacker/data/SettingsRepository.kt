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
    fun getWallpaperFile(): File
}
