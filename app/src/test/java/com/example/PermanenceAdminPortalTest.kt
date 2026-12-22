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
class PermanenceAdminPortalTest : PermanenceAndRoleGateTestBase() {
    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `administrator can delete leave records with undo while user read-only mode blocks deletion`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val day = 86_400_000L
        val base = 1_760_000_000_000L
        val person = Personnel(
            id = 201L,
            fullName = "ياسين بن علي",
            fullNameLatin = "Yacine Benali",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-201",
            startDateMillis = base,
            returnDateMillis = base + 5 * day,
            isReturnedToDuty = false,
            leaveType = "عطلة سنوية"
        )
        val leave1 = LeaveRecord(
            id = 301L,
            personnelId = 201L,
            personnelName = "ياسين بن علي",
            personnelNameLatin = "Yacine Benali",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-201",
            leaveType = "عطلة سنوية",
            startDateMillis = base,
            returnDateMillis = base + 5 * day,
            durationDays = 6L,
            statusText = "جارية"
        )
        val leave2 = LeaveRecord(
            id = 302L,
            personnelId = 201L,
            personnelName = "ياسين بن علي",
            personnelNameLatin = "Yacine Benali",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-201",
            leaveType = "إجازة قصيرة",
            startDateMillis = base - 20 * day,
            returnDateMillis = base - 18 * day,
            durationDays = 3L,
            statusText = "مكتملة"
        )
        runBlocking {
            db.personnelDao().clearAll()
            db.personnelDao().insert(person)
            db.leaveRecordDao().insertAll(listOf(leave1, leave2))
        }

        val vm = createTestVm(context)

        // 1. USER role cannot delete any LeaveRecord
        vm.setRobolectricTestRole(AppAccessRole.USER)
        vm.deleteLeaveRecord(leave1)
        repeat(15) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val afterUserAttempt = runBlocking { db.leaveRecordDao().getAllLeavesOnce() }
        assertEquals(2, afterUserAttempt.size)

        // 2. ADMINISTRATOR role can delete LeaveRecord and updates linked personnel
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.deleteLeaveRecord(leave1)
        repeat(15) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val afterAdminDelete = runBlocking { db.leaveRecordDao().getAllLeavesOnce() }
        assertEquals(listOf(302L), afterAdminDelete.map { it.id })
        val updatedPerson = runBlocking { db.personnelDao().getPersonnelById(201L) }!!
        assertTrue(updatedPerson.isReturnedToDuty)
        assertEquals(0L, updatedPerson.startDateMillis)

        // 3. Undo restores the deleted LeaveRecord and previous personnel state
        vm.undo()
        repeat(15) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val afterUndo = runBlocking { db.leaveRecordDao().getAllLeavesOnce() }
        assertEquals(setOf(301L, 302L), afterUndo.map { it.id }.toSet())

