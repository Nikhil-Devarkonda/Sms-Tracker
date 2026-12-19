package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.AppSettings

enum class SmokeStatus {
    PASS,
    WARN,
    FAIL
}

data class ReadinessSnapshot(
    val dndGranted: Boolean = false,
    val receiveSmsGranted: Boolean = false,
    val readSmsGranted: Boolean = false,
    val sendSmsGranted: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val locationProviderEnabled: Boolean = false,
    val readPhoneStateGranted: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val wallpaperFileExists: Boolean = false
) {
    val readyCount: Int
        get() = listOf(
            dndGranted,
            receiveSmsGranted && readSmsGranted,
            sendSmsGranted,
            locationPermissionGranted,
            locationProviderEnabled,
            readPhoneStateGranted,
            postNotificationsGranted,
            wallpaperFileExists
        ).count { it }

    val totalCount: Int = 8
}

data class SmokeTabResult(
    val tabName: String,
    val status: SmokeStatus,
    val issues: List<String> = emptyList()
)

data class SmokeCheckReport(
    val soundVibrate: SmokeTabResult,
    val findPhone: SmokeTabResult,
    val simGuard: SmokeTabResult
) {
    val allTabs: List<SmokeTabResult>
        get() = listOf(soundVibrate, findPhone, simGuard)

    val hasAnyFailure: Boolean
        get() = allTabs.any { it.status == SmokeStatus.FAIL }

    val hasAnyWarning: Boolean
        get() = allTabs.any { it.status == SmokeStatus.WARN }
}

/**
 * Pure Kotlin non-destructive smoke checker validating permissions, files,
 * command conflicts/lengths, and trusted contact config across all 3 tabs.
 */
object SimulatorSmokeChecker {

    fun evaluate(
        settings: AppSettings,
        readiness: ReadinessSnapshot
    ): SmokeCheckReport {
        val soundIssues = mutableListOf<Pair<SmokeStatus, String>>()
        val findIssues = mutableListOf<Pair<SmokeStatus, String>>()
        val simIssues = mutableListOf<Pair<SmokeStatus, String>>()

        val sound = settings.soundVibrate
        val find = settings.findPhone
        val sim = settings.simGuard

        // --- Sound & Vibrate ---
        val anySoundEnabled = sound.silentEnabled || sound.volumeEnabled || sound.vibrateEnabled
        if (anySoundEnabled && !(readiness.receiveSmsGranted && readiness.readSmsGranted)) {
            soundIssues += SmokeStatus.FAIL to "RECEIVE_SMS / READ_SMS permission missing"
        }
        if (sound.silentEnabled && !readiness.dndGranted) {
            soundIssues += SmokeStatus.FAIL to "DND policy access required for Silent Mode"
        }
        checkCommandLength("Silent command", sound.silentCommand, soundIssues)
        checkCommandLength("Volume command", sound.volumeCommand, soundIssues)
        checkCommandLength("Vibrate command", sound.vibrateCommand, soundIssues)

        val soundCommands = mapOf(
            "Silent" to sound.silentCommand,
            "Volume" to sound.volumeCommand,
            "Vibrate" to sound.vibrateCommand
        )
        soundCommands.entries.groupBy { it.value }.forEach { (cmd, group) ->
            if (cmd.isNotBlank() && group.size > 1) {
                val names = group.joinToString(" & ") { it.key }
                soundIssues += SmokeStatus.WARN to "Duplicate command \"$cmd\" ($names)"
            }
        }
        if (find.command.isNotBlank() && soundCommands.values.any { it == find.command }) {
            soundIssues += SmokeStatus.WARN to "Find Phone command overlaps a Sound command"
        }

        // --- Find My Phone ---
        val anyFindEnabled = find.locationEnabled || find.wallpaperEnabled
        if (anyFindEnabled && !(readiness.receiveSmsGranted && readiness.readSmsGranted)) {
            findIssues += SmokeStatus.FAIL to "RECEIVE_SMS / READ_SMS permission missing"
        }
        checkCommandLength("Find Phone command", find.command, findIssues)
        if (find.locationEnabled) {
            if (!readiness.locationPermissionGranted) {
                findIssues += SmokeStatus.FAIL to "Location permission missing"
            }
            if (!readiness.locationProviderEnabled) {
                findIssues += SmokeStatus.WARN to "No enabled GPS / Network location provider"
            }
            if (!readiness.sendSmsGranted) {
                findIssues += SmokeStatus.FAIL to "SEND_SMS permission missing for location reply"
            }
        }
        if (find.wallpaperEnabled && !readiness.wallpaperFileExists) {
            findIssues += SmokeStatus.WARN to "lock_wallpaper.jpg not generated yet"
        }

        // --- SIM Guard ---
        if (sim.simRemovalEnabled) {
            if (!readiness.readPhoneStateGranted) {
                simIssues += SmokeStatus.FAIL to "READ_PHONE_STATE permission missing"
            }
            if (!readiness.postNotificationsGranted) {
                simIssues += SmokeStatus.WARN to "POST_NOTIFICATIONS missing (no Stop notification)"
            }
            if (!readiness.dndGranted) {
                simIssues += SmokeStatus.WARN to "DND access missing (ring volume may not override DND)"
            }
            if (!readiness.wallpaperFileExists) {
                simIssues += SmokeStatus.WARN to "lock_wallpaper.jpg missing (alarm runs without wallpaper)"
            }
        }
        if (sim.simSwapSmsEnabled) {
            if (sim.trustedContactNumber.isBlank()) {
                simIssues += SmokeStatus.FAIL to "Trusted contact number is blank"
            }
            if (!readiness.sendSmsGranted) {
                simIssues += SmokeStatus.FAIL to "SEND_SMS permission missing for SIM-swap alert"
            }
        }

        return SmokeCheckReport(
            soundVibrate = buildTabResult("Sound & Vibrate", soundIssues),
            findPhone = buildTabResult("Find My Phone", findIssues),
            simGuard = buildTabResult("SIM Guard", simIssues)
        )
    }

    private fun checkCommandLength(
        label: String,
        command: String,
        issues: MutableList<Pair<SmokeStatus, String>>
    ) {
        if (command.isBlank()) {
            issues += SmokeStatus.WARN to "$label is blank"
        } else if (command.length > SmsCommandProcessor.MAX_COMMAND_LENGTH) {
            issues += SmokeStatus.FAIL to "$label exceeds ${SmsCommandProcessor.MAX_COMMAND_LENGTH} chars"
        }
    }

    private fun buildTabResult(
        tabName: String,
        issues: List<Pair<SmokeStatus, String>>
    ): SmokeTabResult {
        val status = when {
            issues.any { it.first == SmokeStatus.FAIL } -> SmokeStatus.FAIL
            issues.any { it.first == SmokeStatus.WARN } -> SmokeStatus.WARN
            else -> SmokeStatus.PASS
        }
        return SmokeTabResult(
            tabName = tabName,
            status = status,
            issues = issues.map { it.second }
        )
    }
}
