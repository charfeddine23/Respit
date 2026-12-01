package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.LeaveRecord
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class PermanenceAndRoleGateTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun resetDatabaseAndSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        SettingsManager(context).apply {
            permanenceCustomOrderIds = emptyList()
            isAdminPasswordVerified = false
            isAdminLoginSaved = false
            isUserLoginSaved = false
            clearUserLoginCredentials()
            clearAdminLoginCredentials()
            savedAccessRole = ""
            language = "ar"
        }
    }

    private fun dateMillis(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun sampleRosterWithMixedRanks(): List<Personnel> = listOf(
        Personnel(
            id = 1L,
            fullName = "أحمد جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-001",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 2L,
            fullName = "كريم جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-002",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 3L,
            fullName = "سمير عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-003",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 4L,
            fullName = "ياسين عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-004",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 5L,
            fullName = "طارق عريف أول",
            rank = "عريف أول - Caporal-Chef",
            registrationNumber = "DZ-005",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 6L,
            fullName = "بلال عريف أول",
            rank = "عريف أول - Caporal-Chef",
            registrationNumber = "DZ-006",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        // Non-eligible ranks that MUST NEVER appear in Permanence du bureau
        Personnel(
            id = 7L,
            fullName = "رشيد رقيب",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-007",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 8L,
            fullName = "وليد نقيب",
            rank = "نقيب - Capitaine",
            registrationNumber = "DZ-008",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        )
    )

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

        val vm = PersonnelViewModel(context)
        assertTrue(vm.authenticateAdministrator("Charfeddine23a"))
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
    fun `role gate enforces read-only user mode and unlocks admin only with Charfeddine23a`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 50L, fullName = "سمير ثابت", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-500", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        val vm = PersonnelViewModel(context)
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)

        // 1. Wrong password must fail
        assertFalse(vm.authenticateAdministrator("wrong_pass"))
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

        // 3. Switch to Administrator with exact password Charfeddine23a -> full mutation rights unlocked
        vm.switchAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertTrue(vm.authenticateAdministrator("Charfeddine23a"))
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

            // 1. Entry opens at RoleGateScreen -> User card opens UserLoginScreen (password + remember + sign in ONLY)
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("user_login_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_email_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_forgot_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_submit_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_back_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_theme_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_lang_btn").assertIsDisplayed()

            // Strictly verify email box, Forgot password, Register, Continue with Google, and Guest Mode are ABSENT on UserLoginScreen
            assertTrue(composeRule.onAllNodesWithText("Forgot password", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("نسيت كلمة", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Register", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Continue with Google", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Guest Mode", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("إنشاء حساب", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("وضع الضيف", substring = true).fetchSemanticsNodes().isEmpty())

            // Empty password submit shows inline validation error, then Back returns to RoleGateScreen
            composeRule.onNodeWithTag("user_login_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_login_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_back_btn").performClick()
            composeRule.waitForIdle()

            // 2. RoleGateScreen -> Administrator prompts EVERY TIME for access code "Charfeddine23a" before opening AdminWelcomeScreen
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("role_admin_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_screen").assertDoesNotExist()

            // Wrong access code is rejected
            composeRule.onNodeWithTag("role_admin_password_field").performTextInput("wrong_code")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_screen").assertDoesNotExist()

            // Exact code "Charfeddine23a" unlocks AdminWelcomeScreen
            composeRule.onNodeWithTag("role_admin_password_field").performTextReplacement("Charfeddine23a")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("admin_welcome_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_register_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_google_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_guest_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_remember_checkbox").performScrollTo().assertIsDisplayed()

            // Open AdminLoginScreen -> verify Register link, Remember login, Sign in, Google, Guest Mode
            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_login_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_email_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_register_link").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_submit_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_google_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_login_guest_btn").performScrollTo().assertIsDisplayed()

            // Navigate to AdminRegisterScreen -> verify Remember login -> check password mismatch error -> enter via Guest Mode
            composeRule.onNodeWithTag("admin_login_register_link").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_register_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_register_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_register_email_field").performScrollTo().performTextInput("admin@example.com")
            composeRule.onNodeWithTag("admin_register_password_field").performScrollTo().performTextInput("secret123")
            composeRule.onNodeWithTag("admin_register_confirm_field").performScrollTo().performTextInput("mismatch")
            composeRule.onNodeWithTag("admin_register_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_register_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("admin_register_guest_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            // 3. Administrator unlocked -> FAB visible on Records and Permanence Order + Swap tools unlocked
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

            // 4b. Logging out from Administrator must return to RoleGate and prompt for "Charfeddine23a" again!
            SettingsManager(context).isAdminPasswordVerified = true
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_admin_saved_badge", useUnmergedTree = true).assertDoesNotExist()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("admin_welcome_screen").assertDoesNotExist()
            composeRule.onNodeWithTag("role_admin_password_field").performTextInput("Charfeddine23a")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_welcome_screen").assertIsDisplayed()
        }

        // 5. Verify User read-only mode (hidden FAB, read-only Permanence banner, no editing tools)
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("dashboard_role_pill").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_role_pill").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_records").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_personnel_fab").assertDoesNotExist()

            composeRule.onNodeWithTag("bottom_nav_permanence").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_readonly_banner").assertIsDisplayed()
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

    @Test
    fun `permanence starts at Dec 1 2026 and permanently archives past months when a new month enters`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 1L, fullName = "عادل جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-801", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 2L, fullName = "رضا عريف", rank = "عريف - Caporal", registrationNumber = "DZ-802", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 3L, fullName = "منير عريف أول", rank = "عريف أول - Caporal-Chef", registrationNumber = "DZ-803", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        val roster = runBlocking(Dispatchers.IO) { db.personnelDao().getAllPersonnel().first() }
        // Months prior to Dec 1, 2026 must NEVER be generated
        assertTrue(PermanenceScheduler.generateSchedule("2026-11", roster, emptyList()).isEmpty())
        assertEquals("2026-12", PermanenceScheduler.defaultActiveYearMonth(dateMillis(2026, Calendar.NOVEMBER, 28)))

        val vm = PersonnelViewModel(context)
        assertTrue(vm.authenticateAdministrator("Charfeddine23a"))
        // Navigating earlier than Dec 2026 clamps cleanly at 2026-12
        vm.selectPermanenceMonth("2026-10")
        assertEquals("2026-12", vm.selectedPermanenceYearMonth.value)
        vm.shiftPermanenceMonth(-1)
        assertEquals("2026-12", vm.selectedPermanenceYearMonth.value)

        // Generate Dec 2026 while in Dec 2026 (not yet archived)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 15))
        var genDone = false
        var genOk = false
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

        val decBeforeArchive = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(31, decBeforeArchive.size)

        // Advance calendar to Feb 2027 (Jan 2027 entered & passed, Dec 2026 & Jan 2027 must both be archived & locked forever!)
        var sealDone = false
        vm.refreshDateSensitiveState(dateMillis(2027, Calendar.FEBRUARY, 2))
        vm.sealCompletedPastPermanenceMonths(dateMillis(2027, Calendar.FEBRUARY, 2)) { sealDone = true }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (sealDone) return@repeat
            Thread.sleep(40)
        }

        val decAfterArchive = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        val janAutoRecorded = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2027-01") }
        assertEquals(31, decAfterArchive.size)
        assertTrue("All Dec 2026 rows must be locked forever", decAfterArchive.all { it.isLocked })
        assertEquals(decBeforeArchive.map { it.personnelId }, decAfterArchive.map { it.personnelId })
        assertEquals("Jan 2027 must be auto-recorded upon entering Feb 2027", 31, janAutoRecorded.size)
        assertTrue("All Jan 2027 rows must be locked forever", janAutoRecorded.all { it.isLocked })

        // Attempt to regenerate, swap, or unlock archived Dec 2026 -> ALL must be strictly blocked!
        vm.selectPermanenceMonth("2026-12")
        assertTrue(vm.isPermanenceMonthSealedOrBeforeStart("2026-12", dateMillis(2027, Calendar.FEBRUARY, 2)))
        var regenArchivedOk = true
        var regenArchivedDone = false
        vm.regeneratePermanenceMonth(preserveLocked = false) { ok ->
            regenArchivedOk = ok
            regenArchivedDone = true
        }
        repeat(30) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (regenArchivedDone) return@repeat
            Thread.sleep(25)
        }
        assertFalse("Archived month cannot be regenerated", regenArchivedOk)

        val decWeekdays = decAfterArchive.filter { !it.isWeekendDay }
        val day1 = decWeekdays[0]
        val day2 = decWeekdays.first { it.personnelId != day1.personnelId }
        var swapArchivedOk = true
        var swapArchivedDone = false
        vm.swapPermanenceWeekdays(day1.dayOfMonth, day2.dayOfMonth) { ok, _ ->
            swapArchivedOk = ok
            swapArchivedDone = true
        }
        repeat(30) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (swapArchivedDone) return@repeat
            Thread.sleep(25)
        }
        assertFalse("Archived month cannot be swapped", swapArchivedOk)

        val decUnchanged = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(decAfterArchive.map { it.personnelId }, decUnchanged.map { it.personnelId })
    }

    @Test
    fun `administrator password is verified once and automatically remembered across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // 1. Fresh install: starts UNSELECTED and password not yet saved
        val vmFirstLaunch = PersonnelViewModel(context)
        assertEquals(AppAccessRole.UNSELECTED, vmFirstLaunch.currentAccessRole.value)
        assertFalse(vmFirstLaunch.isAdminPasswordSaved.value)
        assertFalse(vmFirstLaunch.enterSavedAdministrator())

        // 2. Verify once with Charfeddine23a
        assertTrue(vmFirstLaunch.authenticateAdministrator("Charfeddine23a"))
        assertTrue(vmFirstLaunch.isAdminPasswordSaved.value)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmFirstLaunch.currentAccessRole.value)

        // 3. Simulate reopening app (new ViewModel instance): automatically opens in ADMINISTRATOR with NO prompt
        val vmSecondLaunch = PersonnelViewModel(context)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmSecondLaunch.currentAccessRole.value)
        assertTrue(vmSecondLaunch.isAdminPasswordSaved.value)

        // 4. Even after explicitly switching to RoleGate or User, password stays remembered for instant Admin re-entry
        vmSecondLaunch.selectUserRole()
        assertEquals(AppAccessRole.USER, vmSecondLaunch.currentAccessRole.value)
        vmSecondLaunch.switchAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vmSecondLaunch.currentAccessRole.value)
        assertTrue(vmSecondLaunch.isAdminPasswordSaved.value)
        assertTrue(vmSecondLaunch.enterSavedAdministrator())
        assertEquals(AppAccessRole.ADMINISTRATOR, vmSecondLaunch.currentAccessRole.value)
    }

    @Test
    fun `permanence triggers one-day temporary swap for weekend conflict and gives deferred person priority payback`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val customOrder = listOf(1L, 2L, 3L, 4L, 5L, 6L)

        // Dec 2026 starts Tuesday Dec 1.
        // Weekend 1 (Dec 3-5) goes to 1L.
        // On Tuesday Dec 1, 1L is first in weekday dutyOrder but conflicts with Dec 3-5 ->
        // 2L temporarily takes Dec 1 (one-day swap), base dutyOrder continues (3L on Dec 2, 4L on Dec 6, 5L on Dec 7),
        // and 1L receives priority payback on Dec 8 once safely rested!
        val dec = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        ).associateBy { it.dayOfMonth }

        assertEquals(1L, dec[3]?.personnelId)
        assertEquals(1L, dec[4]?.personnelId)
        assertEquals(1L, dec[5]?.personnelId)

        assertEquals(2L, dec[1]?.personnelId) // Temporary 1-day swap
        assertEquals(3L, dec[2]?.personnelId) // Preserved dutyOrder sequence
        assertEquals(4L, dec[6]?.personnelId)
        assertEquals(5L, dec[7]?.personnelId)
        assertEquals(1L, dec[8]?.personnelId) // Priority payback for deferred member 1L
        assertEquals(6L, dec[9]?.personnelId) // Resumes base dutyOrder with 6L
    }

    @Test
    fun `permanence fallback rule fills constrained roster with longest-rest deterministic choices and zero empty days`() {
        // Only 2 eligible personnel available in Jan 2027 (others absent for full month)
        val janStart = dateMillis(2027, Calendar.JANUARY, 1)
        val febStart = dateMillis(2027, Calendar.FEBRUARY, 1)
        val roster = listOf(
            Personnel(id = 1L, fullName = "الأول", rank = "جندي - Djoundi / Soldat", registrationNumber = "F-1", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 2L, fullName = "الثاني", rank = "عريف - Caporal", registrationNumber = "F-2", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 3L, fullName = "غائب", rank = "عريف أول - Caporal-Chef", registrationNumber = "F-3", startDateMillis = janStart, returnDateMillis = febStart, isReturnedToDuty = false)
        )
        val leaves = listOf(
            LeaveRecord(id = 99L, personnelId = 3L, personnelName = "غائب", rank = "عريف أول - Caporal-Chef", registrationNumber = "F-3", leaveType = "عطلة", startDateMillis = janStart, returnDateMillis = febStart, durationDays = 31L)
        )

        val run1 = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = leaves,
            todayMillis = janStart,
            customOrderIds = listOf(1L, 2L, 3L)
        )
        val run2 = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = leaves,
            todayMillis = janStart,
            customOrderIds = listOf(1L, 2L, 3L)
        )

        assertEquals(31, run1.size)
        assertTrue(run1.none { it.personnelId == 3L })
        assertEquals(run1.map { it.personnelId }, run2.map { it.personnelId })
    }

    @Test
    fun `permanence completes cross-month Thu-Fri-Sat weekends with exact same person and treats Duty Order as continuous all-time sequence`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val customOrder = listOf(6L, 4L, 2L, 5L, 3L, 1L)

        val dec = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        // Jump directly to Jan 2027 (even without passing Dec history) AND with Dec history -> both must chain continuously!
        val janWithHistory = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = dec,
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        val janDirectJump = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        assertEquals(janWithHistory.map { it.personnelId }, janDirectJump.map { it.personnelId })

        val decByDay = dec.associateBy { it.dayOfMonth }
        val janByDay = janWithHistory.associateBy { it.dayOfMonth }
        val dec31Owner = decByDay[31]?.personnelId
        assertEquals("Fri Jan 1 must continue Thu Dec 31 person", dec31Owner, janByDay[1]?.personnelId)
        assertEquals("Sat Jan 2 must continue Thu Dec 31 person", dec31Owner, janByDay[2]?.personnelId)

        // Apr 29 (Thu), Apr 30 (Fri), May 1 (Sat) 2027 must ALSO stay with the exact same person!
        val apr = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-04",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        ).associateBy { it.dayOfMonth }
        val may = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-05",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        ).associateBy { it.dayOfMonth }

        assertEquals(apr[29]?.personnelId, apr[30]?.personnelId)
        assertEquals("Sat May 1 must complete Thu-Fri Apr 29-30 weekend", apr[29]?.personnelId, may[1]?.personnelId)

        // Verify weekends across Dec 2026 -> Jan -> Feb -> Mar 2027 form ONE unbroken ring of customOrder (never resetting to 6L on new month)
        val feb = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-02",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        val mar = PermanenceScheduler.generateSchedule(
            yearMonth = "2027-03",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        val distinctWeekendGroups = (dec + janWithHistory + feb + mar)
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.key }
            .map { entry ->
                val owners = entry.value.map { it.personnelId }.distinct()
                assertEquals("Weekend ${entry.key} must have strictly 1 owner", 1, owners.size)
                owners.first()
            }

        for (i in distinctWeekendGroups.indices) {
            assertEquals(
                "Weekend #$i out of unbroken all-time Duty Order",
                customOrder[i % customOrder.size],
                distinctWeekendGroups[i]
            )
        }
    }

    @Test
    fun `smart fair schedule automatically regenerates whenever personnel or leave changes occur`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 1L, fullName = "عادل جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "AUTO-1", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 2L, fullName = "رضا عريف", rank = "عريف - Caporal", registrationNumber = "AUTO-2", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 3L, fullName = "منير عريف أول", rank = "عريف أول - Caporal-Chef", registrationNumber = "AUTO-3", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }

        val vm = PersonnelViewModel(context)
        assertTrue(vm.authenticateAdministrator("Charfeddine23a"))
        vm.selectPermanenceMonth("2026-12")
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))

        // Wait for automatic initial schedule generation WITHOUT pressing any button
        var initialRows = emptyList<com.example.data.PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            initialRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (initialRows.size == 31) return@repeat
            Thread.sleep(40)
        }
        assertEquals(31, initialRows.size)
        assertTrue(initialRows.any { it.personnelId == 1L && it.dayOfMonth in 10..15 })

        // Now put person 1L on leave Dec 10..Dec 16 -> schedule MUST automatically recalculate with 0 leave conflicts!
        val leaveStart = dateMillis(2026, Calendar.DECEMBER, 10)
        val leaveReturn = dateMillis(2026, Calendar.DECEMBER, 16)
        runBlocking(Dispatchers.IO) {
            db.personnelDao().update(
                Personnel(
                    id = 1L,
                    fullName = "عادل جندي",
                    rank = "جندي - Djoundi / Soldat",
                    registrationNumber = "AUTO-1",
                    leaveType = "عطلة",
                    startDateMillis = leaveStart,
                    returnDateMillis = leaveReturn,
                    isReturnedToDuty = false
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 50L,
                    personnelId = 1L,
                    personnelName = "عادل جندي",
                    rank = "جندي - Djoundi / Soldat",
                    registrationNumber = "AUTO-1",
                    leaveType = "عطلة",
                    startDateMillis = leaveStart,
                    returnDateMillis = leaveReturn,
                    durationDays = 6L
                )
            )
        }

        var recalculated = emptyList<com.example.data.PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            recalculated = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            val hasConflict = recalculated.any { it.personnelId == 1L && it.dayOfMonth in 10..15 }
            if (recalculated.size == 31 && !hasConflict) return@repeat
            Thread.sleep(40)
        }
        assertEquals(31, recalculated.size)
        assertTrue(
            "Person 1L must be excluded automatically from Dec 10..15 upon leave update",
            recalculated.none { it.personnelId == 1L && it.dayOfMonth in 10..15 }
        )
    }

    @Test
    fun `save login persists credentials and sessions separately for both user and administrator modes`() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // 1. User mode WITH saveLogin = true stores encrypted User credentials and keeps User login flag across restarts
        val vm1 = PersonnelViewModel(context)
        vm1.selectUserRole(
            email = "Charfeddine23aa@gmail.com",
            passwordForSave = "Charfeddine23a",
            saveLogin = true
        )
        assertEquals(AppAccessRole.USER, vm1.currentAccessRole.value)
        assertTrue(vm1.isUserLoginSaved.value)
        assertTrue(vm1.isUserCredentialsSaved)
        assertEquals("Charfeddine23aa@gmail.com" to "Charfeddine23a", vm1.loadSavedUserCredentials())

        // After logout, active User session ends while saved User credentials remain remembered for form pre-fill
        vm1.logoutAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vm1.currentAccessRole.value)
        assertFalse(vm1.isUserLoginSaved.value)
        assertTrue(vm1.isUserCredentialsSaved)
        assertEquals("Charfeddine23aa@gmail.com" to "Charfeddine23a", vm1.loadSavedUserCredentials())

        // 2. User mode WITH saveLogin = false clears saved User credentials and disables auto-login
        vm1.selectUserRole(
            email = "Charfeddine23aa@gmail.com",
            passwordForSave = null,
            saveLogin = false
        )
        assertFalse(vm1.isUserLoginSaved.value)
        assertFalse(vm1.isUserCredentialsSaved)
        assertEquals(null, vm1.loadSavedUserCredentials())

        // 3. Administrator mode WITH saveLogin = true saves encrypted Admin credentials & auto-restores Admin across restarts
        vm1.enterAuthenticatedAdministrator(
            email = "admin.boss@example.com",
            passwordForSave = "AdminSecret99",
            saveLogin = true
        )
        assertEquals(AppAccessRole.ADMINISTRATOR, vm1.currentAccessRole.value)
        assertTrue(vm1.isAdminLoginSaved.value)
        assertTrue(vm1.isAdminCredentialsSaved)
        assertEquals("admin.boss@example.com" to "AdminSecret99", vm1.loadSavedAdminCredentials())

        val vmAdminRestart = PersonnelViewModel(context)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmAdminRestart.currentAccessRole.value)
        assertTrue(vmAdminRestart.isAdminLoginSaved.value)

        // Logout clears active Admin session while keeping remembered Admin credentials for re-login
        vmAdminRestart.logoutAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vmAdminRestart.currentAccessRole.value)
        assertFalse(vmAdminRestart.isAdminLoginSaved.value)
        assertTrue(vmAdminRestart.isAdminCredentialsSaved)
        assertEquals("admin.boss@example.com" to "AdminSecret99", vmAdminRestart.loadSavedAdminCredentials())

        // 4. Administrator mode WITH saveLogin = false clears Admin credentials & does NOT auto-restore across restarts
        vmAdminRestart.enterAuthenticatedAdministrator(
            email = "admin.boss@example.com",
            passwordForSave = null,
            saveLogin = false
        )
        assertEquals(AppAccessRole.ADMINISTRATOR, vmAdminRestart.currentAccessRole.value)
        assertFalse(vmAdminRestart.isAdminLoginSaved.value)
        assertFalse(vmAdminRestart.isAdminCredentialsSaved)
        assertEquals(null, vmAdminRestart.loadSavedAdminCredentials())

        val vmAfterNonSavedAdmin = PersonnelViewModel(context)
        assertEquals(AppAccessRole.UNSELECTED, vmAfterNonSavedAdmin.currentAccessRole.value)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `MainActivity pre-fills remembered User and Admin credentials when saved`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsManager(context).apply {
            saveUserLoginCredentials(com.example.ui.components.DEFAULT_USER_LOGIN_EMAIL, "UserPass123")
            saveAdminLoginCredentials("saved.admin@example.com", "AdminPass123")
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitForIdle()

            // Verify UserLoginScreen hides email box & forgot button while showing remembered password + toggle
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_login_email_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_forgot_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_password_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_back_btn").performClick()
            composeRule.waitForIdle()

            // Verify Administrator gate still asks for Charfeddine23a, then pre-fills remembered Admin credentials
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_password_field").performTextInput("Charfeddine23a")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_login_email_field").performScrollTo()
                .assertTextContains("saved.admin@example.com")
            composeRule.onNodeWithTag("admin_login_remember_checkbox").performScrollTo().assertIsDisplayed()
        }
    }
}
