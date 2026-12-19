package com.nikhidev.smstacker.ui.simulator

import com.nikhidev.smstacker.broadcast.LocationPreview
import com.nikhidev.smstacker.broadcast.SimGuardInput
import com.nikhidev.smstacker.broadcast.SimSimulationSummary
import com.nikhidev.smstacker.broadcast.SmsSimulationSummary
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.FakeActivityLogRepository
import com.nikhidev.smstacker.data.FakeSettingsRepository
import com.nikhidev.smstacker.data.FindPhoneSettings
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SimGuardSettings
import com.nikhidev.smstacker.data.SoundVibrateSettings
import com.nikhidev.smstacker.domain.ReadinessSnapshot
import com.nikhidev.smstacker.domain.SmokeStatus
import com.nikhidev.smstacker.domain.SmsMatchStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SimulatorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tempWallpaperFile: File

    private class FakeDelegate : SimulatorActionDelegate {
        var lastSmsSender: String? = null
        var lastSmsBody: String? = null
        var smsCallCount = 0
        var lastSimInput: SimGuardInput? = null
        var stopAlarmForceLocked: Boolean? = null
        var locationPreviewToReturn: LocationPreview? = LocationPreview(
            provider = "network",
            latitude = 28.6139,
            longitude = 77.2090,
            accuracyMeters = 18,
            mapsUrl = "https://www.google.com/maps/search/?api=1&query=28.6139,77.2090"
        )

        override suspend fun executeSms(sender: String, body: String): SmsSimulationSummary {
            smsCallCount++
            lastSmsSender = sender
            lastSmsBody = body
            return SmsSimulationSummary(
                status = SmsMatchStatus.MATCHED,
                matchedFeatures = listOf("Silent Mode"),
                skippedDisabledFeatures = emptyList(),
                actionOutcomes = listOf("Silent: Activated")
            )
        }

        override suspend fun executeWallpaperOnly(sender: String): String = "Wallpaper: Applied"

        override fun previewLocation(): LocationPreview? = locationPreviewToReturn

        override suspend fun executeSimGuard(input: SimGuardInput): SimSimulationSummary {
            lastSimInput = input
            return SimSimulationSummary(
                outcome = LogOutcomes.SUPPRESSED_DEBOUNCE,
                title = "SIM Removal Suppressed",
                detail = "Brief tray bump",
                triggerSource = LogTriggerSources.SIM_REMOVAL
            )
        }

        override fun startSoundPreview(uri: String?, name: String) = Unit
        override fun stopSoundPreview() = Unit
        override fun testStrobe3s() = Unit
        override fun testNotification(): Boolean = true
        override fun stopAlarm(forceAssumeLocked: Boolean): Boolean {
            stopAlarmForceLocked = forceAssumeLocked
            return !forceAssumeLocked
        }
    }

    private class InMemoryPhonePersistence(var saved: String = "") : PhonePersistence {
        override fun load(): String = saved
        override fun save(phone: String) {
            saved = phone
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempWallpaperFile = File.createTempFile("sim_wall", ".jpg").apply { delete() }
    }

    @After
    fun tearDown() {
        tempWallpaperFile.delete()
        Dispatchers.resetMain()
    }

    @Test
    fun `find phone sms requires phone number and opens confirmation with location preview`() = runTest {
        val settingsRepo = FakeSettingsRepository(tempWallpaperFile)
        settingsRepo.setLocationEnabled(true)
        val logRepo = FakeActivityLogRepository()
        val delegate = FakeDelegate()
        val vm = SimulatorViewModel(settingsRepo, logRepo, delegate)
        advanceUntilIdle()

        // Blank sender -> blocked
        vm.triggerSmsCommand(FindPhoneSettings.DEFAULT_FIND_PHONE_COMMAND)
        assertEquals("BLOCKED", vm.uiState.value.lastResult?.chip)
        assertNull(vm.uiState.value.pendingSmsConfirmation)

        // Valid sender -> opens confirmation dialog with location preview
        vm.updateSenderPhone("+919876543210")
        vm.triggerSmsCommand(FindPhoneSettings.DEFAULT_FIND_PHONE_COMMAND)
        val pending = vm.uiState.value.pendingSmsConfirmation
        assertTrue(pending is PendingSmsAction.FindPhoneSms)
        assertEquals("+919876543210", pending?.recipient)
        assertNotNull(pending?.locationPreview)
        assertEquals(0, delegate.smsCallCount)

        // Confirm -> actually executes SMS
        vm.confirmPendingSms()
        advanceUntilIdle()
        assertEquals(1, delegate.smsCallCount)
        assertEquals("+919876543210", delegate.lastSmsSender)
    }

    @Test
    fun `useTrustedContact fills and persists phone number`() = runTest {
        val settingsRepo = FakeSettingsRepository(tempWallpaperFile)
        settingsRepo.setTrustedContactNumber("+919999000111")
        val persistence = InMemoryPhonePersistence()
        val vm = SimulatorViewModel(settingsRepo, FakeActivityLogRepository(), FakeDelegate(), persistence)
        advanceUntilIdle()

        vm.useTrustedContact()
        assertEquals("+919999000111", vm.uiState.value.senderPhone)
        assertEquals("+919999000111", persistence.saved)
    }

    @Test
    fun `canceling delayed sms countdown prevents execution`() = runTest {
        val settingsRepo = FakeSettingsRepository(tempWallpaperFile)
        settingsRepo.setSoundEnabled(com.nikhidev.smstacker.data.SoundMode.SILENT, true)
        val delegate = FakeDelegate()
        val vm = SimulatorViewModel(settingsRepo, FakeActivityLogRepository(), delegate)
        advanceUntilIdle()

        vm.setSmsDelaySeconds(5)
        vm.triggerSmsCommand(SoundVibrateSettings.DEFAULT_SILENT_COMMAND)
        advanceTimeBy(1_500L)
        assertNotNull(vm.uiState.value.activeCountdown)

        vm.cancelCountdown()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeCountdown)
        assertEquals(0, delegate.smsCallCount)
    }

    @Test
    fun `brief tray bump never updates real baseline and triggers recheck back to READY`() = runTest {
        val settingsRepo = FakeSettingsRepository(tempWallpaperFile)
        val delegate = FakeDelegate()
        val vm = SimulatorViewModel(settingsRepo, FakeActivityLogRepository(), delegate)
        advanceUntilIdle()

        vm.triggerBriefTrayBump()
        advanceUntilIdle()

        val input = delegate.lastSimInput
        assertNotNull(input)
        assertEquals(false, input?.updateBaseline)
        assertNotNull(input?.recheckProvider)
        assertEquals(LogOutcomes.SUPPRESSED_DEBOUNCE, vm.uiState.value.lastResult?.chip)
    }

    @Test
    fun `stop while locked passes forceAssumeLocked true`() = runTest {
        val delegate = FakeDelegate()
        val vm = SimulatorViewModel(FakeSettingsRepository(tempWallpaperFile), FakeActivityLogRepository(), delegate)
        advanceUntilIdle()

        vm.testStopWhileLocked()
        assertEquals(true, delegate.stopAlarmForceLocked)
        assertEquals("BLOCKED_LOCKED", vm.uiState.value.lastResult?.chip)
    }

    @Test
    fun `runSmokeCheck populates smokeReport`() = runTest {
        val vm = SimulatorViewModel(
            FakeSettingsRepository(tempWallpaperFile),
            FakeActivityLogRepository(),
            FakeDelegate(),
            readinessProvider = { ReadinessSnapshot(dndGranted = true, receiveSmsGranted = true, readSmsGranted = true) }
        )
        advanceUntilIdle()

        vm.runSmokeCheck()
        val report = vm.uiState.value.smokeReport
        assertNotNull(report)
        assertEquals(SmokeStatus.PASS, report?.soundVibrate?.status)
    }
}
