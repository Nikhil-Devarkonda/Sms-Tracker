package com.nikhidev.smstacker.ui.logs

import app.cash.turbine.test
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.FakeActivityLogRepository
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogsViewModelTest {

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
    fun `combines repository updates, filters, resetFilters, and clearAllLogs`() = runTest {
        val now = 1_700_000_000_000L
        val entries = listOf(
            ActivityLogEntry(
                id = 1,
                timestampMs = now,
                category = LogCategory.SIM_GUARD,
                severity = LogSeverity.ALERT,
                eventType = "SIM_REMOVED_CONFIRMED",
                title = "SIM Removed",
                summary = "Slot 0 absent"
            ),
            ActivityLogEntry(
                id = 2,
                timestampMs = now - 10_000L,
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = "COMMAND_SAVED",
                title = "Command Saved",
                summary = "sms#silent → #quiet"
            )
        )
        val repo = FakeActivityLogRepository(entries)
        val viewModel = LogsViewModel(repo, clock = { now })

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            var state = viewModel.uiState.value
            assertEquals(2, state.totalCount)
            assertEquals(2, state.filteredCount)
            assertEquals(1, state.kpis.alerts)

            viewModel.onCategorySelected(LogCategory.SETTINGS)
            advanceUntilIdle()
            state = viewModel.uiState.value
            assertEquals(1, state.filteredCount)

            viewModel.onSearchChange("nonexistent")
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.filteredCount)

            viewModel.resetFilters()
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.filteredCount)

            viewModel.clearAllLogs()
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.totalCount)
            assertEquals(0, viewModel.uiState.value.groups.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
