package com.nikhidev.smstacker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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
            ),
            simGuard = SimGuardSettings(
                simRemovalEnabled = prefs[KEY_SIM_REMOVAL_ENABLED] ?: false,
                simTriggerCondition = prefs[KEY_SIM_TRIGGER_CONDITION]
                    ?.let { raw -> runCatching { SimTriggerCondition.valueOf(raw) }.getOrNull() }
                    ?: SimTriggerCondition.LOCKED_ONLY,
                simAlarmUri = prefs[KEY_SIM_ALARM_URI],
                simAlarmName = prefs[KEY_SIM_ALARM_NAME]
                    ?: SimGuardSettings.DEFAULT_ALARM_NAME,
                simFlashlightEnabled = prefs[KEY_SIM_FLASHLIGHT_ENABLED] ?: true,
                simSwapSmsEnabled = prefs[KEY_SIM_SWAP_SMS_ENABLED] ?: false,
                trustedContactNumber = prefs[KEY_TRUSTED_CONTACT_NUMBER] ?: "",
                trustedSimSubscriptionIds = prefs[KEY_TRUSTED_SIM_SUBSCRIPTION_IDS]
                    ?.mapNotNull { it.toIntOrNull() }
                    ?.toSet()
                    ?: emptySet(),
                lastTamperLog = prefs[KEY_LAST_TAMPER_LOG] ?: "",
                simBaselineStates = decodeBaselineStates(prefs[KEY_SIM_BASELINE_STATES] ?: "")
            ),
            darkMode = prefs[KEY_DARK_MODE]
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

    override suspend fun setSimRemovalEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SIM_REMOVAL_ENABLED] = enabled }
    }

    override suspend fun setSimTriggerCondition(condition: SimTriggerCondition) {
        context.dataStore.edit { it[KEY_SIM_TRIGGER_CONDITION] = condition.name }
    }

    override suspend fun setSimAlarm(uri: String?, name: String) {
        context.dataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(KEY_SIM_ALARM_URI)
            } else {
                prefs[KEY_SIM_ALARM_URI] = uri
            }
            prefs[KEY_SIM_ALARM_NAME] = name
        }
    }

    override suspend fun setSimFlashlightEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SIM_FLASHLIGHT_ENABLED] = enabled }
    }

    override suspend fun setSimSwapSmsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SIM_SWAP_SMS_ENABLED] = enabled }
    }

    override suspend fun setTrustedContactNumber(number: String) {
        context.dataStore.edit { it[KEY_TRUSTED_CONTACT_NUMBER] = number }
    }

    override suspend fun setTrustedSimSubscriptionIds(ids: Set<Int>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_TRUSTED_SIM_SUBSCRIPTION_IDS] = ids.map { it.toString() }.toSet()
        }
    }

    override suspend fun setLastTamperLog(log: String) {
        context.dataStore.edit { it[KEY_LAST_TAMPER_LOG] = log }
    }

    override suspend fun setSimBaselineStates(states: Map<Int, Int>) {
        context.dataStore.edit { it[KEY_SIM_BASELINE_STATES] = encodeBaselineStates(states) }
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DARK_MODE] = enabled }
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
        private val KEY_SIM_REMOVAL_ENABLED = booleanPreferencesKey("sim_removal_enabled")
        private val KEY_SIM_TRIGGER_CONDITION = stringPreferencesKey("sim_trigger_condition")
        private val KEY_SIM_ALARM_URI = stringPreferencesKey("sim_alarm_uri")
        private val KEY_SIM_ALARM_NAME = stringPreferencesKey("sim_alarm_name")
        private val KEY_SIM_FLASHLIGHT_ENABLED = booleanPreferencesKey("sim_flashlight_enabled")
        private val KEY_SIM_SWAP_SMS_ENABLED = booleanPreferencesKey("sim_swap_sms_enabled")
        private val KEY_TRUSTED_CONTACT_NUMBER = stringPreferencesKey("trusted_contact_number")
        private val KEY_TRUSTED_SIM_SUBSCRIPTION_IDS = stringSetPreferencesKey("trusted_sim_subscription_ids")
        private val KEY_LAST_TAMPER_LOG = stringPreferencesKey("last_tamper_log")
        private val KEY_SIM_BASELINE_STATES = stringPreferencesKey("sim_baseline_states")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")

        internal fun encodeBaselineStates(states: Map<Int, Int>): String =
            states.entries
                .sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value}" }

        internal fun decodeBaselineStates(raw: String): Map<Int, Int> {
            if (raw.isBlank()) return emptyMap()
            return raw.split(",")
                .mapNotNull { entry ->
                    val parts = entry.split(":")
                    if (parts.size != 2) return@mapNotNull null
                    val slot = parts[0].toIntOrNull() ?: return@mapNotNull null
                    val state = parts[1].toIntOrNull() ?: return@mapNotNull null
                    slot to state
                }
                .toMap()
        }
    }
}
