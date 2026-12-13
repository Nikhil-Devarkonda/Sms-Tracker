package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.AppSettings

sealed interface CommandAction {
    data object SetRingerSilent : CommandAction
    data object SetRingerMaxVolume : CommandAction
    data object SetRingerVibrate : CommandAction
    data object SendLocation : CommandAction
    data object SetLockWallpaper : CommandAction
}

object SmsCommandProcessor {
    const val MAX_COMMAND_LENGTH = 20

    fun evaluate(message: String, settings: AppSettings): List<CommandAction> {
        if (message.length > MAX_COMMAND_LENGTH) {
            return emptyList()
        }

        val actions = mutableListOf<CommandAction>()
        val sound = settings.soundVibrate

        when {
            sound.silentEnabled && sound.silentCommand == message ->
                actions += CommandAction.SetRingerSilent
            sound.volumeEnabled && sound.volumeCommand == message ->
                actions += CommandAction.SetRingerMaxVolume
            sound.vibrateEnabled && sound.vibrateCommand == message ->
                actions += CommandAction.SetRingerVibrate
        }

        val findPhone = settings.findPhone
        if (findPhone.command == message) {
            if (findPhone.locationEnabled) {
                actions += CommandAction.SendLocation
            }
            if (findPhone.wallpaperEnabled) {
                actions += CommandAction.SetLockWallpaper
            }
        }

        return actions
    }
}
