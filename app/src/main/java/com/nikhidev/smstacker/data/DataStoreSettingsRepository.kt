package com.nikhidev.smstacker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings_prefs")

class DataStoreSettingsRepository(private val context: Context) : SettingsRepository {

    override val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            soundVibrate = SoundVibrateSettings(
                silentEnabled = prefs[KEY_SILENT_ENABLED] ?: false,
                silentCommand = prefs[KEY_SILENT_COMMAND]
                    ?: SoundVibrateSettings.DEFAULT_SILENT_COMMAND,
                volumeEnabled = prefs[KEY_VOLUME_ENABLED] ?: false,
                volumeCommand = prefs[KEY_VOLUME_COMMAND]
                    ?: SoundVibrateSettings.DEFAULT_VOLUME_COMMAND,
                vibrateEnabled = prefs[KEY_VIBRATE_ENABLED] ?: false,
                vibrateCommand = prefs[KEY_VIBRATE_COMMAND]
                    ?: SoundVibrateSettings.DEFAULT_VIBRATE_COMMAND
            ),
            findPhone = FindPhoneSettings(
                command = prefs[KEY_FIND_PHONE_COMMAND]
                    ?: FindPhoneSettings.DEFAULT_FIND_PHONE_COMMAND,
                locationEnabled = prefs[KEY_LOCATION_ENABLED] ?: false,
                wallpaperEnabled = prefs[KEY_WALLPAPER_ENABLED] ?: false,
                wallpaperMessage = prefs[KEY_WALLPAPER_MESSAGE]
                    ?: FindPhoneSettings.DEFAULT_WALLPAPER_MESSAGE
            )
        )
    }

    override suspend fun setSoundEnabled(mode: SoundMode, enabled: Boolean) {
        val key = when (mode) {
            SoundMode.SILENT -> KEY_SILENT_ENABLED
            SoundMode.VOLUME -> KEY_VOLUME_ENABLED
            SoundMode.VIBRATE -> KEY_VIBRATE_ENABLED
        }
        context.dataStore.edit { it[key] = enabled }
    }

    override suspend fun setSoundCommand(mode: SoundMode, command: String) {
        val key = when (mode) {
            SoundMode.SILENT -> KEY_SILENT_COMMAND
            SoundMode.VOLUME -> KEY_VOLUME_COMMAND
            SoundMode.VIBRATE -> KEY_VIBRATE_COMMAND
        }
        context.dataStore.edit { it[key] = command }
    }

    override suspend fun setFindPhoneCommand(command: String) {
        context.dataStore.edit { it[KEY_FIND_PHONE_COMMAND] = command }
    }

    override suspend fun setLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_LOCATION_ENABLED] = enabled }
    }

    override suspend fun setWallpaperEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WALLPAPER_ENABLED] = enabled }
    }

    override suspend fun setWallpaperMessage(message: String) {
        context.dataStore.edit { it[KEY_WALLPAPER_MESSAGE] = message }
    }

    override fun getWallpaperFile(): File = File(context.filesDir, WALLPAPER_FILE_NAME)

    companion object {
        const val WALLPAPER_FILE_NAME = "lock_wallpaper.jpg"

        private val KEY_SILENT_ENABLED = booleanPreferencesKey("silent_enabled")
        private val KEY_SILENT_COMMAND = stringPreferencesKey("silent_command")
        private val KEY_VOLUME_ENABLED = booleanPreferencesKey("volume_enabled")
        private val KEY_VOLUME_COMMAND = stringPreferencesKey("volume_command")
        private val KEY_VIBRATE_ENABLED = booleanPreferencesKey("vibrate_enabled")
        private val KEY_VIBRATE_COMMAND = stringPreferencesKey("vibrate_command")
        private val KEY_FIND_PHONE_COMMAND = stringPreferencesKey("find_phone_command")
        private val KEY_LOCATION_ENABLED = booleanPreferencesKey("location_enabled")
        private val KEY_WALLPAPER_ENABLED = booleanPreferencesKey("wallpaper_enabled")
        private val KEY_WALLPAPER_MESSAGE = stringPreferencesKey("wallpaper_message")
    }
}