        // 4. UI verification in RoomDatabaseScreen (Admin shows delete button & confirms; USER hides it)
        vm.setDynamicAnimationsEnabled(false)
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    RoomDatabaseScreen(
                        viewModel = vm,
                        onBack = {},
                        isReadOnly = false
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("room_tab_leaves").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("room_delete_leave_btn_302").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("delete_leave_confirm_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("delete_leave_confirm_button").performClick()
            composeRule.waitForIdle()
            repeat(15) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            val remainingIds = runBlocking { db.leaveRecordDao().getAllLeavesOnce() }.map { it.id }
            assertFalse(302L in remainingIds)

            // Also verify PersonnelLeaveHistoryDialog hides delete for USER and shows delete for Admin
            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelLeaveHistoryDialog(
                        personnel = person,
                        allLeaves = listOf(leave1),
                        onDismiss = {},
                        isReadOnly = true,
                        onDeleteRecord = null
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("delete_history_leave_btn_301").assertDoesNotExist()

            var deletedFromHistoryId = -1L
            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelLeaveHistoryDialog(
                        personnel = person,
                        allLeaves = listOf(leave1),
                        onDismiss = {},
                        isReadOnly = false,
                        onDeleteRecord = { deletedFromHistoryId = it.id }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("delete_history_leave_btn_301").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("delete_leave_confirm_button").performClick()
            composeRule.waitForIdle()
            assertEquals(301L, deletedFromHistoryId)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `role gate opens admin portal directly and AdminActivationGateScreen validates 16-char codes and requests`() {
        var openedAdminPortal = false
        var submittedAdminCode: String? = null
        var submittedWorkspaceRequest: String? = null

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    RoleGateScreen(
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = false,
                        animationsEnabled = false,
                        onLanguageChange = {},
                        onSelectUser = {},
                        onOpenAdminPortal = { openedAdminPortal = true }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertTrue("Clicking Administrator card button must open Admin Portal directly", openedAdminPortal)
            composeRule.onNodeWithTag("role_admin_password_field").assertDoesNotExist()

            scenario.onActivity { activity ->
                activity.setContent {
                    AdminActivationGateScreen(
                        currentLang = AppLanguage.ARABIC,
                        isDarkMode = false,
                        animationsEnabled = false,
                        signedInEmail = "sub.admin@gmail.com",
                        activationState = AdminActivationUiState(
                            phase = AdminActivationPhase.NEED_CODE_OR_REQUEST
                        ),
                        onBack = {},
                        onToggleTheme = {},
                        onLanguageChange = {},
                        onActivateCode = { submittedAdminCode = it },
                        onSubmitRequest = { submittedWorkspaceRequest = it },
                        onRefreshStatus = {},
                        onSignOut = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_activation_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_gate_code_field").performScrollTo().performTextInput("39vn6x7987ur3m79")
            composeRule.onNodeWithTag("admin_gate_activate_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("39VN-6X79-87UR-3M79", submittedAdminCode)

            composeRule.onNodeWithTag("admin_gate_workspace_field").performScrollTo().performTextInput("مكتب الوادي")
            composeRule.onNodeWithTag("admin_gate_request_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("مكتب الوادي", submittedWorkspaceRequest)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `user mode never exposes administrator gmail in access role button, access role page, or cloud sync card`() {
        val secretAdminEmail = "charfeddine23aa@gmail.com"
        val userPersonalEmail = "user.personal@gmail.com"
        val persona = Personnel(
            id = 601L,
            fullName = "سامي بن عيسى",
            fullNameLatin = "Sami Benaissa",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-601",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    com.example.ui.components.SideNavigationDrawerContent(
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = false,
                        lastUndo = null,
                        stats = com.example.ui.DashboardStats(total = 1),
                        onSelectLanguage = {},
                        onUndo = {},
                        onCheckNotifications = {},
                        onExportPdf = {},
                        onOpenBackup = {},
                        onOpenRoomDatabase = {},
                        onToggleTheme = {},
                        onOpenDeveloper = {},
                        onResetSampleData = {},
                        isReadOnly = true,
                        signedInUserEmail = userPersonalEmail,
                        selectedUserPersonnel = persona,
                        userWorkspaceKeyCode = "X7K9-M2P4",
                        isUserPersonaLocked = true,
                        workspaceConfig = com.example.cloud.WorkspaceActivationConfig(
                            keyCode = "X7K9-M2P4",
                            adminUid = "admin_uid_1",
                            adminEmail = secretAdminEmail,
                            workspaceTitle = "Alpha Unit"
                        ),
                        cloudSyncState = com.example.cloud.CloudSyncStatusSnapshot(
                            phase = com.example.cloud.CloudSyncPhase.SYNCED,
                            signedInEmail = userPersonalEmail,
                            isReadOnly = true
                        )
                    )
                }
            }
            composeRule.waitForIdle()

            // Access Role & Permissions button must NEVER show Admin Gmail in USER mode
            composeRule.onNodeWithTag("settings_nav_switch_role").performScrollTo().assertIsDisplayed()
            assertTrue(
                composeRule.onAllNodesWithText(secretAdminEmail, substring = true, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            )

            // Open Access Role & Permissions sub-page -> shows User's personal Google email & key, ZERO Admin Gmail
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_account_type_text").assertIsDisplayed()
            composeRule.onNodeWithText(userPersonalEmail, substring = true, useUnmergedTree = true).assertIsDisplayed()
            assertTrue(
                composeRule.onAllNodesWithText(secretAdminEmail, substring = true, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
            composeRule.onNodeWithTag("settings_subpage_back_button").assertDoesNotExist()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()

            // Open Backup & Cloud Sync sub-page -> ZERO Admin Gmail displayed
            composeRule.onNodeWithTag("settings_nav_backup_restore").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cloud_sync_status_card").assertIsDisplayed()
            assertTrue(
                composeRule.onAllNodesWithText(secretAdminEmail, substring = true, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `administrator personnel overview shows Add New Leave quick action tile instead of Room DB`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("action_btn_add_leave").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("action_btn_room_db").assertDoesNotExist()
            composeRule.onNodeWithTag("action_btn_add_leave").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_leave_dialog").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `personnel list view mode switcher displays and toggles across all 4 new luxurious view modes`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val person = Personnel(
            id = 701L,
            fullName = "كريم بن ناصر",
            fullNameLatin = "Karim Bennacer",
            rank = "نقيب - Capitaine",
            registrationNumber = "DZ-701",
            startDateMillis = System.currentTimeMillis() - 86_400_000L * 20,
            returnDateMillis = System.currentTimeMillis() - 86_400_000L * 10,
            isReturnedToDuty = true,
            wilaya = "16 - الجزائر - Alger"
        )
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(person)
        }

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("bottom_nav_records").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()

            // Tapping List View Modes button cycles modes directly without expanding/collapsing a selector bar
            composeRule.onNodeWithTag("view_mode_selector_bar").assertDoesNotExist()
            composeRule.onNodeWithTag("records_view_mode_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("view_mode_selector_bar").assertDoesNotExist()
            assertEquals(
                com.example.data.PersonnelViewMode.DETAILED_CARDS,
                SettingsManager(context).personnelViewMode
            )
            composeRule.onNodeWithTag("personnel_item_701").assertIsDisplayed()

            // 2. Luxury Glass Executive
            composeRule.onNodeWithTag("records_view_mode_button").performClick()
            composeRule.waitForIdle()
            assertEquals(
                com.example.data.PersonnelViewMode.GLASS_EXECUTIVE,
                SettingsManager(context).personnelViewMode
            )
            composeRule.onNodeWithTag("personnel_glass_card_701").assertIsDisplayed()

            // 3. Compact List
            composeRule.onNodeWithTag("records_view_mode_button").performClick()
            composeRule.waitForIdle()
            assertEquals(
                com.example.data.PersonnelViewMode.COMPACT_LIST,
                SettingsManager(context).personnelViewMode
            )
            composeRule.onNodeWithTag("personnel_compact_row_701").assertIsDisplayed()

            // 4. Readiness Timeline
            composeRule.onNodeWithTag("records_view_mode_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("personnel_timeline_card_701").assertIsDisplayed()
            assertEquals(
                com.example.data.PersonnelViewMode.TIMELINE_ROSTER,
                SettingsManager(context).personnelViewMode
            )

            // 5. Cycle back to Grid
            composeRule.onNodeWithTag("records_view_mode_button").performClick()
            composeRule.waitForIdle()
            assertEquals(
                com.example.data.PersonnelViewMode.GRID,
                SettingsManager(context).personnelViewMode
            )
            composeRule.onNodeWithTag("personnel_item_701").assertIsDisplayed()
        }
    }

    @Test
    fun `scheduling a future leave preserves active duty exposes upcoming filter and auto activates on departure date`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val twoDaysFromNow = todayStart + 86_400_000L * 2
        val fiveDaysFromNow = todayStart + 86_400_000L * 5
        val pastLeaveStart = todayStart - 86_400_000L * 30
        val pastLeaveReturn = todayStart - 86_400_000L * 20

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(
                    id = 801L,
                    fullName = "أنس بوزيدي",
                    rank = "عريف - Caporal",
                    registrationNumber = "FUT-801",
                    leaveType = "عطلة",
                    startDateMillis = pastLeaveStart,
                    returnDateMillis = pastLeaveReturn,
                    isReturnedToDuty = true
                )
            )
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        val collectorJob = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            launch { vm.upcomingScheduledLeavesMap.collect {} }
            launch { vm.filteredPersonnel.collect {} }
            launch { vm.notifications.collect {} }
            launch { vm.stats.collect {} }
        }
        try {
            // Schedule a future leave starting in 2 days (within 0..2 day approaching alert window)
            vm.grantNewLeaveWithType(
                personnelId = 801L,
                leaveType = "عطلة التخرج",
                startDateMillis = twoDaysFromNow,
                returnDateMillis = fiveDaysFromNow
            )

            var leavesFor801 = emptyList<LeaveRecord>()
            repeat(50) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                leavesFor801 = runBlocking(Dispatchers.IO) { db.leaveRecordDao().getAllLeavesOnce() }
                if (leavesFor801.isNotEmpty()) return@repeat
                Thread.sleep(30)
            }
            assertEquals(1, leavesFor801.size)

            // Personnel must remain ON_DUTY right now with unchanged historical start/return dates
            val personBeforeStart = runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(801L) }!!
            assertTrue(personBeforeStart.isReturnedToDuty)
            assertEquals(pastLeaveStart, personBeforeStart.startDateMillis)
            assertEquals(pastLeaveReturn, personBeforeStart.returnDateMillis)

            // upcomingScheduledLeavesMap, stats.scheduledUpcoming, SCHEDULED_FUTURE filter, and APPROACHING_START alert
            vm.selectedStatus.value = "SCHEDULED_FUTURE"
            var upcomingReady = false
            repeat(60) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val upcomingMap = vm.upcomingScheduledLeavesMap.value
                val filtered = vm.filteredPersonnel.value
                val notifs = vm.notifications.value
                val scheduledStat = vm.stats.value.scheduledUpcoming
                if (upcomingMap[801L]?.isNotEmpty() == true &&
                    filtered.any { it.id == 801L } &&
                    scheduledStat == 1 &&
                    notifs.any { it.type == "APPROACHING_START" && it.personnelId == 801L }
                ) {
                    upcomingReady = true
                    return@repeat
                }
                Thread.sleep(35)
            }
            assertTrue("Future scheduled leave must populate map, stats, filter, and approaching alert", upcomingReady)

            // Simulate time reaching the departure date -> scheduled non-short leave must auto-activate!
            vm.refreshDateSensitiveState(twoDaysFromNow)
            var activatedPerson: Personnel? = null
            repeat(60) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val candidate = runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(801L) }
                if (candidate != null && !candidate.isReturnedToDuty && candidate.leaveType == "عطلة التخرج") {
                    activatedPerson = candidate
                    return@repeat
                }
                Thread.sleep(35)
            }
            assertNotNull("Scheduled future leave must auto-activate on start date", activatedPerson)
            assertEquals(twoDaysFromNow, activatedPerson!!.startDateMillis)
            assertEquals(fiveDaysFromNow, activatedPerson!!.returnDateMillis)
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `permanence scheduler flags future leave short leave and graduation leave conflicts on weekdays and weekends`() {
        val roster = sampleRosterWithMixedRanks()
        val yearMonth = "2026-12"
        val dayTue = dateMillis(2026, Calendar.DECEMBER, 8)   // Tuesday (weekday)
        val dayThu = dateMillis(2026, Calendar.DECEMBER, 10)  // Thursday (weekend block start)
        val dayFri = dateMillis(2026, Calendar.DECEMBER, 11)  // Friday (weekend block)
        val daySat = dateMillis(2026, Calendar.DECEMBER, 12)  // Saturday (weekend block end)
        val daySun = dateMillis(2026, Calendar.DECEMBER, 13)  // Sunday (weekday)

        val assignments = listOf(
            PermanenceAssignment(yearMonth = yearMonth, dayOfMonth = 8, dateMillis = dayTue, dayOfWeek = Calendar.TUESDAY, isWeekendDay = false, personnelId = 1L),
            PermanenceAssignment(yearMonth = yearMonth, dayOfMonth = 10, dateMillis = dayThu, dayOfWeek = Calendar.THURSDAY, isWeekendDay = true, weekendGroupId = "2026-12-10", personnelId = 2L),
            PermanenceAssignment(yearMonth = yearMonth, dayOfMonth = 11, dateMillis = dayFri, dayOfWeek = Calendar.FRIDAY, isWeekendDay = true, weekendGroupId = "2026-12-10", personnelId = 2L),
            PermanenceAssignment(yearMonth = yearMonth, dayOfMonth = 12, dateMillis = daySat, dayOfWeek = Calendar.SATURDAY, isWeekendDay = true, weekendGroupId = "2026-12-10", personnelId = 2L),
            PermanenceAssignment(yearMonth = yearMonth, dayOfMonth = 13, dateMillis = daySun, dayOfWeek = Calendar.SUNDAY, isWeekendDay = false, personnelId = 3L)
        )

        val leaves = listOf(
            // Person 1L has future short leave on Tue Dec 8 (inclusive 1 day)
            LeaveRecord(
                id = 901L, personnelId = 1L, personnelName = roster[0].fullName, rank = roster[0].rank,
                registrationNumber = roster[0].registrationNumber, leaveType = "إجازة قصيرة",
                startDateMillis = dayTue, returnDateMillis = dayTue, durationDays = 1L, statusText = "مجدولة"
            ),
            // Person 2L has graduation leave across Fri & Sat (returns Sun Dec 13)
            LeaveRecord(
                id = 902L, personnelId = 2L, personnelName = roster[1].fullName, rank = roster[1].rank,
                registrationNumber = roster[1].registrationNumber, leaveType = "عطلة التخرج",
                startDateMillis = dayFri, returnDateMillis = daySun, durationDays = 2L, statusText = "مجدولة"
            ),
            // Person 3L has regular إجازة on Sun Dec 13
            LeaveRecord(
                id = 903L, personnelId = 3L, personnelName = roster[2].fullName, rank = roster[2].rank,
                registrationNumber = roster[2].registrationNumber, leaveType = "إجازة",
                startDateMillis = daySun, returnDateMillis = daySun, durationDays = 1L, statusText = "مجدولة"
            )
        )

        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = yearMonth,
            monthAssignments = assignments,
            allPersonnel = roster,
            allLeaves = leaves,
            historicalAssignments = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1)
        )

        val eval8 = summary.dayEvaluations.first { it.dayOfMonth == 8 }
        val eval10 = summary.dayEvaluations.first { it.dayOfMonth == 10 }
        val eval11 = summary.dayEvaluations.first { it.dayOfMonth == 11 }
        val eval12 = summary.dayEvaluations.first { it.dayOfMonth == 12 }
        val eval13 = summary.dayEvaluations.first { it.dayOfMonth == 13 }

        assertTrue(eval8.hasLeaveConflict)
        assertEquals("إجازة قصيرة", eval8.conflictingLeave?.leaveType)
        assertFalse(eval10.hasLeaveConflict)
        assertTrue(eval11.hasLeaveConflict)
        assertEquals("عطلة التخرج", eval11.conflictingLeave?.leaveType)
        assertTrue(eval12.hasLeaveConflict)
        assertEquals("عطلة التخرج", eval12.conflictingLeave?.leaveType)
        assertTrue(eval13.hasLeaveConflict)
        assertEquals("إجازة", eval13.conflictingLeave?.leaveType)
        assertEquals(4, summary.conflicts.size)
    }
}
