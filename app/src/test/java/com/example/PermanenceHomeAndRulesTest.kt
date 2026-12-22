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
class PermanenceHomeAndRulesTest : PermanenceAndRoleGateTestBase() {
    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `quick actions follow exact order and Scheduled Leaves respects view-only User and full-control Admin`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val futureStart = todayStart + 86_400_000L * 4
        val futureReturn = todayStart + 86_400_000L * 8

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(
                    id = 921L,
                    fullName = "فؤاد مجدول",
                    rank = "رقيب - Sergent",
                    registrationNumber = "SCH-921",
                    startDateMillis = todayStart - 86_400_000L * 30,
                    returnDateMillis = todayStart - 86_400_000L * 20,
                    isReturnedToDuty = true
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 922L,
                    personnelId = 921L,
                    personnelName = "فؤاد مجدول",
                    rank = "رقيب - Sergent",
                    registrationNumber = "SCH-921",
                    leaveType = "عطلة التخرج",
                    startDateMillis = futureStart,
                    returnDateMillis = futureReturn,
                    durationDays = 4L,
                    statusText = "مجدولة"
                )
            )
        }

        // 1. User (View-Only) mode: Calendar -> Scheduled Leaves -> Urgent Alerts visible; dialog shows entry without add/delete controls
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("action_btn_scheduled_leaves").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("action_btn_calendar").assertIsDisplayed()
            val userCalBounds = composeRule.onNodeWithTag("action_btn_calendar").fetchSemanticsNode().boundsInRoot
            val userSchedBounds = composeRule.onNodeWithTag("action_btn_scheduled_leaves").fetchSemanticsNode().boundsInRoot
            assertTrue("Calendar precedes Scheduled Leaves in User mode", userCalBounds.left > userSchedBounds.left)
            composeRule.onNodeWithTag("action_btn_add_personnel").assertDoesNotExist()
            composeRule.onNodeWithTag("action_btn_add_leave").assertDoesNotExist()
            composeRule.onNodeWithTag("action_btn_scheduled_leaves").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("scheduled_leaves_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leaves_readonly_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leave_item_922").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leaves_add_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("scheduled_leave_delete_922").assertDoesNotExist()
            composeRule.onNodeWithTag("scheduled_leaves_close_btn").performClick()
            composeRule.waitForIdle()
        }

        // 2. Administrator mode: all 5 Quick Actions appear in ONE horizontally swipeable row
        //    with narrower width and exact order: Calendar -> Add person -> Add New Leave -> Scheduled Leaves -> Urgent alerts
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("action_btn_add_personnel").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("home_menu_shortcut_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("home_tab_overview_pill").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_analytics_button").assertIsDisplayed()
            composeRule.onNodeWithTag("home_tab_duty_pill").assertIsDisplayed()
            composeRule.onNodeWithTag("home_progress_section_title").assertDoesNotExist()
            composeRule.onNodeWithTag("home_progress_summary_card").assertDoesNotExist()

            val scrollRowBounds = composeRule.onNodeWithTag("quick_actions_scroll_row").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val calendarBounds = composeRule.onNodeWithTag("action_btn_calendar").fetchSemanticsNode().boundsInRoot
            val addPersonBounds = composeRule.onNodeWithTag("action_btn_add_personnel").fetchSemanticsNode().boundsInRoot
            val addLeaveBounds = composeRule.onNodeWithTag("action_btn_add_leave").fetchSemanticsNode().boundsInRoot

            // Visible leading tiles share the exact same horizontal row and compact width
            assertTrue("All quick actions must share one row", kotlin.math.abs(calendarBounds.top - addPersonBounds.top) <= 2f)
            assertTrue("All quick actions must share one row", kotlin.math.abs(addPersonBounds.top - addLeaveBounds.top) <= 2f)
            assertTrue("Quick action width must be compact", calendarBounds.width < scrollRowBounds.width * 0.42f)
            // Arabic RTL horizontal order: Calendar (rightmost/first) -> Add person -> Add New Leave -> Scheduled Leaves -> Urgent alerts (leftmost)
            assertTrue("Calendar precedes Add person", calendarBounds.left > addPersonBounds.left)
            assertTrue("Add person precedes Add New Leave", addPersonBounds.left > addLeaveBounds.left)

            composeRule.onNodeWithTag("action_btn_scheduled_leaves").performScrollTo().assertIsDisplayed()
            val scheduledBoundsAfterScroll = composeRule.onNodeWithTag("action_btn_scheduled_leaves").fetchSemanticsNode().boundsInRoot
            assertTrue("Scheduled Leaves shares the same horizontal row", kotlin.math.abs(calendarBounds.top - scheduledBoundsAfterScroll.top) <= 2f)

            composeRule.onNodeWithTag("action_btn_urgent_alerts").performScrollTo().assertIsDisplayed()
            val urgentBoundsAfterScroll = composeRule.onNodeWithTag("action_btn_urgent_alerts").fetchSemanticsNode().boundsInRoot
            assertTrue("Urgent alerts shares the same horizontal row", kotlin.math.abs(calendarBounds.top - urgentBoundsAfterScroll.top) <= 2f)
            val scheduledDuringUrgent = composeRule.onNodeWithTag("action_btn_scheduled_leaves").fetchSemanticsNode().boundsInRoot
            assertTrue("Scheduled Leaves precedes Urgent alerts", scheduledDuringUrgent.left > urgentBoundsAfterScroll.left)

            // Scroll back to Calendar (first quick action) and open PersonnelDirectoryCalendarDialog
            composeRule.onNodeWithTag("action_btn_calendar").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("directory_calendar_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("directory_calendar_close").performClick()
            composeRule.waitForIdle()

            // Scroll/swipe to Scheduled Leaves and open dialog as Admin -> full controls visible (Add + Delete)
            composeRule.onNodeWithTag("action_btn_scheduled_leaves").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("scheduled_leaves_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leaves_readonly_banner").assertDoesNotExist()
            composeRule.onNodeWithTag("scheduled_leave_item_922").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leaves_add_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("scheduled_leave_delete_922").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 4_000L) {
                composeRule.onAllNodesWithTag("scheduled_leave_item_922").fetchSemanticsNodes().isEmpty()
            }
            composeRule.onNodeWithTag("scheduled_leaves_empty_state").assertIsDisplayed()
        }
    }

    @Test
    fun `home greeting places name below greeting avatar opens account profile and records top bar matches height`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val settings = SettingsManager(context)
        settings.language = "en"
        settings.userSettings.language = "en"
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(
                    id = 941L,
                    fullName = "سامي حساب",
                    fullNameLatin = "Sami Account",
                    rank = "رقيب - Sergent",
                    registrationNumber = "ACC-941",
                    startDateMillis = todayStart - 86_400_000L * 15,
                    returnDateMillis = todayStart - 86_400_000L * 5,
                    isReturnedToDuty = true
                )
            )
        }
        settings.userSettings.selectedUserPersonnelId = 941L

        // 1. User Mode: greeting above user name, avatar opens read-only Account Profile without admin email, Records TopBar matches Home height & displays Respite below Personnel Directory
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("dashboard_user_name_text").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("home_menu_shortcut_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("dashboard_role_pill").assertDoesNotExist()

            val greetingBounds = composeRule.onNodeWithTag("dashboard_greeting_text").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val userNameBounds = composeRule.onNodeWithTag("dashboard_user_name_text").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Expected user name (${userNameBounds.top}) directly and closely below greeting (${greetingBounds.bottom})",
                userNameBounds.top >= greetingBounds.bottom - 2f &&
                    (userNameBounds.top - greetingBounds.bottom) <= 40f
            )

            val homeTopBarHeight = composeRule.onNodeWithTag("top_bar_glass_capsule").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.height

            // Verify avatar container is enlarged (>= 54dp) and tapping opens Account page with Account Information
            val avatarNode = composeRule.onNodeWithTag("home_account_avatar_btn").assertIsDisplayed()
            val avatarWidthDp = avatarNode.fetchSemanticsNode().boundsInRoot.width / context.resources.displayMetrics.density
            assertTrue("Expected enlarged home avatar container (>= 54dp), got $avatarWidthDp", avatarWidthDp >= 54f)

            avatarNode.performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("account_profile_hero_card").assertIsDisplayed()
            composeRule.onNodeWithTag("account_readonly_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("account_email_value").assertDoesNotExist()
            composeRule.onNodeWithTag("account_sync_now_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("account_linked_member_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_change_persona_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_sync_security_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_logout_btn").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("bottom_nav_dashboard").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("dashboard_lazy_column").assertIsDisplayed()

            // Navigate to Personnel Directory -> check TopBar height matches Home & displays Respite below Personnel Directory
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("personnel_hero_header").assertIsDisplayed()
            val recordsTopBarHeight = composeRule.onNodeWithTag("top_bar_glass_capsule").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.height
            assertTrue(
                "Expected Personnel Directory top bar height ($recordsTopBarHeight) to match Home ($homeTopBarHeight)",
                kotlin.math.abs(recordsTopBarHeight - homeTopBarHeight) <= 4f
            )
            val dirSubtitleBounds = composeRule.onNodeWithText("Personnel Directory").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val dirAppTitleBounds = composeRule.onNodeWithText("Respite").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Expected app title Respite (${dirAppTitleBounds.top}) below Personnel Directory (${dirSubtitleBounds.bottom})",
                dirAppTitleBounds.top >= dirSubtitleBounds.bottom - 2f
            )
        }

        // 2. Administrator Mode: Account page shows Admin identity, email row & sync card without read-only banner
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("home_account_avatar_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("home_account_avatar_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("account_email_value").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_sync_security_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_readonly_banner").assertDoesNotExist()
        }

        settings.language = "ar"
        settings.userSettings.language = "ar"
    }

    @Test
    fun `permanence leave rules auto-remove unlocked weekdays preserve locked days until unlocked and keep weekend manual with conflict hint`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = listOf(
            Personnel(id = 1L, fullName = "عادل جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "P-1", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 2L, fullName = "رضا عريف", rank = "عريف - Caporal", registrationNumber = "P-2", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 3L, fullName = "منير عريف أول", rank = "عريف أول - Caporal-Chef", registrationNumber = "P-3", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
        )

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
        }

        SettingsManager(context).permanenceCustomOrderIds = listOf(1L, 2L, 3L)
        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.selectPermanenceMonth("2026-12")
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))

        var decRows = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            decRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (decRows.size == 31) return@repeat
            Thread.sleep(40)
        }
        assertEquals(31, decRows.size)

        // Ensure 1L owns weekend Dec 3-5 AND at least 2 weekdays in Dec 6..30
        val p1Weekdays = decRows.filter { !it.isWeekendDay && it.personnelId == 1L && it.dayOfMonth >= 6 }
        assertTrue("Expected person 1L to have at least 2 weekdays in Dec 6..30", p1Weekdays.size >= 2)
        val lockedWeekdayNum = p1Weekdays.first().dayOfMonth
        val unlockedWeekdayNum = p1Weekdays[1].dayOfMonth

        // Lock ONLY `lockedWeekdayNum`; keep `unlockedWeekdayNum` and weekend Dec 3-5 unlocked
        vm.togglePermanenceLock(lockedWeekdayNum)
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (cur.firstOrNull { it.dayOfMonth == lockedWeekdayNum }?.isLocked == true) return@repeat
            Thread.sleep(30)
        }

        // Put 1L AT_HOME / on leave from Dec 3 through Dec 31
        val leaveStart = dateMillis(2026, Calendar.DECEMBER, 3)
        val leaveReturn = dateMillis(2026, Calendar.DECEMBER, 31)
        runBlocking(Dispatchers.IO) {
            db.personnelDao().update(
                roster[0].copy(
                    leaveType = "عطلة",
                    startDateMillis = leaveStart,
                    returnDateMillis = leaveReturn,
                    isReturnedToDuty = false
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 881L,
                    personnelId = 1L,
                    personnelName = roster[0].fullName,
                    rank = roster[0].rank,
                    registrationNumber = roster[0].registrationNumber,
                    leaveType = "عطلة",
                    startDateMillis = leaveStart,
                    returnDateMillis = leaveReturn,
                    durationDays = 28L
                )
            )
        }

        // Verify:
        // 1) `unlockedWeekdayNum` automatically drops 1L and assigns 2L or 3L
        // 2) `lockedWeekdayNum` preserves 1L (`isLocked == true`) untouched
        // 3) Weekend Dec 3-5 preserves 1L untouched (manual-only)
        // 4) Conflict hints remain active on both `lockedWeekdayNum` and Weekend Dec 3-5
        var afterLeaveRows = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            afterLeaveRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (afterLeaveRows.firstOrNull { it.dayOfMonth == unlockedWeekdayNum }?.personnelId != 1L) return@repeat
            Thread.sleep(35)
        }
        assertTrue(
            "Unlocked weekday must be automatically reassigned away from on-leave member 1L",
            afterLeaveRows.first { it.dayOfMonth == unlockedWeekdayNum }.personnelId in setOf(2L, 3L)
        )
        assertEquals(1L, afterLeaveRows.first { it.dayOfMonth == lockedWeekdayNum }.personnelId)
        assertTrue(afterLeaveRows.first { it.dayOfMonth == lockedWeekdayNum }.isLocked)
        assertEquals(1L, afterLeaveRows.first { it.dayOfMonth == 3 }.personnelId)
        assertEquals(1L, afterLeaveRows.first { it.dayOfMonth == 4 }.personnelId)
        assertEquals(1L, afterLeaveRows.first { it.dayOfMonth == 5 }.personnelId)

        val summaryBeforeUnlock = runBlocking(Dispatchers.IO) {
            PermanenceScheduler.evaluateMonth(
                yearMonth = "2026-12",
                monthAssignments = afterLeaveRows,
                allPersonnel = db.personnelDao().getAllPersonnel().first(),
                allLeaves = db.leaveRecordDao().getAllLeavesOnce(),
                historicalAssignments = db.permanenceDao().getAllAssignmentsOnce()
            )
        }
        assertTrue(summaryBeforeUnlock.conflicts.any { it.dayOfMonth == lockedWeekdayNum && it.personnel.id == 1L && it.conflictingLeave != null })
        assertTrue(summaryBeforeUnlock.conflicts.any { it.dayOfMonth == 3 && it.isWeekendDay && it.personnel.id == 1L && it.conflictingLeave != null })

        // Now unlock `lockedWeekdayNum` -> MUST auto-remove 1L immediately, while Weekend Dec 3-5 STILL stays 1L!
        vm.togglePermanenceLock(lockedWeekdayNum)
        var afterUnlockRows = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            afterUnlockRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            val unlockedRow = afterUnlockRows.firstOrNull { it.dayOfMonth == lockedWeekdayNum }
            if (unlockedRow != null && !unlockedRow.isLocked && unlockedRow.personnelId != 1L) return@repeat
            Thread.sleep(35)
        }
        val unlockedRowFinal = afterUnlockRows.first { it.dayOfMonth == lockedWeekdayNum }
        assertFalse(unlockedRowFinal.isLocked)
        assertTrue("Unlocking conflicting weekday must immediately replace 1L", unlockedRowFinal.personnelId in setOf(2L, 3L))
        assertEquals("Weekend Dec 3 must still remain manual-only with 1L", 1L, afterUnlockRows.first { it.dayOfMonth == 3 }.personnelId)

        // Direct scheduler test: when ALL eligible members are on leave on a weekday, the conflicting unlocked weekday is removed cleanly
        val day22Millis = dateMillis(2026, Calendar.DECEMBER, 22) // Tue
        val allOnLeave = roster.map { p ->
            p.copy(
                leaveType = "عطلة",
                startDateMillis = day22Millis,
                returnDateMillis = dateMillis(2026, Calendar.DECEMBER, 24),
                isReturnedToDuty = false
            )
        }
        val resolvedWhenAllAbsent = PermanenceScheduler.resolveUnlockedWeekdayConflicts(
            yearMonth = "2026-12",
            existingMonthAssignments = afterUnlockRows,
            allPersonnel = allOnLeave,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = listOf(1L, 2L, 3L)
        )
        assertNotNull(resolvedWhenAllAbsent)
        assertTrue(
            "Unlocked weekday with zero available members must have its name removed (unassigned)",
            resolvedWhenAllAbsent!!.none { it.dayOfMonth == 22 }
        )
        assertEquals(
            "Weekend Dec 3 remains untouched even when everyone is on leave",
            1L,
            resolvedWhenAllAbsent.first { it.dayOfMonth == 3 }.personnelId
        )
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `UserActivationKeyScreen renders entry and pending approval states and submits normalized key`() {
        var submittedKey: String? = null
        var switchKeyClicked = false

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent {
                    UserActivationKeyScreen(
                        currentLang = AppLanguage.ARABIC,
                        isDarkMode = false,
                        signedInEmail = "member@gmail.com",
                        activationState = UserActivationUiState(
                            phase = UserActivationPhase.NEED_KEY
                        ),
                        onBack = {},
                        onToggleTheme = {},
                        onLanguageChange = {},
                        onActivateKey = { submittedKey = it },
                        onRefreshPending = {},
                        onSwitchKey = {},
                        onSignOut = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_activation_key_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("user_activation_key_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_activation_scan_qr_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_activation_signout_btn").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("user_activation_key_field").performTextInput("ab12-cd34")
            composeRule.onNodeWithTag("user_activation_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("AB12-CD34", submittedKey)

            scenario.onActivity { activity ->
                activity.setContent {
                    UserActivationKeyScreen(
                        currentLang = AppLanguage.ARABIC,
                        isDarkMode = false,
                        signedInEmail = "member@gmail.com",
                        activationState = UserActivationUiState(
                            phase = UserActivationPhase.PENDING_APPROVAL,
                            keyCode = "AB12-CD34",
                            adminUid = "admin_1"
                        ),
                        onBack = {},
                        onToggleTheme = {},
                        onLanguageChange = {},
                        onActivateKey = {},
                        onRefreshPending = {},
                        onSwitchKey = { switchKeyClicked = true },
                        onSignOut = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_activation_key_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_activation_refresh_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_activation_switch_key_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertTrue(switchKeyClicked)
        } finally {
            scenario.close()
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `AccessRoleHub integrates Workspace Key, User Access Log, and Super Admin Console by role`() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            // 1. Super Admin mode sees all 4 tabs and quick hub cards
            scenario.onActivity { activity ->
                activity.setContent {
                    com.example.ui.components.SideNavigationDrawerContent(
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = false,
                        lastUndo = null,
                        stats = com.example.ui.DashboardStats(total = 4),
                        onSelectLanguage = {},
                        onUndo = {},
                        onCheckNotifications = {},
                        onExportPdf = {},
                        onOpenBackup = {},
                        onOpenRoomDatabase = {},
                        onToggleTheme = {},
                        onOpenDeveloper = {},
                        onResetSampleData = {},
                        drawerIsOpen = true,
                        isFullScreenPage = false,
                        isReadOnly = false,
                        signedInUserEmail = "charfeddine23aa@gmail.com",
                        isSuperAdmin = true,
                        pendingAdminRequestsCount = 1,
                        workspaceConfig = com.example.cloud.WorkspaceActivationConfig(
                            adminUid = "admin_super",
                            adminEmail = "charfeddine23aa@gmail.com",
                            keyCode = "A7K9-M2P4"
                        ),
                        workspaceMembers = listOf(
                            com.example.cloud.WorkspaceMember(
                                memberUid = "m1",
                                email = "member@gmail.com",
                                status = com.example.cloud.WorkspaceMemberStatus.PENDING
                            )
                        ),
                        userAccessLogs = listOf(
                            com.example.cloud.UserAccessLogEntry(
                                docId = "log1",
                                personnelId = 1L,
                                personnelName = "محمد",
                                personnelNameLatin = "Mohamed",
                                eventType = "LOGIN",
                                timestampMillis = 1700000000000L
                            )
                        ),
                        adminAccessRequests = listOf(
                            com.example.cloud.AdminAccessRequest(
                                applicantUid = "app_1",
                                email = "applicant@gmail.com",
                                displayName = "Applicant Admin",
                                workspaceTitle = "Unit B",
                                status = com.example.cloud.AdminAccountStatus.PENDING
                            )
                        ),
                        onLeaveWorkspace = {}
                    )
                }
            }
            composeRule.waitForIdle()

            // Old standalone Settings Home rows must be absent
            composeRule.onNodeWithTag("settings_nav_workspace_access").assertDoesNotExist()
            composeRule.onNodeWithTag("settings_nav_super_admin_console").assertDoesNotExist()
            composeRule.onNodeWithTag("settings_nav_user_access_log").assertDoesNotExist()

            // Open Account Hub (without header container or back button)
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("settings_subpage_back_button").assertDoesNotExist()
            composeRule.onNodeWithText("Unified hub for roles, keys & security logs").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_tab_overview").assertIsDisplayed().assertTextContains("Account")
            composeRule.onNodeWithText("Overview").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_tab_workspace").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_logs").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_super_admin").assertIsDisplayed()

            // Integrated Access & Security Controls and quick cards must be absent; only Log Out remains below
            composeRule.onNodeWithText("Integrated Access & Security Controls").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_quick_workspace_card").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_quick_logs_card").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_quick_super_admin_card").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_leave_workspace_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_logout_btn").performScrollTo().assertIsDisplayed()

            // Navigate to Activation Key & Members tab
            composeRule.onNodeWithTag("access_role_tab_workspace").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_workspace_access_page").assertIsDisplayed()
            composeRule.onNodeWithTag("workspace_key_hero_card").assertIsDisplayed()

            // Navigate to User Access Log tab
            composeRule.onNodeWithTag("access_role_tab_logs").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_user_access_log_page").assertIsDisplayed()
            composeRule.onNodeWithTag("user_access_log_item_log1").performScrollTo().assertIsDisplayed()

            // Navigate to Super Admin Console tab
            composeRule.onNodeWithTag("access_role_tab_super_admin").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("super_admin_console_panel").assertIsDisplayed()
            composeRule.onNodeWithTag("super_admin_tab_requests").assertIsDisplayed()
            composeRule.onNodeWithTag("super_admin_tab_admins").assertIsDisplayed()
            composeRule.onNodeWithTag("super_admin_request_app_1").assertIsDisplayed()

            // 2. Regular Admin (isSuperAdmin = false) sees Workspace + Logs tabs, hides Super Admin tab
            scenario.onActivity { activity ->
                activity.setContent {
                    com.example.ui.components.SideNavigationDrawerContent(
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = false,
                        lastUndo = null,
                        stats = com.example.ui.DashboardStats(total = 4),
                        onSelectLanguage = {},
                        onUndo = {},
                        onCheckNotifications = {},
                        onExportPdf = {},
                        onOpenBackup = {},
                        onOpenRoomDatabase = {},
                        onToggleTheme = {},
                        onOpenDeveloper = {},
                        onResetSampleData = {},
                        drawerIsOpen = true,
                        isFullScreenPage = false,
                        isReadOnly = false,
                        signedInUserEmail = "subadmin@gmail.com",
                        isSuperAdmin = false,
                        workspaceConfig = com.example.cloud.WorkspaceActivationConfig(
                            adminUid = "admin_sub",
                            adminEmail = "subadmin@gmail.com",
                            keyCode = "B8C2-D9F4"
                        ),
                        onLeaveWorkspace = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_overview").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_workspace").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_logs").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_super_admin").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_quick_super_admin_card").assertDoesNotExist()

            // 3. Read-Only User role hides all admin tabs and shows User controls only
            scenario.onActivity { activity ->
                activity.setContent {
                    com.example.ui.components.SideNavigationDrawerContent(
                        currentLang = AppLanguage.ENGLISH,
                        isDarkMode = false,
                        lastUndo = null,
                        stats = com.example.ui.DashboardStats(total = 4),
                        onSelectLanguage = {},
                        onUndo = {},
                        onCheckNotifications = {},
                        onExportPdf = {},
                        onOpenBackup = {},
                        onOpenRoomDatabase = {},
                        onToggleTheme = {},
                        onOpenDeveloper = {},
                        onResetSampleData = {},
                        drawerIsOpen = true,
                        isFullScreenPage = false,
                        isReadOnly = true,
                        signedInUserEmail = "user@gmail.com",
                        userWorkspaceKeyCode = "A7K9-M2P4",
                        isSuperAdmin = false,
                        onLeaveWorkspace = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_tab_overview").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_tab_workspace").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_tab_logs").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_tab_super_admin").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_leave_workspace_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("access_role_logout_btn").performScrollTo().assertIsDisplayed()
        } finally {
            scenario.close()
        }
    }
}
