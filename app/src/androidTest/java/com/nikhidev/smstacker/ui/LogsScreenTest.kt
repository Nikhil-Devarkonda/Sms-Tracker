package com.nikhidev.smstacker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.domain.ActivityLogGroup
import com.nikhidev.smstacker.domain.ActivityLogKpis
import com.nikhidev.smstacker.ui.logs.LogsScreenContent
import com.nikhidev.smstacker.ui.logs.LogsUiState
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LogsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun logsScreenExpandsCardAndConfirmsClearAll() {
        var cleared = false
        val entry = ActivityLogEntry(
            id = 42,
            timestampMs = System.currentTimeMillis(),
            category = LogCategory.SMS_IN,
            severity = LogSeverity.INFO,
            eventType = "SMS_RECEIVED_MATCHED",
            title = "SMS Command Matched",
            summary = "+91 98765 43210 · sms#find_phone",
            phoneNumber = "+91 98765 43210",
            messageText = "sms#find_phone",
            outcome = "MATCHED"
        )

        composeTestRule.setContent {
            SmsTrackerTheme {
                LogsScreenContent(
                    uiState = LogsUiState(
                        kpis = ActivityLogKpis(total = 1, triggers = 0, sms = 1, alerts = 0),
                        totalCount = 1,
                        filteredCount = 1,
                        groups = listOf(ActivityLogGroup("Today", listOf(entry))),
                        isLoading = false
                    ),
                    onBack = {},
                    onSearchChange = {},
                    onCategorySelected = {},
                    onSeveritySelected = {},
                    onResetFilters = {},
                    onClearAll = { cleared = true }
                )
            }
        }

        composeTestRule.onNodeWithText("SMS Command Matched").assertIsDisplayed()
        composeTestRule.onNodeWithTag("log_card_42").performClick()
        composeTestRule.onNodeWithText("Message Received").assertIsDisplayed()

        composeTestRule.onNodeWithTag("clear_logs_button").performClick()
        composeTestRule.onNodeWithText("Clear all activity logs?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_clear_logs_button").performClick()
        assertTrue(cleared)
    }

    @Test
    fun logsScreenShowsEmptyStateWhenNoEntries() {
        composeTestRule.setContent {
            SmsTrackerTheme {
                LogsScreenContent(
                    uiState = LogsUiState(totalCount = 0, filteredCount = 0, isLoading = false),
                    onBack = {},
                    onSearchChange = {},
                    onCategorySelected = {},
                    onSeveritySelected = {},
                    onResetFilters = {},
                    onClearAll = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("logs_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No activity logged yet").assertIsDisplayed()
    }
}
