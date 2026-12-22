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
class PermanenceAndRoleGateTest : PermanenceAndRoleGateTestBase() {
    @Test
    fun `permanence restricts eligibility strictly to soldier corporal and master corporal`() {
        val roster = sampleRosterWithMixedRanks()
        assertTrue(PermanenceScheduler.isEligibleForPermanence(roster[0])) // جندي
        assertTrue(PermanenceScheduler.isEligibleForPermanence(roster[2])) // عريف
        assertTrue(PermanenceScheduler.isEligibleForPermanence(roster[4])) // عريف أول
        assertFalse(PermanenceScheduler.isEligibleForPermanence(roster[6])) // رقيب excluded
        assertFalse(PermanenceScheduler.isEligibleForPermanence(roster[7])) // نقيب excluded

        val assignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1)
        )
        assertEquals(31, assignments.size)
        val assignedIds = assignments.map { it.personnelId }.toSet()
        assertFalse(assignedIds.contains(7L))
        assertFalse(assignedIds.contains(8L))
        assertTrue(assignedIds.all { it in 1L..6L })
    }

    @Test
    fun `permanence assigns same person to Thu-Fri-Sat weekend avoids Tuesday clustering and maximizes fairness`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val assignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-06", // 30 days across 6 eligible personnel -> 5 days each
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2027, Calendar.JUNE, 1)
        )
        assertEquals(30, assignments.size)

        // 1. Every weekend block (Thu + Fri + Sat) has strictly ONE identical person across all its days
        val weekendGroups = assignments.filter { it.isWeekendDay }.groupBy { it.weekendGroupId }
        assertTrue(weekendGroups.isNotEmpty())
        weekendGroups.values.forEach { groupDays ->
            assertEquals(1, groupDays.map { it.personnelId }.distinct().size)
        }

        // 2. Same week's Tuesday (2 days before Thursday) MUST NOT share the same person as Thu-Fri-Sat
        val byDay = assignments.associateBy { it.dayOfMonth }
        for (a in assignments) {
            if (a.dayOfWeek == Calendar.THURSDAY) {
                val tuesday = byDay[a.dayOfMonth - 2]
                if (tuesday != null) {
                    assertNotEquals(
                        "Tuesday worker (day ${tuesday.dayOfMonth}) must not work Thursday weekend (day ${a.dayOfMonth})",
                        tuesday.personnelId,
                        a.personnelId
                    )
                }
                val wednesday = byDay[a.dayOfMonth - 1]
                if (wednesday != null) {
                    assertNotEquals(wednesday.personnelId, a.personnelId)
                }
            }
            if (a.dayOfWeek == Calendar.SATURDAY) {
                val sunday = byDay[a.dayOfMonth + 1]
                if (sunday != null) {
                    assertNotEquals(sunday.personnelId, a.personnelId)
                }
            }
        }

        // 3. No person works two consecutive regular weekdays
        for (d in 2..30) {
            val prev = byDay[d - 1]!!
            val curr = byDay[d]!!
            if (!curr.isWeekendDay || !prev.isWeekendDay) {
                assertNotEquals(
                    "Person ${curr.personnelId} should not work consecutive days ${d - 1} and $d",
                    prev.personnelId,
                    curr.personnelId
                )
            }
        }

        // 4. Balanced continuous weekday rotation across 6 eligible people & cumulative fairness across chained months
        val chained = PermanenceScheduler.generateScheduleWithHistory(
            yearMonth = "2027-06",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2027, Calendar.JUNE, 1)
        )
        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = "2027-06",
            monthAssignments = chained.targetMonthAssignments,
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = chained.historyUpToTargetMonth,
            todayMillis = dateMillis(2027, Calendar.JUNE, 1)
        )
        val weekdayCounts = summary.rosterStats.map { it.weekdayCount }
        val weekdaySpread = (weekdayCounts.maxOrNull() ?: 0) - (weekdayCounts.minOrNull() ?: 0)
        assertTrue("Expected balanced weekday spread <= 2 across cross-month carryover, got $weekdaySpread ($weekdayCounts)", weekdaySpread <= 2)
        val cumulativeCounts = summary.rosterStats.map { it.cumulativeHistoricalDays }
        val cumulativeSpread = (cumulativeCounts.maxOrNull() ?: 0) - (cumulativeCounts.minOrNull() ?: 0)
        assertTrue("Expected balanced cumulative day spread <= 4 across 7 months, got $cumulativeSpread ($cumulativeCounts)", cumulativeSpread <= 4)
        assertTrue("Expected zero conflicts, got ${summary.conflicts.size}", summary.conflicts.isEmpty())
    }

    @Test
    fun `permanence keeps person with programmed leave on roster and automatically resumes upon return`() {
        val leaveStart = dateMillis(2027, Calendar.MAY, 5)
        val leaveReturn = dateMillis(2027, Calendar.MAY, 18) // back on duty May 18 onward

        val roster = listOf(
            Personnel(
                id = 10L,
                fullName = "فريد في إجازة مبرمجة",
                rank = "جندي - Djoundi / Soldat",
                registrationNumber = "DZ-010",
                startDateMillis = leaveStart,
                returnDateMillis = leaveReturn,
                isReturnedToDuty = false
            ),
            Personnel(
                id = 11L,
                fullName = "عمر حاضر",
                rank = "عريف - Caporal",
                registrationNumber = "DZ-011",
                startDateMillis = 0L,
                returnDateMillis = 0L,
                isReturnedToDuty = true
            ),
            Personnel(
                id = 12L,
                fullName = "سفيان حاضر",
                rank = "عريف أول - Caporal-Chef",
                registrationNumber = "DZ-012",
                startDateMillis = 0L,
                returnDateMillis = 0L,
                isReturnedToDuty = true
            ),
            Personnel(
                id = 13L,
                fullName = "وليد حاضر",
                rank = "جندي - Djoundi / Soldat",
                registrationNumber = "DZ-013",
                startDateMillis = 0L,
                returnDateMillis = 0L,
                isReturnedToDuty = true
            )
        )
        val leaves = listOf(
            LeaveRecord(
                id = 1L,
                personnelId = 10L,
                personnelName = "فريد في إجازة مبرمجة",
                rank = "جندي - Djoundi / Soldat",
                registrationNumber = "DZ-010",
                leaveType = "عطلة سنوية",
                startDateMillis = leaveStart,
                returnDateMillis = leaveReturn,
                durationDays = 13L
            )
        )

        val assignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-05",
            allPersonnel = roster,
            allLeaves = leaves,
            todayMillis = dateMillis(2027, Calendar.MAY, 1)
        )

        val person10Days = assignments.filter { it.personnelId == 10L }.map { it.dayOfMonth }
        // Must NEVER be scheduled during leave days May 5..17
        assertTrue(person10Days.none { it in 5..17 })
        // Must still be retained in roster and scheduled after returning (May 18..31)
        assertTrue("Returning member must resume permanence after May 18", person10Days.any { it >= 18 })

        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = "2027-05",
            monthAssignments = assignments,
            allPersonnel = roster,
            allLeaves = leaves,
            historicalAssignments = assignments,
            todayMillis = dateMillis(2027, Calendar.MAY, 1)
        )
        assertEquals(4, summary.rosterStats.size)
        assertTrue(summary.rosterStats.any { it.personnel.id == 10L })
        assertTrue(summary.conflicts.isEmpty())
    }

    @Test
    fun `permanence allows swapping two weekdays but strictly forbids swapping weekend days`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 1L, fullName = "عادل جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-101", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 2L, fullName = "رضا عريف", rank = "عريف - Caporal", registrationNumber = "DZ-102", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 3L, fullName = "منير عريف أول", rank = "عريف أول - Caporal-Chef", registrationNumber = "DZ-103", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
        vm.selectPermanenceMonth("2026-12")

        var genOk = false
        var genDone = false
        vm.regeneratePermanenceMonth(preserveLocked = false) { ok ->
            genOk = ok
            genDone = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (genDone) return@repeat
            Thread.sleep(40)
        }
        assertTrue(genOk)

        val monthRows = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        val weekdays = monthRows.filter { !it.isWeekendDay }
        val dayA = weekdays.first()
        val dayB = weekdays.first { it.personnelId != dayA.personnelId }
        val weekendDay = monthRows.first { it.isWeekendDay }

        // 1. Weekday swap succeeds
        var weekdaySwapOk = false
        var done1 = false
        vm.swapPermanenceWeekdays(dayA.dayOfMonth, dayB.dayOfMonth) { ok, _ ->
            weekdaySwapOk = ok
            done1 = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (done1) return@repeat
            Thread.sleep(40)
        }
        assertTrue("Weekday swap must succeed", weekdaySwapOk)
        val afterWeekdaySwap = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(dayB.personnelId, afterWeekdaySwap.first { it.dayOfMonth == dayA.dayOfMonth }.personnelId)
        assertEquals(dayA.personnelId, afterWeekdaySwap.first { it.dayOfMonth == dayB.dayOfMonth }.personnelId)

        // 2. Weekend swap is STRICTLY forbidden
        var weekendSwapOk = true
        var done2 = false
        val targetWeekday = afterWeekdaySwap.first { !it.isWeekendDay && it.personnelId != weekendDay.personnelId }
        vm.swapPermanenceWeekdays(weekendDay.dayOfMonth, targetWeekday.dayOfMonth) { ok, _ ->
            weekendSwapOk = ok
            done2 = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (done2) return@repeat
            Thread.sleep(40)
        }
        assertFalse("Weekend days must NEVER be swapped", weekendSwapOk)
        val afterBlockedSwap = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(weekendDay.personnelId, afterBlockedSwap.first { it.dayOfMonth == weekendDay.dayOfMonth }.personnelId)
    }

    @Test
    fun `role gate enforces read-only user mode and unlocks admin only with valid activation`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 50L, fullName = "سمير ثابت", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-500", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        val vm = createTestVm(context)
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)

        // 1. Malformed email must fail Admin entry
        assertFalse(vm.enterAuthenticatedAdministrator(email = "invalid-email"))
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)

        // 2. Select User -> read-only, all mutations blocked
        vm.selectUserRole()
        assertEquals(AppAccessRole.USER, vm.currentAccessRole.value)
        assertTrue(vm.isReadOnlyUser)

        vm.savePersonnel(
            fullName = "محاولة إضافة ممنوعة",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-999",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true,
            leaveType = "",
            wilaya = "",
            notes = ""
        )
        vm.deletePersonnel(Personnel(id = 50L, fullName = "سمير ثابت", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-500", startDateMillis = 0L, returnDateMillis = 0L))
        vm.togglePinPersonnel(Personnel(id = 50L, fullName = "سمير ثابت", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-500", startDateMillis = 0L, returnDateMillis = 0L))
        vm.clearAllRoomData()
        repeat(15) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }

        val afterUserAttempts = runBlocking { db.personnelDao().getAllPersonnel().first() }
        assertEquals(1, afterUserAttempts.size)
        assertEquals(50L, afterUserAttempts.first().id)
        assertFalse(afterUserAttempts.first().isPinned)
        assertFalse(afterUserAttempts.first().isDeleted)

        // 3. Switch to Administrator via authorized test session -> full mutation rights unlocked
        vm.switchAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertTrue(vm.authenticateAdministratorForTest())
        assertEquals(AppAccessRole.ADMINISTRATOR, vm.currentAccessRole.value)
        assertFalse(vm.isReadOnlyUser)

        vm.savePersonnel(
            fullName = "أمين مضاف من المشرف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-501",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true,
            leaveType = "",
            wilaya = "",
            notes = ""
        )
        var afterAdminCount = 0
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            afterAdminCount = runBlocking { db.personnelDao().getAllPersonnel().first().size }
            if (afterAdminCount == 2) return@repeat
            Thread.sleep(40)
        }
        assertEquals(2, afterAdminCount)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `MainActivity RoleGate opens UserLogin without Register-Google-Guest and AdminPortal with all windows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 1L, fullName = "جمال جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-701", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 2L, fullName = "كمال عريف", rank = "عريف - Caporal", registrationNumber = "DZ-702", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitForIdle()

            // 1. Entry opens at RoleGateScreen -> toggle Dark Mode and verify UserLoginScreen preserves it
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            val settingsManager = com.example.data.SettingsManager(context)
            settingsManager.isDarkMode = false
            composeRule.onNodeWithTag("role_gate_theme_btn").performClick()
            composeRule.waitForIdle()
            val modeOnRoleGate = settingsManager.isDarkMode
            assertTrue("Expected Dark Mode to be toggled ON at RoleGateScreen", modeOnRoleGate)
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("user_login_screen").assertIsDisplayed()
            assertEquals(
                "Entering User Portal Read-Only must preserve active theme mode instead of switching to Light Mode",
                com.example.data.SettingsProfile.ADMIN,
                settingsManager.activeProfile
            )
            assertTrue(
                "Dark Mode must remain ON after entering User Portal Read-Only",
                settingsManager.isDarkMode
            )
            composeRule.onNodeWithTag("user_login_email_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_password_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_forgot_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_prekey_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_scan_qr_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_returning_toggle").performScrollTo().assertIsDisplayed()
            // Google Sign-In button stays disabled until valid 8-char workspace key or returning toggle is active
            composeRule.onNodeWithTag("user_login_google_btn").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
            composeRule.onNodeWithTag("user_login_prekey_field").performTextInput("ab12-cd34")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_login_google_btn").performScrollTo().assertIsEnabled()
            composeRule.onNodeWithTag("user_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_back_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_theme_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_lang_btn").assertIsDisplayed()

            // Strictly verify Forgot password, Register, and Guest Mode are ABSENT on UserLoginScreen
            assertTrue(composeRule.onAllNodesWithText("Forgot password", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("نسيت كلمة", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Register", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Guest Mode", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("إنشاء حساب", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("وضع الضيف", substring = true).fetchSemanticsNodes().isEmpty())

            // Back returns cleanly to RoleGateScreen
            composeRule.onNodeWithTag("user_login_back_btn").performClick()
            composeRule.waitForIdle()

            // 2. RoleGateScreen -> Administrator opens AdminWelcomeScreen directly without static access code prompt
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("role_admin_password_field").assertDoesNotExist()
            composeRule.onNodeWithTag("admin_welcome_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_register_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_google_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_guest_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("admin_welcome_remember_checkbox").performScrollTo().assertIsDisplayed()

            // Open AdminLoginScreen -> verify Register link & Guest Mode are absent, and malformed email is rejected
            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_login_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_email_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_register_link").assertDoesNotExist()
            composeRule.onNodeWithTag("admin_login_submit_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_google_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_guest_btn").assertDoesNotExist()

            composeRule.onNodeWithTag("admin_login_email_field").performScrollTo().performTextInput("invalid-email-format")
            composeRule.onNodeWithTag("admin_login_password_field").performScrollTo().performTextInput("secret123")
            composeRule.onNodeWithTag("admin_login_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_login_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_screen").assertIsDisplayed()
        }

        // 3. Administrator unlocked -> FAB visible on Records and Permanence Order + Swap tools unlocked
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("bottom_nav_records").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_personnel_fab").assertIsDisplayed()

            composeRule.onNodeWithTag("bottom_nav_permanence").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_smart_generate_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_export_pdf_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_order_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_swap_open_btn").assertIsDisplayed()

            // 4. Open Custom Order Dialog, move person 2 above person 1, save & persist
            composeRule.onNodeWithTag("permanence_order_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_order_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_order_up_2").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_order_save_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("permanence_order_dialog").assertDoesNotExist()
            val savedOrder = SettingsManager(context).permanenceCustomOrderIds
            assertEquals(listOf(2L, 1L), savedOrder)

            // 4b. Clicking Access Role & Permissions opens Account/Role page; clicking Log Out returns to RoleGate and opens AdminWelcomeScreen directly
            SettingsManager(context).isAdminPasswordVerified = true
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_account_type_text").assertIsDisplayed()
            composeRule.onNodeWithTag("access_role_logout_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_admin_saved_badge", useUnmergedTree = true).assertDoesNotExist()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_password_field").assertDoesNotExist()
            composeRule.onNodeWithTag("admin_welcome_screen").assertIsDisplayed()
        }

        // 5. Verify User read-only mode (hidden FAB, read-only Permanence banner, no editing tools)
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("home_account_avatar_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("home_account_avatar_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_role_pill").assertDoesNotExist()
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_personnel_fab").assertDoesNotExist()

            composeRule.onNodeWithTag("bottom_nav_permanence").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_readonly_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_export_pdf_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_order_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_swap_open_btn").assertDoesNotExist()
        }
    }

    @Test
    fun `permanence rotates weekends strictly one person per week in custom order and continues across months`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val customOrder = listOf(6L, 4L, 2L, 5L, 3L, 1L)

        // Dec 2026 (starts Tuesday Dec 1) has weekend blocks: Dec 3-5, Dec 10-12, Dec 17-19, Dec 24-26, Dec 31 (carries to Jan 1-2)
        val decAssignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )

        val decWeekendOwners = decAssignments
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.value.minOf { row -> row.dayOfMonth } }
            .map { it.value.first().personnelId }

        assertEquals(listOf(6L, 4L, 2L, 5L, 3L), decWeekendOwners)

        val decByDay = decAssignments.associateBy { it.dayOfMonth }
        assertNotEquals(decByDay[3]?.personnelId, decByDay[1]?.personnelId) // Tue Dec 1 != Thu Dec 3 weekend
        assertNotEquals(decByDay[3]?.personnelId, decByDay[2]?.personnelId) // Wed Dec 2 != Thu Dec 3 weekend

        // Continuing into Jan 2027: Jan 1-2 carries Dec 31's owner (3L), then subsequent weekends continue in exact order (1L, 6L, 4L, 2L)!
        val janAssignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = decAssignments,
            todayMillis = dateMillis(2027, Calendar.JANUARY, 1),
            customOrderIds = customOrder
        )

        val janWeekendOwners = janAssignments
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.value.minOf { row -> row.dayOfMonth } }
            .map { it.value.first().personnelId }

        assertEquals(listOf(3L, 1L, 6L, 4L, 2L), janWeekendOwners)
    }
}
