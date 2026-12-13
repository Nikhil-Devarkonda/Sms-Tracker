package com.nikhidev.smstacker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.ui.home.HomeScreenContent
import com.nikhidev.smstacker.ui.home.HomeUiState
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeScreenDisplaysSectionsAndTriggersNavigation() {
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

        composeTestRule.onNodeWithText("Sound & Vibration").assertIsDisplayed()
        composeTestRule.onNodeWithText("Find My Phone").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_silent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_location").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_set_wallpaper").performClick()
        assertTrue(wallpaperNavClicked)

        composeTestRule.onNodeWithTag("about_button").performClick()
        assertTrue(aboutNavClicked)
    }
}
