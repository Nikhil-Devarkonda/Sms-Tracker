package com.nikhidev.smstacker.ui.home

import app.cash.turbine.test
import com.nikhidev.smstacker.data.FakeActivityLogRepository
import com.nikhidev.smstacker.data.FakeSettingsRepository
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.SimGuardSettings
import com.nikhidev.smstacker.data.SimTriggerCondition
import com.nikhidev.smstacker.data.SoundMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tempWallpaperFile: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempWallpaperFile = File.createTempFile("test_wall", ".jpg").apply { delete() }
    }

    @After
    fun tearDown() {
        tempWallpaperFile.delete()
        Dispatchers.resetMain()
    }

    @Test
    fun `empty sound commands fall back to expected symbols and emit toast event`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val viewModel = HomeViewModel(repo)

        viewModel.events.test {
            viewModel.updateSoundCommand(SoundMode.SILENT, "")
            assertEquals(HomeEvent.ShowMessage("Text Cannot be empty"), awaitItem())

            viewModel.updateSoundCommand(SoundMode.VOLUME, "")
            assertEquals(HomeEvent.ShowMessage("Text Cannot be empty"), awaitItem())

            viewModel.updateSoundCommand(SoundMode.VIBRATE, "")
            assertEquals(HomeEvent.ShowMessage("Text Cannot be empty"), awaitItem())
        }

        viewModel.uiState.test {
            val state = awaitItem()
            // Advance if initial emission hasn't reflected updates yet
            advanceUntilIdle()
            val latest = viewModel.uiState.value
            assertEquals("#", latest.settings.soundVibrate.silentCommand)
            assertEquals("@", latest.settings.soundVibrate.volumeCommand)
            assertEquals("!", latest.settings.soundVibrate.vibrateCommand)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `empty find phone command falls back to percent symbol`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val viewModel = HomeViewModel(repo)

        viewModel.events.test {
            viewModel.updateFindPhoneCommand("")
            assertEquals(HomeEvent.ShowMessage("Text Cannot be empty"), awaitItem())
        }

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            assertEquals("%", viewModel.uiState.value.settings.findPhone.command)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `enabling wallpaper fails when wallpaper file does not exist`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val viewModel = HomeViewModel(repo)

        viewModel.events.test {
            viewModel.setWallpaperEnabled(true)
            assertEquals(HomeEvent.ShowMessage("Please set wallpaper first"), awaitItem())
        }

        assertFalse(viewModel.uiState.value.settings.findPhone.wallpaperEnabled)
    }

    @Test
    fun `enabling wallpaper succeeds when wallpaper file exists`() = runTest {
        tempWallpaperFile.writeText("dummy")
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val viewModel = HomeViewModel(repo)

        viewModel.uiState.test {
            awaitItem()
            viewModel.setWallpaperEnabled(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settings.findPhone.wallpaperEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sim guard settings and alarm active state update correctly`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val logRepo = FakeActivityLogRepository()
        val alarmFlow = MutableStateFlow(false)
        val viewModel = HomeViewModel(repo, logRepo, alarmFlow)

        viewModel.uiState.test {
            awaitItem()
            viewModel.setSimRemovalEnabled(
                enabled = true,
                baselineStates = mapOf(0 to 5),
                trustedSubscriptionIds = setOf(1)
            )
            viewModel.setSimTriggerCondition(SimTriggerCondition.BOTH)
            viewModel.setSimAlarm("content://media/external/audio/1", "Siren.mp3")
            viewModel.setSimFlashlightEnabled(false)
            viewModel.setSimSwapSmsEnabled(true, setOf(1))
            viewModel.setTrustedContactNumber("+15551234567")
            alarmFlow.value = true
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isSimAlarmActive)
            assertTrue(state.settings.simGuard.simRemovalEnabled)
            assertEquals(SimTriggerCondition.BOTH, state.settings.simGuard.simTriggerCondition)
            assertEquals("content://media/external/audio/1", state.settings.simGuard.simAlarmUri)
            assertEquals("Siren.mp3", state.settings.simGuard.simAlarmName)
            assertFalse(state.settings.simGuard.simFlashlightEnabled)
            assertTrue(state.settings.simGuard.simSwapSmsEnabled)
            assertEquals("+15551234567", state.settings.simGuard.trustedContactNumber)
            assertEquals(setOf(1), state.settings.simGuard.trustedSimSubscriptionIds)
            assertEquals(mapOf(0 to 5), state.settings.simGuard.simBaselineStates)

            viewModel.setSimAlarm(null, SimGuardSettings.DEFAULT_ALARM_NAME)
            advanceUntilIdle()
            assertEquals(SimGuardSettings.DEFAULT_ALARM_NAME, viewModel.uiState.value.settings.simGuard.simAlarmName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `stopSimAlarm emits unlock message when stopAction returns false`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val viewModel = HomeViewModel(repo, isSimAlarmActiveFlow = MutableStateFlow(true))

        viewModel.events.test {
            viewModel.stopSimAlarm { false }
            assertEquals(HomeEvent.ShowMessage("Unlock phone to stop alarm"), awaitItem())
        }
    }

    @Test
    fun `logs settings toggles and saved command changes with old and new values`() = runTest {
        val repo = FakeSettingsRepository(tempWallpaperFile)
        val logRepo = FakeActivityLogRepository()
        val viewModel = HomeViewModel(repo, logRepo)

        viewModel.setSoundEnabled(SoundMode.SILENT, true)
        viewModel.updateSoundCommand(SoundMode.SILENT, "#quiet")
        viewModel.updateFindPhoneCommand("#locate")
        viewModel.setTrustedContactNumber("+919000011223")
        advanceUntilIdle()

        val logs = logRepo.snapshot
        assertTrue(logs.all { it.category == LogCategory.SETTINGS })

        val toggleLog = logs.first { it.eventType == LogEventTypes.SETTING_TOGGLED }
        assertEquals("Disabled", toggleLog.oldValue)
        assertEquals("Enabled", toggleLog.newValue)

        val findLog = logs.first { it.title == "Find Phone Command Saved" }
        assertEquals("sms#find_phone", findLog.oldValue)
        assertEquals("#locate", findLog.newValue)

        val contactLog = logs.first { it.eventType == LogEventTypes.TRUSTED_CONTACT_SAVED }
        assertEquals("Not set", contactLog.oldValue)
        assertEquals("+919000011223", contactLog.newValue)
    }
}
