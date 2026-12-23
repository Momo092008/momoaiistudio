package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.ui.theme.MomoStudioTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MomoStudioRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `offline create screen renders cleanly and navigates tabs`() {
        composeRule.setContent {
            MomoStudioTheme {
                MomoStudioApp()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_studio_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("story_prompt_input")
            .performScrollTo()
            .assertIsDisplayed()
            .performTextInput("बारिश और इंद्रधनुष की कहानी")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_story_button")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_create").performClick()
        composeRule.waitForIdle()
    }
}
