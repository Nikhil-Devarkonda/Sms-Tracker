package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.AppSettings

sealed interface CommandAction {
    data object SetRingerSilent : CommandAction
    data object SetRingerMaxVolume : CommandAction
    data object SetRingerVibrate : CommandAction
    data object SendLocation : CommandAction
    data object SetLockWallpaper : CommandAction
}

enum class SmsMatchStatus {
    TOO_LONG,
    MATCHED,
    DISABLED_SKIP,
    UNMATCHED
}

data class SmsEvaluationResult(
    val status: SmsMatchStatus,
    val actions: List<CommandAction>,
    val matchedFeatures: List<String> = emptyList(),
    val skippedDisabledFeatures: List<String> = emptyList()
)

object SmsCommandProcessor {
    const val MAX_COMMAND_LENGTH = 20

    fun evaluate(message: String, settings: AppSettings): List<CommandAction> {
        return evaluateDetailed(message, settings).actions
    }

    fun evaluateDetailed(message: String, settings: AppSettings): SmsEvaluationResult {
        if (message.length > MAX_COMMAND_LENGTH) {
            return SmsEvaluationResult(
                status = SmsMatchStatus.TOO_LONG,
                actions = emptyList()
            )
        }

        val actions = mutableListOf<CommandAction>()
        val matchedFeatures = mutableListOf<String>()
        val skippedFeatures = mutableListOf<String>()
        val sound = settings.soundVibrate

        when {
            sound.silentEnabled && sound.silentCommand == message -> {
                actions += CommandAction.SetRingerSilent
                matchedFeatures += "Silent Mode"
            }
            sound.volumeEnabled && sound.volumeCommand == message -> {
                actions += CommandAction.SetRingerMaxVolume
                matchedFeatures += "Max Ring Volume"
            }
            sound.vibrateEnabled && sound.vibrateCommand == message -> {
                actions += CommandAction.SetRingerVibrate
                matchedFeatures += "Vibrate Mode"
            }
            !sound.silentEnabled && sound.silentCommand == message ->
                skippedFeatures += "Silent Mode"
            !sound.volumeEnabled && sound.volumeCommand == message ->
                skippedFeatures += "Max Ring Volume"
            !sound.vibrateEnabled && sound.vibrateCommand == message ->
                skippedFeatures += "Vibrate Mode"
        }

        val findPhone = settings.findPhone
        if (findPhone.command == message) {
            if (findPhone.locationEnabled) {
                actions += CommandAction.SendLocation
                matchedFeatures += "Find Phone Location"
            } else {
                skippedFeatures += "Find Phone Location"
            }
            if (findPhone.wallpaperEnabled) {
                actions += CommandAction.SetLockWallpaper
                matchedFeatures += "Lock Screen Wallpaper"
            } else {
                skippedFeatures += "Lock Screen Wallpaper"
            }
        }

        val status = when {
            actions.isNotEmpty() -> SmsMatchStatus.MATCHED
            skippedFeatures.isNotEmpty() -> SmsMatchStatus.DISABLED_SKIP
            else -> SmsMatchStatus.UNMATCHED
        }

        return SmsEvaluationResult(
            status = status,
            actions = actions,
            matchedFeatures = matchedFeatures,
            skippedDisabledFeatures = skippedFeatures
        )
    }
}
