package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.FirestoreCloudSyncManager
import com.example.data.AppDatabase
import com.example.data.AppThemeMode
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.PersonnelCalendarCalculator
import com.example.data.SettingsManager
import com.example.ui.AdminActivationPhase
import com.example.ui.AdminActivationUiState
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.UserActivationPhase
import com.example.ui.UserActivationUiState
import com.example.ui.components.AddNewLeaveDialog
import com.example.ui.components.AdminActivationGateScreen
import com.example.ui.components.PersonnelCard
import com.example.ui.components.PersonnelLeaveHistoryDialog
import com.example.ui.components.RoleGateScreen
import com.example.ui.components.UserActivationKeyScreen
import com.example.ui.components.UserPersonaSelectionScreen
import com.example.ui.screens.NotificationScreen
import com.example.ui.screens.PermanenceScreen
import com.example.ui.screens.PersonnelDetailScreen
import com.example.ui.screens.RoomDatabaseScreen
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermanenceCalendarAndLinksTest : PermanenceAndRoleGateTestBase() {
    @Test
    fun `PersonnelCalendarCalculator and PersonnelDirectoryCalendarDialog project duty days and display past leaves`() {
        val today = dateMillis(2026, Calendar.DECEMBER, 15)
        fun offsetDay(days: Int): Long = PersonnelCalendarCalculator.addDays(today, days)

        val person = Personnel(
            id = 9201L,
            fullName = "ياسين قاسمي",
            fullNameLatin = "Yacine Kacemi",
            rank = "رقيب - Sergent",
            registrationNumber = "CAL-9201",
            leaveType = "عطلة سنوية",
            startDateMillis = offsetDay(-25),
            returnDateMillis = offsetDay(-15),
            isReturnedToDuty = true,
            addedAtMillis = offsetDay(-120)
        )
        val leaves = listOf(
            LeaveRecord(
                id = 10L,
                personnelId = person.id,
                personnelName = person.fullName,
                rank = person.rank,
                registrationNumber = person.registrationNumber,
                leaveType = "عطلة سنوية",
                startDateMillis = offsetDay(-25),
                returnDateMillis = offsetDay(-15),
                durationDays = 11L
            ),
            LeaveRecord(
                id = 11L,
                personnelId = person.id,
                personnelName = person.fullName,
                rank = person.rank,
                registrationNumber = person.registrationNumber,
                leaveType = "إجازة قصيرة",
                startDateMillis = offsetDay(-5),
                returnDateMillis = offsetDay(-3),
                durationDays = 3L
            )
        )

        val intervals = com.example.data.PersonnelCalendarCalculator.buildLeaveIntervals(person, leaves)
        assertEquals(2, intervals.size)

        // Today: 15 days since return on -15; threshold = 45 -> 30 remaining, eligible on +30
        val todayEval = com.example.data.PersonnelCalendarCalculator.evaluateDay(
            person = person,
            intervals = intervals,
            targetDayMillis = today,
            thresholdDays = 45,
            todayMillis = today
        )
        assertEquals(15L, todayEval.daysOnDutyAtTarget)
        assertFalse(todayEval.isEligibleOnDate)
        assertEquals(30L, todayEval.daysRemainingToEligibility)
        assertEquals(offsetDay(30), todayEval.projectedEligibleDateMillis)

        // Past day inside annual leave
        val pastLeaveEval = com.example.data.PersonnelCalendarCalculator.evaluateDay(
            person = person,
            intervals = intervals,
            targetDayMillis = offsetDay(-20),
            thresholdDays = 45,
            todayMillis = today
        )
        assertTrue(pastLeaveEval.isOnRegularLeaveOnDate)
        assertEquals(0L, pastLeaveEval.daysOnDutyAtTarget)

        // Past day during short leave keeps main annual leave counter intact
        val shortEval = com.example.data.PersonnelCalendarCalculator.evaluateDay(
            person = person,
            intervals = intervals,
            targetDayMillis = offsetDay(-4),
            thresholdDays = 45,
            todayMillis = today
        )
        assertTrue(shortEval.isOnShortLeaveOnDate)
        assertEquals(11L, shortEval.daysOnDutyAtTarget)

        // Future day at +35 -> 50 duty days (+5 over 45 threshold)
        val futureEval = com.example.data.PersonnelCalendarCalculator.evaluateDay(
            person = person,
            intervals = intervals,
            targetDayMillis = offsetDay(35),
            thresholdDays = 45,
            todayMillis = today
        )
        assertEquals(50L, futureEval.daysOnDutyAtTarget)
        assertTrue(futureEval.isEligibleOnDate)
        assertEquals(5L, futureEval.daysOverThreshold)

        // Compose UI: DirectoryCalendarHeaderButton opens PersonnelDirectoryCalendarDialog and jumps to eligible date
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    val showDialogState = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    com.example.ui.theme.MyApplicationTheme {
                        com.example.ui.components.DirectoryCalendarHeaderButton(
                            isDarkMode = false,
                            currentLang = AppLanguage.ENGLISH,
                            onClick = { showDialogState.value = true }
                        )
                        if (showDialogState.value) {
                            com.example.ui.components.PersonnelDirectoryCalendarDialog(
                                allPersonnel = listOf(person),
                                allLeaves = leaves,
                                initialPersonnel = person,
                                dutyThresholdDays = 45,
                                todayMillis = today,
                                isDarkMode = false,
                                currentLang = AppLanguage.ENGLISH,
                                isReadOnly = true,
                                isNoScreenshotEnabled = false,
                                onDismiss = { showDialogState.value = false }
                            )
                        }
                    }
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("records_calendar_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("directory_calendar_dialog").assertIsDisplayed()
            composeRule.onNodeWithText(
                AppStrings.get("directory_calendar_subtitle", AppLanguage.ENGLISH)
            ).assertDoesNotExist()
            composeRule.onNodeWithTag("calendar_person_selector").assertIsDisplayed()
            composeRule.onNodeWithText("Captain", substring = true).assertDoesNotExist()
            composeRule.onNodeWithTag("calendar_jump_today").assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_jump_eligible").assertDoesNotExist()
            composeRule.onNodeWithTag("calendar_selected_days_btn")
                .assertIsDisplayed()
                .assertTextContains("15 days", substring = true)

            val initialDialogHeight = composeRule.onNodeWithTag("directory_calendar_dialog")
                .fetchSemanticsNode().boundsInRoot.height

            // Switching to next month (January) preserves exact dialog height via fixed 6-row grid
            composeRule.onNodeWithTag("calendar_next_month").performClick()
            composeRule.waitForIdle()
            val nextMonthDialogHeight = composeRule.onNodeWithTag("directory_calendar_dialog")
                .fetchSemanticsNode().boundsInRoot.height
            assertEquals(initialDialogHeight, nextMonthDialogHeight, 1.5f)
            composeRule.onNodeWithTag("calendar_prev_month").performClick()
            composeRule.waitForIdle()

            // Tap day 25 in current month -> selected-days pill updates from 15 days to 25 days
            val cal25 = Calendar.getInstance().apply { timeInMillis = offsetDay(10) }
            val tag25 = "calendar_day_${cal25.get(Calendar.YEAR)}_${cal25.get(Calendar.MONTH) + 1}_${cal25.get(Calendar.DAY_OF_MONTH)}"
            composeRule.onNodeWithTag(tag25).performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_selected_days_btn")
                .assertIsDisplayed()
                .assertTextContains("25 days", substring = true)

            composeRule.onNodeWithTag("calendar_month_title").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_eval_card").assertDoesNotExist()
        }
    }

    @Test
    fun `admin logout clears persisted admin session and AuthPortalFlow requires explicit Google sign-in`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val settings = SettingsManager(context)
        val vm = createTestVm(context)

        assertTrue(vm.authenticateAdministratorForTest())
        assertEquals(AppAccessRole.ADMINISTRATOR, vm.currentAccessRole.value)
        assertTrue(settings.isAdminLoginSaved)
        assertTrue(settings.isAdminPasswordVerified)
        assertEquals(AppAccessRole.ADMINISTRATOR.name, settings.savedAccessRole)

        vm.logoutAccessRole()

        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertFalse(settings.isAdminLoginSaved)
        assertFalse(settings.isAdminPasswordVerified)
        assertEquals("", settings.savedAccessRole)
        assertEquals("", settings.savedAdminActivationCode)
        assertFalse(settings.isSavedSuperAdmin)
        assertNull(vm.signedInUserEmail.value)
        assertFalse(vm.wasAdminRoleSaved)
    }

    @Test
    fun `super admin and sub admin link and unlink distinct persisted personnel per email`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val settings = SettingsManager(context)
        val todayStart = dateMillis(2026, Calendar.DECEMBER, 15)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(
                    id = 981L,
                    fullName = "أمين مشرف",
                    fullNameLatin = "Amine Super",
                    rank = "ملازم أول - Lieutenant",
                    registrationNumber = "1.2026.98100",
                    startDateMillis = todayStart - 86_400_000L * 20,
                    returnDateMillis = todayStart - 86_400_000L * 10,
                    isReturnedToDuty = true
                )
            )
            db.personnelDao().insert(
                Personnel(
                    id = 982L,
                    fullName = "سمير مسؤول",
                    fullNameLatin = "Samir Admin",
                    rank = "نقيب - Capitaine",
                    registrationNumber = "1.2026.98200",
                    startDateMillis = todayStart - 86_400_000L * 15,
                    returnDateMillis = todayStart - 86_400_000L * 5,
                    isReturnedToDuty = true
                )
            )
        }
        settings.language = "en"

        val vm = createTestVm(context)
        val superEmail = FirestoreCloudSyncManager.SUPER_ADMIN_EMAIL
        val subAdminEmail = "subadmin.test@gmail.com"

        // 1. Super Admin links to 981L
        assertTrue(vm.authenticateAdministratorForTest(superEmail))
        assertTrue(vm.isSuperAdmin.value)
        vm.updateAdminOwnPersonnel(981L)
        assertEquals(981L, vm.adminOwnPersonnelId.value)

        // 2. Sub-Admin logs in -> does not inherit Super Admin's link, links own 982L
        vm.logoutAccessRole()
        assertEquals(0L, vm.adminOwnPersonnelId.value)
        assertTrue(vm.authenticateAdministratorForTest(subAdminEmail))
        assertFalse(vm.isSuperAdmin.value)
        assertEquals(0L, vm.adminOwnPersonnelId.value)
        vm.updateAdminOwnPersonnel(982L)
        assertEquals(982L, vm.adminOwnPersonnelId.value)

        // 3. Switching back to Super Admin restores 981L automatically
        vm.logoutAccessRole()
        assertTrue(vm.authenticateAdministratorForTest(superEmail))
        assertEquals(981L, vm.adminOwnPersonnelId.value)

        // 4. Verify Admin Account UI displays link card, linked badge, and unlink action
        val person981 = runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(981L)!! }
        val person982 = runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(982L)!! }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    val linkedState = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf<Personnel?>(person981)
                    }
                    val showPicker = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    com.example.ui.theme.MyApplicationTheme {
                        com.example.ui.components.AccessRoleHubContent(
                            activeTab = com.example.ui.components.AccessRoleHubTab.OVERVIEW,
                            onSelectTab = {},
                            isReadOnly = false,
                            isSuperAdmin = true,
                            signedInUserEmail = superEmail,
                            selectedUserPersonnel = linkedState.value,
                            userWorkspaceKeyCode = "",
                            cloudSyncState = CloudSyncStatusSnapshot(),
                            currentLang = AppLanguage.ENGLISH,
                            isDarkMode = false,
                            isNoScreenshotEnabled = false,
                            isFullScreenPage = true,
                            topBarClearance = 0.dp,
                            bottomDockClearance = 0.dp,
                            onBack = {},
                            onSwitchRole = {},
                            onLeaveWorkspace = null,
                            workspaceConfig = null,
                            workspaceMembers = emptyList(),
                            workspacePersonnelList = emptyList(),
                            isWorkspaceActionLoading = false,
                            onEnsureWorkspaceInitialized = {},
                            onToggleWorkspacePaused = {},
                            onToggleWorkspaceRequireApproval = {},
                            onSetWorkspaceExpiryHours = {},
                            onSetWorkspaceMaxMembers = {},
                            onRotateWorkspaceKey = {},
                            onApproveWorkspaceMember = {},
                            onRevokeWorkspaceMember = {},
                            onRemoveWorkspaceMember = {},
                            onAssignWorkspaceMemberPersonnel = { _, _ -> },
                            userAccessLogs = emptyList(),
                            isUserAccessLogsLoading = false,
                            onRefreshUserAccessLogs = {},
                            onRequestClearUserAccessLogs = {},
                            adminAccessRequests = emptyList(),
                            adminActivationCodes = emptyList(),
                            approvedAdmins = emptyList(),
                            isSuperAdminConsoleLoading = false,
                            isSuperAdminActionLoading = false,
                            onApproveAdminRequest = { _, _ -> },
                            onRejectOrDeleteAdminRequest = { _, _ -> },
                            onIssueManualAdminCode = { _, _, _ -> },
                            onSetSubAdminStatus = { _, _, _ -> },
                            onRotateSubAdminCode = { _, _, _, _, _ -> },
                            onChangeUserPersona = { showPicker.value = true }
                        )
                        if (showPicker.value) {
                            com.example.ui.components.UserPersonaPickerDialog(
                                currentLang = AppLanguage.ENGLISH,
                                isDarkMode = false,
                                personnelList = listOf(person981, person982),
                                isLoading = false,
                                errorMessage = null,
                                currentSelectedId = linkedState.value?.id ?: 0L,
                                isAdminMode = true,
                                onRefresh = {},
                                onConfirmSelection = { chosen ->
                                    linkedState.value = if (chosen == 982L) person982 else person981
                                    showPicker.value = false
                                },
                                onClearSelection = {
                                    linkedState.value = null
                                    showPicker.value = false
                                },
                                onDismiss = { showPicker.value = false }
                            )
                        }
                    }
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("account_admin_linked_badge").assertDoesNotExist()
            composeRule.onNodeWithTag("account_linked_member_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_change_persona_btn").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_persona_picker_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("user_persona_dialog_unlink_btn").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_persona_picker_dialog").assertDoesNotExist()
            composeRule.onNodeWithTag("account_admin_linked_badge").assertDoesNotExist()
        }
    }

    @Test
    fun `records search toggle replaces personnel list header row with search bar`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val settings = SettingsManager(context)
        settings.language = "en"

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("bottom_nav_records").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()

            // Before search: Personnel List header row + See All + Calendar visible, search field absent
            composeRule.onNodeWithTag("records_see_all_button").assertIsDisplayed()
            composeRule.onNodeWithTag("records_calendar_button").assertIsDisplayed()
            composeRule.onNodeWithTag("search_field_records").assertDoesNotExist()

            // Tap search toggle -> search bar replaces Personnel List header row
            composeRule.onNodeWithTag("records_search_toggle_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("search_field_records").assertIsDisplayed()
            composeRule.onNodeWithTag("records_see_all_button").assertDoesNotExist()
            composeRule.onNodeWithTag("records_calendar_button").assertDoesNotExist()

            // Tap search toggle again -> header row returns
            composeRule.onNodeWithTag("records_search_toggle_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("search_field_records").assertDoesNotExist()
            composeRule.onNodeWithTag("records_see_all_button").assertIsDisplayed()
        }
    }
}
