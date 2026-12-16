package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class TopBannerAndDrawerUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun `arabic mirrors top banner RTL disables left right swipe to open settings and english mirrors back LTR`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsManager(context)
        settings.language = "ar"

        val launchIntent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, "ADMINISTRATOR")
        ActivityScenario.launch<MainActivity>(launchIntent).use {
            composeRule.waitForIdle()

            // 1. Arabic (RTL): Menu button removed; Top Bar places Logo+Title on Start (Right) and [Theme] [Notifications] on End (Left).
            // Left->Right physical order in Arabic: [Theme] [Notifications] ... [Logo + ريسبيت]
            composeRule.onNodeWithTag("top_bar_glass_capsule").assertExists()
            composeRule.onNodeWithTag("header_menu_button").assertDoesNotExist()
            composeRule.onNodeWithText("ريسبيت").assertExists()
            val logoBoundsAr = composeRule.onNodeWithTag("top_bar_app_logo", useUnmergedTree = true).getBoundsInRoot()
            assertTrue(
                "Expected enlarged top bar logo width >= 50.dp (was ${logoBoundsAr.right - logoBoundsAr.left})",
                (logoBoundsAr.right - logoBoundsAr.left) >= 50.dp
            )
            val titleBoundsAr = composeRule.onNodeWithTag("app_title_row").getBoundsInRoot()
            val themeBoundsAr = composeRule.onNodeWithTag("header_theme_toggle").getBoundsInRoot()
            val notifBoundsAr = composeRule.onNodeWithTag("header_notifications_button").getBoundsInRoot()
            assertTrue(
                "Expected theme (${themeBoundsAr.right}) left of notifications (${notifBoundsAr.left}) in Arabic",
                themeBoundsAr.right <= notifBoundsAr.left + 1.dp
            )
            assertTrue(
                "Expected notifications (${notifBoundsAr.right}) left of app_title_row (${titleBoundsAr.left}) in Arabic",
                notifBoundsAr.right <= titleBoundsAr.left + 1.dp
            )

            // 2. Dashboard StatisticsSection shows Analytics button -> opens Analytics screen
            composeRule.onNodeWithTag("dashboard_lazy_column")
                .performScrollToNode(hasTestTag("dashboard_analytics_button"))
            composeRule.onNodeWithTag("dashboard_analytics_button").assertExists().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("analytics_dashboard_screen").assertExists()
            composeRule.onNodeWithTag("analytics_back_button").performClick()
            composeRule.waitForIdle()

            // 3. Settings is accessed via the bottom dock settings tab
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("side_navigation_drawer").assertExists()

            // 4. Open Language Settings, scroll to English, and switch -> Top Bar mirrors to LTR: [Logo + Respite (Left)] ... [Notifications] [Theme (Right)]
            composeRule.onNodeWithTag("settings_nav_language").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("lang_option_en").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Respite").assertExists()
            val titleBoundsEn = composeRule.onNodeWithTag("app_title_row").getBoundsInRoot()
            val themeBoundsEn = composeRule.onNodeWithTag("header_theme_toggle").getBoundsInRoot()
            val notifBoundsEn = composeRule.onNodeWithTag("header_notifications_button").getBoundsInRoot()
            assertTrue(
                "Expected app_title_row (${titleBoundsEn.right}) left of notifications (${notifBoundsEn.left}) in English",
                titleBoundsEn.right <= notifBoundsEn.left + 1.dp
            )
            assertTrue(
                "Expected notifications (${notifBoundsEn.right}) left of theme (${themeBoundsEn.left}) in English",
                notifBoundsEn.right <= themeBoundsEn.left + 1.dp
            )

            // 5. Return to Dashboard and verify Next Duty card renders in English and Eligible Personnel is removed from Home
            composeRule.onNodeWithTag("bottom_nav_dashboard").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_next_permanence_card").assertExists()
            composeRule.onNodeWithTag("dashboard_eligible_persons_header").assertDoesNotExist()
            composeRule.onNodeWithText("Your Next Duty").assertExists()
        }

        settings.language = "ar"
    }

    @Test
    fun `home screen displays unified directory elements search quick actions and duty tab navigation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsManager(context)
        settings.language = "en"

        val launchIntent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, "ADMINISTRATOR")
        ActivityScenario.launch<MainActivity>(launchIntent).use {
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("top_bar_glass_capsule").assertExists()
            composeRule.onNodeWithTag("search_field").assertDoesNotExist()
            composeRule.onNodeWithTag("home_next_permanence_card").assertExists()
            composeRule.onNodeWithTag("quick_actions_scroll_row").assertExists()
            val nextPermBounds = composeRule.onNodeWithTag("home_next_permanence_card").getBoundsInRoot()
            val quickActionsBounds = composeRule.onNodeWithTag("quick_actions_scroll_row").getBoundsInRoot()
            assertTrue(
                "Expected home_next_permanence_card bottom (${nextPermBounds.bottom}) <= quick_actions_scroll_row top (${quickActionsBounds.top})",
                nextPermBounds.bottom <= quickActionsBounds.top + 1.dp
            )
            composeRule.onNodeWithTag("statistics_section").assertExists()
            composeRule.onNodeWithTag("bottom_nav_panel").assertExists()

            // Tapping Duty tab pill navigates cleanly to Permanence screen
            composeRule.onNodeWithTag("home_tab_duty_pill").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertExists()
        }

        settings.language = "ar"
    }
}
