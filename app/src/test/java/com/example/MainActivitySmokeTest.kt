package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches and navigates across all tabs and floating ai dock`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_CODE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_PREVIEW").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_INSPECT").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_TESTS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("run_all_tests_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_GIT").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_CHAT").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_projects_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("command_palette_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_export_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pill_health_metrics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pill_snippets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modal_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_ai_orb").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_dock_tab_LIVE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_dock_tab_SERVICE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_preset_CYBER_NEON").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_ai_dock_edge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_ai_edge_handle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_ai_orb").assertExists()
        composeRule.onNodeWithTag("pill_aura_preset").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().assertExists()
    }
}
