package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.FindPhoneSettings
import com.nikhidev.smstacker.data.SoundVibrateSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsCommandProcessorTest {

    private val allEnabledSettings = AppSettings(
        soundVibrate = SoundVibrateSettings(
            silentEnabled = true,
            volumeEnabled = true,
            vibrateEnabled = true
        ),
        findPhone = FindPhoneSettings(
            locationEnabled = true,
            wallpaperEnabled = true
        )
    )

    @Test
    fun `ignores messages longer than 20 characters`() {
        val longMessage = "123456789012345678901" // 21 chars
        val result = SmsCommandProcessor.evaluate(longMessage, allEnabledSettings)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `matches silent command when enabled`() {
        val result = SmsCommandProcessor.evaluate("sms#silent", allEnabledSettings)
        assertEquals(listOf(CommandAction.SetRingerSilent), result)
    }

    @Test
    fun `matches volume command when enabled`() {
        val result = SmsCommandProcessor.evaluate("sms#volume", allEnabledSettings)
        assertEquals(listOf(CommandAction.SetRingerMaxVolume), result)
    }

    @Test
    fun `matches vibrate command when enabled`() {
        val result = SmsCommandProcessor.evaluate("sms#vibrate", allEnabledSettings)
        assertEquals(listOf(CommandAction.SetRingerVibrate), result)
    }

    @Test
    fun `skips disabled sound commands`() {
        val disabled = AppSettings()
        assertTrue(SmsCommandProcessor.evaluate("sms#silent", disabled).isEmpty())
        assertTrue(SmsCommandProcessor.evaluate("sms#volume", disabled).isEmpty())
        assertTrue(SmsCommandProcessor.evaluate("sms#vibrate", disabled).isEmpty())
    }

    @Test
    fun `command matching is case sensitive`() {
        val result = SmsCommandProcessor.evaluate("SMS#SILENT", allEnabledSettings)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `find phone command triggers both location and wallpaper when both enabled`() {
        val result = SmsCommandProcessor.evaluate("sms#find_phone", allEnabledSettings)
        assertEquals(
            listOf(CommandAction.SendLocation, CommandAction.SetLockWallpaper),
            result
        )
    }

    @Test
    fun `find phone command triggers only enabled sub-feature`() {
        val onlyLocation = allEnabledSettings.copy(
            findPhone = allEnabledSettings.findPhone.copy(wallpaperEnabled = false)
        )
        val result = SmsCommandProcessor.evaluate("sms#find_phone", onlyLocation)
        assertEquals(listOf(CommandAction.SendLocation), result)
    }

    @Test
    fun `evaluateDetailed distinguishes TOO_LONG, MATCHED, DISABLED_SKIP, and UNMATCHED`() {
        val longResult = SmsCommandProcessor.evaluateDetailed("123456789012345678901", allEnabledSettings)
        assertEquals(SmsMatchStatus.TOO_LONG, longResult.status)

        val matchedResult = SmsCommandProcessor.evaluateDetailed("sms#find_phone", allEnabledSettings)
        assertEquals(SmsMatchStatus.MATCHED, matchedResult.status)
        assertEquals(listOf("Find Phone Location", "Lock Screen Wallpaper"), matchedResult.matchedFeatures)

        val disabledResult = SmsCommandProcessor.evaluateDetailed("sms#silent", AppSettings())
        assertEquals(SmsMatchStatus.DISABLED_SKIP, disabledResult.status)
        assertEquals(listOf("Silent Mode"), disabledResult.skippedDisabledFeatures)

        val unmatchedResult = SmsCommandProcessor.evaluateDetailed("where r u", allEnabledSettings)
        assertEquals(SmsMatchStatus.UNMATCHED, unmatchedResult.status)
        assertTrue(unmatchedResult.actions.isEmpty())
    }
}
