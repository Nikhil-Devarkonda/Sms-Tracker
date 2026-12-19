package com.nikhidev.smstacker.broadcast

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import android.provider.Telephony
import androidx.test.core.app.ApplicationProvider
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.SoundMode
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SmsBroadcastReceiverIntegrationTest {

    private lateinit var context: Context
    private lateinit var settingsRepo: DataStoreSettingsRepository
    private lateinit var logRepo: SqliteActivityLogRepository
    private lateinit var receiver: SmsBroadcastReceiver

    @Before
    fun setUp() {
        SqliteActivityLogRepository.resetForTests()
        context = ApplicationProvider.getApplicationContext()
        settingsRepo = DataStoreSettingsRepository(context)
        logRepo = SqliteActivityLogRepository.getInstance(context)
        receiver = SmsBroadcastReceiver()
        runBlocking {
            logRepo.clearAll()
            settingsRepo.setSoundEnabled(SoundMode.SILENT, false)
            settingsRepo.setSoundEnabled(SoundMode.VOLUME, false)
            settingsRepo.setSoundEnabled(SoundMode.VIBRATE, false)
            settingsRepo.setSoundCommand(SoundMode.SILENT, "sms#silent")
            settingsRepo.setSoundCommand(SoundMode.VOLUME, "sms#volume")
            settingsRepo.setSoundCommand(SoundMode.VIBRATE, "sms#vibrate")
            settingsRepo.setDarkMode(true)
        }
    }

    @After
    fun tearDown() {
        SqliteActivityLogRepository.resetForTests()
    }

    @Test
    fun darkModePreferencePersistsInRealDataStore() = runBlocking {
        assertEquals(true, settingsRepo.settingsFlow.first().darkMode)
        settingsRepo.setDarkMode(false)
        assertEquals(false, settingsRepo.settingsFlow.first().darkMode)
    }

    @Test
    fun personalShortAndLongSmsAreNeverLogged() = runBlocking {
        receiver.onReceive(context, smsIntent("where r u"))
        receiver.onReceive(context, smsIntent("this is a long personal message over 20 chars"))
        Thread.sleep(250)

        assertTrue(logRepo.logsFlow.first().isEmpty())
    }

    @Test
    fun disabledCommandIsLoggedAsSkippedDisabled() = runBlocking {
        receiver.onReceive(context, smsIntent("sms#silent"))
        val logs = awaitLogs(expected = 1)

        assertEquals(1, logs.size)
        assertEquals(LogCategory.SMS_IN, logs[0].category)
        assertEquals(LogEventTypes.SMS_RECEIVED_SKIPPED, logs[0].eventType)
        assertEquals(LogOutcomes.SKIPPED_DISABLED, logs[0].outcome)
        assertEquals("sms#silent", logs[0].messageText)
    }

    @Test
    fun enabledVolumeCommandUpdatesRingerAndLogsSmsAndTrigger() = runBlocking {
        settingsRepo.setSoundEnabled(SoundMode.VOLUME, true)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE

        receiver.onReceive(context, smsIntent("sms#volume"))
        val logs = awaitLogs(expected = 2)

        assertEquals(AudioManager.RINGER_MODE_NORMAL, audioManager.ringerMode)
        assertEquals(
            audioManager.getStreamMaxVolume(AudioManager.STREAM_RING),
            audioManager.getStreamVolume(AudioManager.STREAM_RING)
        )
        assertTrue(logs.any { it.category == LogCategory.SMS_IN && it.outcome == LogOutcomes.MATCHED })
        assertTrue(logs.any { it.category == LogCategory.TRIGGER && it.eventType == LogEventTypes.ACTION_VOLUME_MAX })
    }

    private suspend fun awaitLogs(expected: Int) = run {
        var attempt = 0
        while (logRepo.count() < expected && attempt < 80) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
            attempt++
        }
        shadowOf(Looper.getMainLooper()).idle()
        logRepo.logsFlow.first()
    }

    /**
     * Builds a minimal valid GSM SMS-DELIVER PDU (7-bit default alphabet, sender "123456").
     */
    private fun smsIntent(body: String): Intent {
        val pdu = buildGsmDeliverPdu(body)
        return Intent(Telephony.Sms.Intents.SMS_RECEIVED_ACTION).apply {
            putExtra("pdus", arrayOf<Any>(pdu))
            putExtra("format", "3gpp")
        }
    }

    private fun buildGsmDeliverPdu(message: String): ByteArray {
        val septets = message.toByteArray(Charsets.US_ASCII)
        val packed = pack7Bit(septets)
        return byteArrayOf(
            0x00,                   // SMSC length = 0
            0x04,                   // SMS-DELIVER
            0x06, 0x81.toByte(),    // Sender length = 6 digits, TON/NPI unknown
            0x21, 0x43, 0x65,       // Sender "123456" (semi-octet swapped)
            0x00,                   // PID
            0x00,                   // DCS (7-bit GSM)
            0x62, 0x21, 0x91.toByte(), 0x61, 0x03, 0x43, 0x00, // Timestamp
            septets.size.toByte()   // UDL (length in septets)
        ) + packed
    }

    private fun pack7Bit(input: ByteArray): ByteArray {
        val outputLen = (input.size * 7 + 7) / 8
        val out = ByteArray(outputLen)
        var bitPos = 0
        for (b in input) {
            val byteIndex = bitPos / 8
            val bitOffset = bitPos % 8
            val value = b.toInt() and 0x7F
            out[byteIndex] = (out[byteIndex].toInt() or ((value shl bitOffset) and 0xFF)).toByte()
            if (bitOffset > 1 && byteIndex + 1 < out.size) {
                out[byteIndex + 1] = (out[byteIndex + 1].toInt() or (value ushr (8 - bitOffset))).toByte()
            }
            bitPos += 7
        }
        return out
    }
}
