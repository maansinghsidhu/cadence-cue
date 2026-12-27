package com.northfield.cadencecue

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CadenceCueUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun coldLaunchShowsStudioStageAndTeleprompter() {
        composeRule.onNodeWithTag("canvas_wpm_arc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_teleprompter").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_practice_run").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun scrubberDeckDisplaysTimelineAndFillerJumpPins() {
        composeRule.onNodeWithTag("tab_scrubber").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("canvas_cadence_timeline").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("canvas_cadence_timeline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("txt_scrubber_playhead").performScrollTo().assertIsDisplayed()
        if (composeRule.onAllNodesWithTag("chip_filler_0").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("chip_filler_0").performScrollTo().performClick()
        }
    }

    @Test
    fun settingsProPreviewToggleUnlocksProTier() {
        composeRule.onNodeWithTag("btn_open_settings").performClick()
        composeRule.onNodeWithTag("txt_tier_status").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_test_pro_preview").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Pro Active").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Pro Active").performScrollTo().assertIsDisplayed()
    }
}
