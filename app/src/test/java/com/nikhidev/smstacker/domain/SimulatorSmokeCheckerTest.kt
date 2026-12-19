package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.FindPhoneSettings
import com.nikhidev.smstacker.data.SimGuardSettings
import com.nikhidev.smstacker.data.SoundVibrateSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorSmokeCheckerTest {

    private fun allReady() = ReadinessSnapshot(
        dndGranted = true,
        receiveSmsGranted = true,
        readSmsGranted = true,
        sendSmsGranted = true,
        locationPermissionGranted = true,
        locationProviderEnabled = true,
        readPhoneStateGranted = true,
        postNotificationsGranted = true,
        wallpaperFileExists = true
    )

    @Test
    fun `all tabs pass when permissions, files, and commands are valid`() {
        val settings = AppSettings(
            soundVibrate = SoundVibrateSettings(silentEnabled = true, volumeEnabled = true, vibrateEnabled = true),
            findPhone = FindPhoneSettings(locationEnabled = true, wallpaperEnabled = true),
            simGuard = SimGuardSettings(
                simRemovalEnabled = true,
                simSwapSmsEnabled = true,
                trustedContactNumber = "+919999000111"
            )
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady())

        assertEquals(SmokeStatus.PASS, report.soundVibrate.status)
        assertEquals(SmokeStatus.PASS, report.findPhone.status)
        assertEquals(SmokeStatus.PASS, report.simGuard.status)
        assertTrue(!report.hasAnyFailure && !report.hasAnyWarning)
    }

    @Test
    fun `duplicate sound commands produce warning`() {
        val settings = AppSettings(
            soundVibrate = SoundVibrateSettings(
                silentCommand = "sms#same",
                volumeCommand = "sms#same"
            )
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady())

        assertEquals(SmokeStatus.WARN, report.soundVibrate.status)
        assertTrue(report.soundVibrate.issues.any { it.contains("Duplicate") })
    }

    @Test
    fun `missing dnd fails sound tab when silent enabled`() {
        val settings = AppSettings(
            soundVibrate = SoundVibrateSettings(silentEnabled = true)
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady().copy(dndGranted = false))

        assertEquals(SmokeStatus.FAIL, report.soundVibrate.status)
    }

    @Test
    fun `missing wallpaper warns find phone when wallpaper enabled`() {
        val settings = AppSettings(
            findPhone = FindPhoneSettings(wallpaperEnabled = true)
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady().copy(wallpaperFileExists = false))

        assertEquals(SmokeStatus.WARN, report.findPhone.status)
    }

    @Test
    fun `blank trusted contact fails sim guard when sim swap enabled`() {
        val settings = AppSettings(
            simGuard = SimGuardSettings(
                simRemovalEnabled = true,
                simSwapSmsEnabled = true,
                trustedContactNumber = ""
            )
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady())

        assertEquals(SmokeStatus.FAIL, report.simGuard.status)
    }

    @Test
    fun `command longer than 20 chars fails validation`() {
        val settings = AppSettings(
            findPhone = FindPhoneSettings(command = "this_command_is_over_twenty_chars")
        )

        val report = SimulatorSmokeChecker.evaluate(settings, allReady())

        assertEquals(SmokeStatus.FAIL, report.findPhone.status)
    }
}
