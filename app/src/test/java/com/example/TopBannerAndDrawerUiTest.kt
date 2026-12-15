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

            // 1. Arabic (RTL) Home renders minimalist flush header (no MainTopBar capsule) with RTL bounds: [Notifications] [Search] ... [home_header_title]
            composeRule.onNodeWithTag("top_bar_glass_capsule").assertDoesNotExist()
            composeRule.onNodeWithTag("header_menu_button").assertDoesNotExist()
            composeRule.onNodeWithTag("home_header_title").assertExists()
            val homeTitleBoundsAr = composeRule.onNodeWithTag("home_header_title").getBoundsInRoot()
            val homeSearchBoundsAr = composeRule.onNodeWithTag("home_search_toggle_btn").getBoundsInRoot()
            val homeNotifBoundsAr = composeRule.onNodeWithTag("header_notifications_button").getBoundsInRoot()
            assertTrue(
                "Expected notifications (${homeNotifBoundsAr.right}) left of search (${homeSearchBoundsAr.left}) in Arabic Home header",
                homeNotifBoundsAr.right <= homeSearchBoundsAr.left + 1.dp
            )
            assertTrue(
                "Expected search (${homeSearchBoundsAr.right}) left of home_header_title (${homeTitleBoundsAr.left}) in Arabic Home header",
                homeSearchBoundsAr.right <= homeTitleBoundsAr.left + 1.dp
            )

            // 2. Navigate to Settings tab where unified MainTopBar renders RTL: [Theme] [Notifications] ... [Logo + ريسبيت]
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("top_bar_glass_capsule").assertExists()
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

            // 3. Return to Dashboard, open Quick Actions menu -> open Analytics dashboard
            composeRule.onNodeWithTag("bottom_nav_dashboard").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_quick_actions_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("dashboard_analytics_button").assertExists().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("analytics_dashboard_screen").assertExists()
            composeRule.onNodeWithTag("analytics_back_button").performClick()
            composeRule.waitForIdle()

            // 4. Settings is accessed via the bottom dock settings tab
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("side_navigation_drawer").assertExists()

            // 5. Open Language Settings, scroll to English, and switch -> Top Bar mirrors to LTR: [Logo + Respite (Left)] ... [Notifications] [Theme (Right)]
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

            // 6. Return to Dashboard and verify editorial controls render in English
            composeRule.onNodeWithTag("bottom_nav_dashboard").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Home").assertExists()
            composeRule.onNodeWithTag("home_filter_pill_ELIGIBLE").assertExists()
            composeRule.onNodeWithText("Eligible").assertExists()
            composeRule.onNodeWithTag("filter_sort_dialog_button").assertExists()
            composeRule.onNodeWithTag("home_sort_by_button").assertExists()
            composeRule.onNodeWithTag("home_today_duty_now_card").assertExists()
        }

        settings.language = "ar"
    }

    @Test
    fun `home editorial screen supports search expansion status pills and today permanence card navigation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsManager(context)
        settings.language = "en"

        val launchIntent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, "ADMINISTRATOR")
        ActivityScenario.launch<MainActivity>(launchIntent).use {
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("home_header_title").assertExists()
            composeRule.onNodeWithTag("home_status_pills_row").assertExists()
            composeRule.onNodeWithTag("home_filter_pill_ALL").assertExists()
            composeRule.onNodeWithTag("home_filter_pill_ON_DUTY").assertExists()
            composeRule.onNodeWithTag("home_filter_pill_AT_HOME").assertExists()
            composeRule.onNodeWithTag("home_today_duty_now_card").assertExists()
            composeRule.onNodeWithTag("bottom_nav_panel").assertExists()

            // Expand inline search bar via header search icon button
            composeRule.onNodeWithTag("search_field").assertDoesNotExist()
            composeRule.onNodeWithTag("home_search_toggle_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("search_field").assertExists()

            // Tapping Now Permanence card opens Permanence screen
            composeRule.onNodeWithTag("home_today_duty_now_card").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertExists()
        }

        settings.language = "ar"
    }
}
