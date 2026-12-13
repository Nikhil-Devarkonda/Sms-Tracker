package com.nikhidev.smstacker.ui.home

import app.cash.turbine.test
import com.nikhidev.smstacker.data.FakeSettingsRepository
import com.nikhidev.smstacker.data.SoundMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
}
