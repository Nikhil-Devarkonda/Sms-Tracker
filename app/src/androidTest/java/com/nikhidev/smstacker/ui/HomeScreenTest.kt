package com.nikhidev.smstacker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.SimTriggerCondition
import com.nikhidev.smstacker.ui.home.HomeScreenContent
import com.nikhidev.smstacker.ui.home.HomeUiState
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeScreenDisplaysTabsAndTriggersNavigation() {
        var wallpaperNavClicked = false
        var aboutNavClicked = false

        composeTestRule.setContent {
            SmsTrackerTheme {
                HomeScreenContent(
                    uiState = HomeUiState(settings = AppSettings(), wallpaperExists = false),
                    onSoundToggle = { _, _ -> },
                    onSoundCommandChange = { _, _ -> },
                    onLocationToggle = {},
                    onWallpaperToggle = {},
                    onFindPhoneCommandChange = {},
                    onNavigateToSetWallpaper = { wallpaperNavClicked = true },
                    onNavigateToAbout = { aboutNavClicked = true }
                )
            }
        }

        // Tab 0: Audio Alerts
        composeTestRule.onNodeWithText("Sound & Vibration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_silent").assertIsDisplayed()

        // Tab 1: Recovery
        composeTestRule.onNodeWithTag("tab_recovery").performClick()
        composeTestRule.onNodeWithText("Find My Phone").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_location").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_set_wallpaper").performClick()
        assertTrue(wallpaperNavClicked)

        composeTestRule.onNodeWithTag("about_button").performClick()
        assertTrue(aboutNavClicked)
    }

    @Test
    fun simGuardTabDisplaysControlsTriggerSelectorAndStopBanner() {
        var selectedCondition: SimTriggerCondition? = null
        var stopClicked = false

        composeTestRule.setContent {
            SmsTrackerTheme {
                HomeScreenContent(
                    uiState = HomeUiState(
                        settings = AppSettings(),
                        wallpaperExists = false,
                        isSimAlarmActive = true
                    ),
                    onSoundToggle = { _, _ -> },
                    onSoundCommandChange = { _, _ -> },
                    onLocationToggle = {},
                    onWallpaperToggle = {},
                    onFindPhoneCommandChange = {},
                    onSimTriggerConditionChange = { selectedCondition = it },
                    onStopSimAlarm = { stopClicked = true },
                    onNavigateToSetWallpaper = {},
                    onNavigateToAbout = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("banner_sim_alarm_active").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_stop_sim_alarm").performClick()
        assertTrue(stopClicked)

        composeTestRule.onNodeWithTag("tab_sim_guard").performClick()
        composeTestRule.onNodeWithTag("switch_sim_removal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_trigger_both").performClick()
        assertEquals(SimTriggerCondition.BOTH, selectedCondition)

        composeTestRule.onNodeWithTag("how_it_works_sim_toggle").performClick()
        composeTestRule.onNodeWithText("Waits 3 seconds to ignore quick tray bumps before acting.", substring = true)
            .assertIsDisplayed()
    }
}
