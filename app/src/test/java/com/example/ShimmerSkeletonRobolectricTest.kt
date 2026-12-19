package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.ui.components.AnalyticsSkeletonContent
import com.example.ui.components.DatabaseLeavesSkeletonList
import com.example.ui.components.PermanenceSkeletonContent
import com.example.ui.components.PersonnelCardSkeletonList
import com.example.ui.components.SuperAdminConsolePanel
import com.example.ui.components.UserPersonaSelectionScreen
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AppLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class ShimmerSkeletonRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shouldShowCloudShimmer_matchesDataAndCloudSyncState() {
        assertTrue(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.SYNCING)))
        assertTrue(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.OFFLINE_PENDING)))
        assertTrue(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.ERROR)))

        assertFalse(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.SYNCED)))
        assertFalse(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.LOCAL_ONLY_GUEST)))
        assertFalse(shouldShowCloudShimmer(true, CloudSyncStatusSnapshot(phase = CloudSyncPhase.IDLE)))

        assertFalse(shouldShowCloudShimmer(false, CloudSyncStatusSnapshot(phase = CloudSyncPhase.SYNCING)))
        assertFalse(shouldShowCloudShimmer(false, CloudSyncStatusSnapshot(phase = CloudSyncPhase.ERROR)))
    }

    @Test
    fun personnelSkeleton_displaysSyncErrorBannerAndInvokesRetry() {
        var retried = false
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                PersonnelCardSkeletonList(
                    count = 3,
                    isDark = true,
                    cloudSyncState = CloudSyncStatusSnapshot(phase = CloudSyncPhase.ERROR),
                    currentLang = AppLanguage.ENGLISH,
                    animationsEnabled = false,
                    onRetry = { retried = true }
                )
            }
        }
        composeRule.onNodeWithTag("personnel_shimmer_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("shimmer_cloud_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("shimmer_cloud_retry_btn").assertIsDisplayed().performClick()
        assertTrue(retried)
    }

    @Test
    fun superAdminConsole_showsShimmerWhenConsoleLoading() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                SuperAdminConsolePanel(
                    requests = emptyList(),
                    activationCodes = emptyList(),
                    approvedAdmins = emptyList(),
                    isConsoleLoading = true,
                    isActionLoading = false,
                    currentLang = AppLanguage.ENGLISH,
                    isDarkMode = true,
                    onApproveRequest = { _, _ -> },
                    onRejectOrDeleteRequest = { _, _ -> },
                    onIssueManualCode = { _, _, _ -> },
                    onSetSubAdminStatus = { _, _, _ -> },
                    onRotateCode = { _, _, _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("super_admin_shimmer").assertIsDisplayed()
    }

    @Test
    fun analyticsPermanenceAndDatabaseSkeletons_renderCleanly() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column {
                    AnalyticsSkeletonContent(
                        isDark = false,
                        cloudSyncState = CloudSyncStatusSnapshot(phase = CloudSyncPhase.OFFLINE_PENDING),
                        currentLang = AppLanguage.ARABIC,
                        animationsEnabled = false
                    )
                    PermanenceSkeletonContent(
                        isDark = false,
                        animationsEnabled = false
                    )
                    DatabaseLeavesSkeletonList(
                        count = 2,
                        isDark = false,
                        animationsEnabled = false
                    )
                }
            }
        }
        composeRule.onNodeWithTag("analytics_shimmer_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("permanence_shimmer_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("database_shimmer_skeleton").assertIsDisplayed()
    }

    @Test
    fun personaSelection_showsErrorShimmerWhenCloudLoadFails() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                UserPersonaSelectionScreen(
                    currentLang = AppLanguage.ENGLISH,
                    isDarkMode = true,
                    personnelList = emptyList(),
                    isLoading = false,
                    errorMessage = "Cloud unavailable",
                    initialSelectedId = 0L,
                    onBack = {},
                    onToggleTheme = {},
                    onLanguageChange = {},
                    onRetry = {},
                    onConfirmSelection = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.onNodeWithTag("user_persona_error_shimmer").assertIsDisplayed()
        composeRule.onNodeWithTag("user_persona_retry_btn").assertIsDisplayed()
    }
}
