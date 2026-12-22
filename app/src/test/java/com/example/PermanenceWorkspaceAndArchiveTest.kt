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
class PermanenceWorkspaceAndArchiveTest : PermanenceAndRoleGateTestBase() {
    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `WorkspaceKeyManagementContent minimal hub navigates via buttons to dedicated sub-pages without accordions`() {
        var pausedToggled = false
        var approvalToggled = false
        var expirySelected = -1L
        var maxCapSelected = -1
        var rotatedRevokeAll: Boolean? = null
        var assignedPair: Pair<String, Long>? = null

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent {
                    com.example.ui.components.WorkspaceKeyManagementContent(
                        workspaceConfig = com.example.cloud.WorkspaceActivationConfig(
                            keyCode = "39VK-3X79",
                            adminUid = "admin_1",
                            adminEmail = "admin@gmail.com",
                            paused = false,
                            requireApproval = false,
                            maxMembers = 15,
                            activeMembersCount = 3,
                            keyEpoch = 2
                        ),
                        members = listOf(
                            com.example.cloud.WorkspaceMember(
                                memberUid = "m1",
                                displayName = "Charfeddine Ka",
                                email = "charfeddine23aa@gmail.com",
                                deviceInfo = "samsung SM-S918B",
                                status = com.example.cloud.WorkspaceMemberStatus.APPROVED,
                                lastActiveAtMillis = 1700000000000L
                            ),
                            com.example.cloud.WorkspaceMember(
                                memberUid = "m2",
                                displayName = "Amine Benali",
                                email = "amine@gmail.com",
                                deviceInfo = "Pixel 9",
                                status = com.example.cloud.WorkspaceMemberStatus.REVOKED
                            ),
                            com.example.cloud.WorkspaceMember(
                                memberUid = "m3",
                                displayName = "Youssef Karim",
                                email = "youssef@gmail.com",
                                deviceInfo = "Galaxy A55",
                                status = com.example.cloud.WorkspaceMemberStatus.PENDING
                            )
                        ),
                        allPersonnel = listOf(
                            Personnel(
                                id = 44L,
                                fullName = "كريم بن علي",
                                rank = "عريف أول - Caporal-chef",
                                registrationNumber = "MAT-044",
                                leaveType = "عطلة",
                                startDateMillis = 1700000000000L,
                                returnDateMillis = 1700864000000L,
                                isReturnedToDuty = true
                            )
                        ),
                        isLoading = false,
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = true,
                        embeddedInHub = true,
                        onBack = {},
                        onEnsureInitialized = {},
                        onTogglePaused = { pausedToggled = true },
                        onToggleRequireApproval = { approvalToggled = true },
                        onSetExpiryHours = { expirySelected = it },
                        onSetMaxMembers = { maxCapSelected = it },
                        onRotateKey = { rotatedRevokeAll = it },
                        onApproveMember = {},
                        onRevokeMember = {},
                        onRemoveMember = {},
                        onAssignMemberPersonnel = { uid, pid -> assignedPair = uid to pid }
                    )
                }
            }
            composeRule.waitForIdle()

