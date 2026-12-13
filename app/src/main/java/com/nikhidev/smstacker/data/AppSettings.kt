package com.nikhidev.smstacker.data

enum class SoundMode {
    SILENT,
    VOLUME,
    VIBRATE
}

data class SoundVibrateSettings(
    val silentEnabled: Boolean = false,
    val silentCommand: String = DEFAULT_SILENT_COMMAND,
    val volumeEnabled: Boolean = false,
    val volumeCommand: String = DEFAULT_VOLUME_COMMAND,
    val vibrateEnabled: Boolean = false,
    val vibrateCommand: String = DEFAULT_VIBRATE_COMMAND
) {
    companion object {
        const val DEFAULT_SILENT_COMMAND = "sms#silent"
        const val DEFAULT_VOLUME_COMMAND = "sms#volume"
        const val DEFAULT_VIBRATE_COMMAND = "sms#vibrate"
    }
}

data class FindPhoneSettings(
    val command: String = DEFAULT_FIND_PHONE_COMMAND,
    val locationEnabled: Boolean = false,
    val wallpaperEnabled: Boolean = false,
    val wallpaperMessage: String = DEFAULT_WALLPAPER_MESSAGE
) {
    companion object {
        const val DEFAULT_FIND_PHONE_COMMAND = "sms#find_phone"
        const val DEFAULT_WALLPAPER_MESSAGE =
            "This mobile is lost by\nowner\nPlease call\n{}\n to return it"
    }
}

data class AppSettings(
    val soundVibrate: SoundVibrateSettings = SoundVibrateSettings(),
    val findPhone: FindPhoneSettings = FindPhoneSettings()
)
