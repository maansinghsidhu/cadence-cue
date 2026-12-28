package com.northfield.cadencecue

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.northfield.cadencecue.ui.CadenceCueApp
import com.northfield.cadencecue.ui.CadenceCueViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CadenceCueUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studioStageScrubberAndPaywallFlowsWorkEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CadenceCueViewModel(app)
        composeRule.setContent {
            CadenceCueApp(viewModel = vm)
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("active_speech_title").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("wpm_arc_gauge").assertIsDisplayed()
        composeRule.onNodeWithTag("teleprompter_cue_card").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_start_demo_run").assertIsDisplayed()

        // Switch to Post-Take Timeline Scrubber (pre-seeded baseline take exists)
        composeRule.onNodeWithTag("nav_mode_scrubber").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("cadence_waveform_timeline").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cadence_waveform_timeline").assertIsDisplayed()
        composeRule.onNodeWithTag("playhead_timestamp_label").assertIsDisplayed()

        // Open Pro Paywall & check all 3 plans
        composeRule.onNodeWithTag("btn_pro_badge").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("plan_card_yearly").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("plan_card_monthly").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_card_yearly").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_card_lifetime").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_restore_purchases").assertIsDisplayed()
    }
}