            // Minimal HOME shows hero QR card + 4 clean navigation buttons, zero inline key code/controls/members/accordions
            composeRule.onNodeWithTag("workspace_key_hero_card").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_qr_code").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_key_code_text").assertDoesNotExist()
            composeRule.onNodeWithTag("workspace_nav_qr_key").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_nav_controls").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_nav_members").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_nav_pending").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_controls_toggle").assertDoesNotExist()
            composeRule.onNodeWithTag("workspace_pause_switch").assertDoesNotExist()
            composeRule.onNodeWithTag("workspace_member_card_m1").assertDoesNotExist()

            // 1. Navigate to Key & Rotation -> key code displayed without duplicate QR -> rotate & return
            composeRule.onNodeWithTag("workspace_nav_qr_key").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_qr_key").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_key_code_text").assertTextContains("39VK-3X79")
            composeRule.onNodeWithTag("workspace_qr_code").assertDoesNotExist()
            composeRule.onNodeWithTag("workspace_rotate_key_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_rotate_key").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_rotate_keep_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(false, rotatedRevokeAll)
            composeRule.onNodeWithTag("workspace_subpage_qr_key").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_subpage_back_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_nav_controls").assertIsDisplayed()

            // 2. Navigate to Controls sub-page -> interact with switches, expiry, and capacity
            composeRule.onNodeWithTag("workspace_nav_controls").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_controls").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_pause_switch").performScrollTo().assertIsOff().performClick()
            composeRule.onNodeWithTag("workspace_approval_switch").performScrollTo().assertIsOff().performClick()
            composeRule.onNodeWithTag("workspace_expiry_168h").performScrollTo().performClick()
            composeRule.onNodeWithTag("workspace_cap_30").performScrollTo().performClick()
            assertTrue(pausedToggled)
            assertTrue(approvalToggled)
            assertEquals(168L, expirySelected)
            assertEquals(30, maxCapSelected)
            composeRule.onNodeWithTag("workspace_subpage_back_btn").performClick()
            composeRule.waitForIdle()

            // 3. Navigate to Members sub-page -> search & navigate to Bind Personnel page -> select -> back
            composeRule.onNodeWithTag("workspace_nav_members").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_members").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_member_card_m1").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_members_search_field").performScrollTo().performTextInput("Amine")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_member_card_m2").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_member_card_m1").assertDoesNotExist()
            composeRule.onNodeWithTag("workspace_bind_persona_m2").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_bind_persona").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_bind_option_44").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("m2" to 44L, assignedPair)
            composeRule.onNodeWithTag("workspace_subpage_members").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_subpage_back_btn").performClick()
            composeRule.waitForIdle()

            // 4. Navigate to Pending Requests sub-page & test BackHandler return to HOME
            composeRule.onNodeWithTag("workspace_nav_pending").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_subpage_pending").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_member_card_m3").performScrollTo().assertIsDisplayed()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("workspace_key_hero_card").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_subpage_pending").assertDoesNotExist()
        } finally {
            scenario.close()
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `scheduled leave confirmation starts official countdown immediately with undo and preserves read-only guard`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val futureStart = todayStart + 86_400_000L * 5
        val futureReturn = todayStart + 86_400_000L * 10
        val shortFutureStart = todayStart + 86_400_000L * 3
        val shortFutureReturn = todayStart + 86_400_000L * 5

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(
                    id = 951L,
                    fullName = "نسيم مؤكد",
                    rank = "رقيب - Sergent",
                    registrationNumber = "CNF-951",
                    leaveType = "عطلة",
                    startDateMillis = todayStart - 86_400_000L * 30,
                    returnDateMillis = todayStart - 86_400_000L * 20,
                    isReturnedToDuty = true
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 952L,
                    personnelId = 951L,
                    personnelName = "نسيم مؤكد",
                    rank = "رقيب - Sergent",
                    registrationNumber = "CNF-951",
                    leaveType = "عطلة التخرج",
                    startDateMillis = futureStart,
                    returnDateMillis = futureReturn,
                    durationDays = 5L,
                    statusText = "مجدولة"
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 953L,
                    personnelId = 951L,
                    personnelName = "نسيم مؤكد",
                    rank = "رقيب - Sergent",
                    registrationNumber = "CNF-951",
                    leaveType = "رخصة 48 ساعة",
                    startDateMillis = shortFutureStart,
                    returnDateMillis = shortFutureReturn,
                    durationDays = 2L,
                    statusText = "مجدولة"
                )
            )
        }

        // 1. User (read-only) must NOT see confirm button in ScheduledLeavesDialog
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("action_btn_scheduled_leaves").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("action_btn_scheduled_leaves").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("scheduled_leave_item_952").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leave_confirm_952").assertDoesNotExist()
            composeRule.onNodeWithTag("scheduled_leaves_close_btn").performClick()
            composeRule.waitForIdle()
        }

        // 2. Admin can confirm future leave -> starts today (preserving 5-day span) & supports Undo
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("action_btn_scheduled_leaves").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("action_btn_scheduled_leaves").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("scheduled_leave_confirm_952").assertIsDisplayed().performClick()
            composeRule.waitUntil(timeoutMillis = 4_000L) {
                composeRule.onAllNodesWithTag("scheduled_leave_item_952").fetchSemanticsNodes().isEmpty()
            }

            // Standard leave is now officially active starting today with same 5-day span
            val updatedPerson = runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(951L) }!!
            val updatedLeave = runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 952L } }
            assertFalse(updatedPerson.isReturnedToDuty)
            assertEquals("عطلة التخرج", updatedPerson.leaveType)
            assertEquals(todayStart, Personnel.toStartOfDay(updatedPerson.startDateMillis))
            assertEquals(5L, (Personnel.toStartOfDay(updatedPerson.returnDateMillis) - Personnel.toStartOfDay(updatedPerson.startDateMillis) + 43_200_000L) / 86_400_000L)
            assertEquals(todayStart, Personnel.toStartOfDay(updatedLeave.startDateMillis))
            assertEquals(Personnel.inclusiveLeaveDays(updatedLeave.startDateMillis, updatedLeave.returnDateMillis), updatedLeave.durationDays)

            // Confirming short future leave 953 starts its official countdown today without clobbering primary leave status
            composeRule.onNodeWithTag("scheduled_leave_confirm_953").assertIsDisplayed().performClick()
            composeRule.waitUntil(timeoutMillis = 4_000L) {
                composeRule.onAllNodesWithTag("scheduled_leave_item_953").fetchSemanticsNodes().isEmpty()
            }
            val updatedShort = runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 953L } }
            assertEquals(todayStart, Personnel.toStartOfDay(updatedShort.startDateMillis))
            assertEquals(Personnel.inclusiveLeaveDays(updatedShort.startDateMillis, updatedShort.returnDateMillis), updatedShort.durationDays)
        }

        // 3. ViewModel undo restores future scheduled dates cleanly
        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        val shortRec = runBlocking(Dispatchers.IO) {
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 954L,
                    personnelId = 951L,
                    personnelName = "نسيم مؤكد",
                    rank = "رقيب - Sergent",
                    registrationNumber = "CNF-951",
                    leaveType = "عطلة التخرج",
                    startDateMillis = futureStart,
                    returnDateMillis = futureReturn,
                    durationDays = 5L,
                    statusText = "مجدولة"
                )
            )
            db.personnelDao().update(
                db.personnelDao().getPersonnelById(951L)!!.copy(
                    isReturnedToDuty = true,
                    startDateMillis = todayStart - 86_400_000L * 30,
                    returnDateMillis = todayStart - 86_400_000L * 20
                )
            )
            db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 954L }
        }
        vm.confirmScheduledLeaveAndStartOfficialCount(shortRec)
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 954L } }
            if (Personnel.toStartOfDay(cur.startDateMillis) == todayStart) return@repeat
            Thread.sleep(25)
        }
        assertEquals(todayStart, Personnel.toStartOfDay(runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 954L } }.startDateMillis))
        vm.undo()
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 954L } }
            if (Personnel.toStartOfDay(cur.startDateMillis) == futureStart) return@repeat
            Thread.sleep(25)
        }
        assertEquals(futureStart, Personnel.toStartOfDay(runBlocking(Dispatchers.IO) { db.leaveRecordDao().getLeavesForPersonnel(951L).first().first { it.id == 954L } }.startDateMillis))
        assertTrue(runBlocking(Dispatchers.IO) { db.personnelDao().getPersonnelById(951L) }!!.isReturnedToDuty)
    }

    @Test
    fun `PersonnelDetailScreen and PersonnelLeaveHistoryDialog confirm scheduled leave triggers callback for Admin only`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val futureStart = todayStart + 86_400_000L * 6
        val futureReturn = todayStart + 86_400_000L * 10
        val person = Personnel(
            id = 961L,
            fullName = "بلال تفاصيل",
            rank = "رقيب - Sergent",
            registrationNumber = "DET-961",
            startDateMillis = todayStart - 86_400_000L * 20,
            returnDateMillis = todayStart - 86_400_000L * 10,
            isReturnedToDuty = true
        )
        val scheduledRec = LeaveRecord(
            id = 962L,
            personnelId = 961L,
            personnelName = person.fullName,
            rank = person.rank,
            registrationNumber = person.registrationNumber,
            leaveType = "عطلة التخرج",
            startDateMillis = futureStart,
            returnDateMillis = futureReturn,
            durationDays = 4L,
            statusText = "مجدولة"
        )

        var confirmedFromDetail: LeaveRecord? = null
        var confirmedFromHistory: LeaveRecord? = null

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelDetailScreen(
                        personnel = person,
                        dutyThresholdDays = 30,
                        effectiveDaysSinceDuty = 10L,
                        lastShortLeaveInfo = null,
                        leaveRecordsCount = 1,
                        isDarkMode = false,
                        currentLang = AppLanguage.ARABIC,
                        isReadOnly = false,
                        onBack = {},
                        onConfirmDuty = {},
                        onEdit = {},
                        onDelete = {},
                        onViewHistory = {},
                        upcomingScheduledLeaves = listOf(scheduledRec),
                        onConfirmScheduledLeave = { confirmedFromDetail = it }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("personnel_detail_scroll").performScrollToNode(hasTestTag("personnel_upcoming_confirm_962"))
            composeRule.onNodeWithTag("personnel_upcoming_confirm_962").assertIsDisplayed().performClick()
            assertEquals(962L, confirmedFromDetail?.id)

            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelLeaveHistoryDialog(
                        personnel = person,
                        allLeaves = listOf(scheduledRec),
                        onDismiss = {},
                        isDarkMode = false,
                        currentLang = AppLanguage.ARABIC,
                        isReadOnly = false,
                        onConfirmScheduledLeave = { confirmedFromHistory = it }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("confirm_history_leave_btn_962").performScrollTo().assertIsDisplayed().performClick()
            assertEquals(962L, confirmedFromHistory?.id)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `Permanence Calendar moves past weekdays to Archive via top button while keeping active weekend until all weekend days complete`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
            val rows = PermanenceScheduler.generateSchedule(
                yearMonth = "2026-12",
                allPersonnel = roster,
                allLeaves = emptyList(),
                todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
                customOrderIds = listOf(1L, 2L, 3L, 4L)
            )
            db.permanenceDao().replaceMonthAssignments("2026-12", rows)
        }

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.setDynamicAnimationsEnabled(false)
        // Set today to Friday Dec 11, 2026:
        // - Past weekdays (1, 2, 6, 7, 8, 9) and completed W1 (3-5) MUST be archived.
        // - Active weekend W2 (Thu 10, Fri 11, Sat 12) has NOT finished Saturday 12 yet -> MUST remain in active Calendar!
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 11))
        vm.selectPermanenceMonth("2026-12")
        val collector = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            vm.permanenceMonthSummary.collect {}
        }
        repeat(50) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (vm.permanenceMonthSummary.value.totalAssignedDays == 31) return@repeat
            Thread.sleep(30)
        }

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        try {
            ActivityScenario.launch<MainActivity>(adminIntent).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.example.ui.theme.LocalAnimationsEnabled provides false
                        ) {
                            PermanenceScreen(
                                viewModel = vm,
                                onBack = {},
                                isReadOnly = false
                            )
                        }
                    }
                }
                composeRule.waitForIdle()

                // Completed past weekdays/weekends removed from active Calendar
                composeRule.onNodeWithTag("permanence_day_cell_1").assertDoesNotExist()
                composeRule.onNodeWithTag("permanence_weekend_card_3").assertDoesNotExist()
                composeRule.onNodeWithTag("permanence_day_cell_8").assertDoesNotExist()

                // Incomplete weekend W2 (Thu 10 - Sat 12) stays in active Calendar on Fri 11
                composeRule.onNodeWithTag("permanence_weekend_card_10").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_day_cell_13").performScrollTo().assertIsDisplayed()

                // Top "previous months" button opens Archive page with past weekdays & completed W1
                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_prev_month_btn"))
                composeRule.onNodeWithTag("permanence_prev_month_btn").performClick()
                composeRule.waitForIdle()

                composeRule.onNodeWithTag("permanence_archive_page").assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_archive_day_1").assertExists()
                composeRule.onNodeWithTag("permanence_archive_weekend_3").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_archive_day_8").performScrollTo().assertIsDisplayed()
                // Incomplete weekend W2 must NOT be in Archive yet
                composeRule.onNodeWithTag("permanence_archive_weekend_10").assertDoesNotExist()

                // Navigate back to active Calendar
                composeRule.onNodeWithTag("permanence_archive_back_btn").performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_weekend_card_10").performScrollTo().assertIsDisplayed()

                // On Saturday Dec 12 (person still serving last day of W2), W2 STILL must not disappear from Calendar
                vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 12))
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_weekend_card_10").performScrollTo().assertIsDisplayed()

                // Once Sunday Dec 13 arrives (person completed ALL days Thu-Fri-Sat of W2), W2 moves to Archive
                vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 13))
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_weekend_card_10").assertDoesNotExist()
                composeRule.onNodeWithTag("permanence_day_cell_13").performScrollTo().assertIsDisplayed()

                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_prev_month_btn"))
                composeRule.onNodeWithTag("permanence_prev_month_btn").performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_archive_weekend_10").performScrollTo().assertIsDisplayed()
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `permanence schedule remains immutable during background personnel or non-conflicting updates`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val initialRoster = sampleRosterWithMixedRanks().filter { it.id <= 4L }

        val originalRows = runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            initialRoster.forEach { db.personnelDao().insert(it) }
            val rows = PermanenceScheduler.generateSchedule(
                yearMonth = "2026-12",
                allPersonnel = initialRoster,
                allLeaves = emptyList(),
                todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
                customOrderIds = listOf(1L, 2L, 3L, 4L)
            )
            db.permanenceDao().replaceMonthAssignments("2026-12", rows)
            rows
        }

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 5))
        vm.selectPermanenceMonth("2026-12")
        val collector = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            vm.permanenceMonthSummary.collect {}
        }
        try {
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.permanenceMonthSummary.value.totalAssignedDays == 31) return@repeat
                Thread.sleep(25)
            }

            // Simulate background roster update: add 5th and 6th eligible personnel + update existing member notes
            runBlocking(Dispatchers.IO) {
                sampleRosterWithMixedRanks().filter { it.id in 5L..6L }.forEach {
                    db.personnelDao().insert(it)
                }
                db.personnelDao().update(initialRoster.first().copy(notes = "updated profile"))
            }
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.allPersonnel.value.size >= 6) return@repeat
                Thread.sleep(25)
            }
            // Give auto-sync coroutine time to settle if it would try to run
            repeat(20) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }

            val storedAfter = runBlocking(Dispatchers.IO) {
                db.permanenceDao().getAssignmentsForMonthOnce("2026-12").sortedBy { it.dayOfMonth }
            }
            assertEquals(originalRows.size, storedAfter.size)
            assertEquals(
                originalRows.sortedBy { it.dayOfMonth }.map { it.dayOfMonth to it.personnelId },
                storedAfter.map { it.dayOfMonth to it.personnelId }
            )
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `pullToRefreshPermanenceByOrder updates upcoming unlocked slots by order while preserving elapsed and locked days`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }

        val seededRows = runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
            val rows = PermanenceScheduler.generateSchedule(
                yearMonth = "2026-12",
                allPersonnel = roster,
                allLeaves = emptyList(),
                todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
                customOrderIds = listOf(1L, 2L, 3L, 4L)
            ).map { row ->
                // Lock future weekday Dec 15 with personnel 4L
                if (row.dayOfMonth == 15) row.copy(personnelId = 4L, isLocked = true) else row
            }
            db.permanenceDao().replaceMonthAssignments("2026-12", rows)
            rows
        }

        SettingsManager(context).permanenceCustomOrderIds = listOf(4L, 3L, 2L, 1L)

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 14))
        vm.selectPermanenceMonth("2026-12")
        val collector = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            vm.permanenceMonthSummary.collect {}
        }
        try {
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.permanenceMonthSummary.value.totalAssignedDays == 31) return@repeat
                Thread.sleep(25)
            }

            // Reversed order saved in settings
            vm.updatePermanenceCustomOrder(listOf(4L, 3L, 2L, 1L))
            var refreshedOk = false
            vm.pullToRefreshPermanenceByOrder { refreshedOk = it }
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (refreshedOk && !vm.isPermanenceRefreshing.value) return@repeat
                Thread.sleep(25)
            }
            assertTrue(refreshedOk)

            val updated = runBlocking(Dispatchers.IO) {
                db.permanenceDao().getAssignmentsForMonthOnce("2026-12").associateBy { it.dayOfMonth }
            }
            // All elapsed days before Dec 14 stay identical to seededRows
            for (d in 1..13) {
                assertEquals(
                    seededRows.first { it.dayOfMonth == d }.personnelId,
                    updated[d]?.personnelId
                )
            }
            // Locked day Dec 15 remains locked on 4L
            assertEquals(4L, updated[15]?.personnelId)
            assertTrue(updated[15]?.isLocked == true)
            // First upcoming unlocked weekday Dec 14 follows the new custom order head (4L or next non-adjacent after Dec 13)
            val futureIds = (14..31).mapNotNull { updated[it]?.personnelId }.toSet()
            assertTrue(futureIds.containsAll(setOf(1L, 2L, 3L, 4L)))
        } finally {
            collector.cancel()
        }
    }
}
