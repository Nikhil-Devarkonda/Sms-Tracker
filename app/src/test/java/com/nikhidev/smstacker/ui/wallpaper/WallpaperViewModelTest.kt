package com.nikhidev.smstacker.ui.wallpaper

import app.cash.turbine.test
import com.nikhidev.smstacker.data.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class WallpaperViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saveWallpaper rejects empty message`() = runTest {
        val repo = FakeSettingsRepository()
        val viewModel = WallpaperViewModel(repo) { _, file -> Result.success(file) }
        advanceUntilIdle()

        viewModel.onMessageChange("")
        viewModel.events.test {
            viewModel.saveWallpaper()
            assertEquals(WallpaperEvent.ShowMessage("Message cannot be empty"), awaitItem())
        }
    }

    @Test
    fun `saveWallpaper persists message and navigates back on success`() = runTest {
        val repo = FakeSettingsRepository()
        val viewModel = WallpaperViewModel(repo) { _, file -> Result.success(file) }
        advanceUntilIdle()

        viewModel.onMessageChange("Call 555-0199")
        viewModel.events.test {
            viewModel.saveWallpaper()
            assertEquals(
                WallpaperEvent.ShowMessage("Lock Screen Wallpaper set successfully"),
                awaitItem()
            )
            assertEquals(WallpaperEvent.SavedAndNavigateBack, awaitItem())
        }

        assertEquals("Call 555-0199", repo.settingsFlow.first().findPhone.wallpaperMessage)
    }

    @Test
    fun `saveWallpaper emits error event when rendering fails`() = runTest {
        val repo = FakeSettingsRepository()
        val viewModel = WallpaperViewModel(repo) { _, _ ->
            Result.failure<File>(IllegalStateException("disk full"))
        }
        advanceUntilIdle()

        viewModel.onMessageChange("Lost phone")
        viewModel.events.test {
            viewModel.saveWallpaper()
            assertEquals(
                WallpaperEvent.ShowMessage("Error while setting your wallpaper"),
                awaitItem()
            )
        }
    }
}
