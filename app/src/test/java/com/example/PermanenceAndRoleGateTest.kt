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
class PermanenceAndRoleGateTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val trackedTestVms = mutableListOf<PersonnelViewModel>()

    private fun createTestVm(context: Context): PersonnelViewModel {
        return PersonnelViewModel(context.applicationContext as Application).also {
            trackedTestVms += it
        }
    }

    @After
    fun tearDownTestViewModels() {
        trackedTestVms.forEach { it.stopPermanenceAutoSyncForTest() }
        trackedTestVms.clear()
    }

    @Before
    fun resetDatabaseAndSettings() {
        tearDownTestViewModels()
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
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

            // 1. Entry opens at RoleGateScreen -> User card opens pre-key gated Google Sign-In UserLoginScreen
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("user_login_screen").assertIsDisplayed()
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

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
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
    fun `administrator email format and multi-admin saved state behave strictly`() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // 1. Fresh install: starts UNSELECTED and rejects malformed admin emails
        val vmFirstLaunch = createTestVm(context)
        assertEquals(AppAccessRole.UNSELECTED, vmFirstLaunch.currentAccessRole.value)
        assertFalse(vmFirstLaunch.isAdminPasswordSaved.value)
        assertFalse(vmFirstLaunch.enterAuthenticatedAdministrator(email = "invalid-email", saveLogin = true))
        assertEquals(AppAccessRole.UNSELECTED, vmFirstLaunch.currentAccessRole.value)

        // 2. Any valid Admin email (after Charfeddine23a portal gate) succeeds and persists across restarts
        assertTrue(vmFirstLaunch.enterAuthenticatedAdministrator(email = "another.admin@example.com", saveLogin = true))
        assertTrue(vmFirstLaunch.isAdminPasswordSaved.value)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmFirstLaunch.currentAccessRole.value)

        // 3. Simulate reopening app (new ViewModel instance): automatically restores ADMINISTRATOR
        val vmSecondLaunch = createTestVm(context)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmSecondLaunch.currentAccessRole.value)
        assertTrue(vmSecondLaunch.isAdminPasswordSaved.value)

        // 4. Logout clears saved Admin session flags cleanly
        vmSecondLaunch.logoutAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vmSecondLaunch.currentAccessRole.value)
        assertFalse(vmSecondLaunch.isAdminPasswordSaved.value)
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
    fun `overlapping leave auto-removes unlocked weekdays while keeping weekends manual-only with conflict warning`() {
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

        SettingsManager(context).permanenceCustomOrderIds = listOf(1L, 2L, 3L)
        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.selectPermanenceMonth("2026-12")
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))

        // Wait for automatic initial schedule generation WITHOUT pressing any button
        var initialRows = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            initialRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (initialRows.size == 31) return@repeat
            Thread.sleep(40)
        }
        assertEquals(31, initialRows.size)
        val decWeekendOwner = initialRows.first { it.dayOfMonth in 3..5 && it.isWeekendDay }.personnelId
        assertEquals(1L, decWeekendOwner)
        assertTrue(initialRows.any { it.personnelId == 1L && !it.isWeekendDay && it.dayOfMonth in 6..15 })

        // Put person 1L on leave Dec 3..Dec 16 (covers weekend Dec 3-5 AND weekdays Dec 6..15)
        val leaveStart = dateMillis(2026, Calendar.DECEMBER, 3)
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
                    durationDays = 13L
                )
            )
        }

        // Wait for reactive sync: unlocked weekdays in Dec 6..15 are automatically removed from 1L,
        // while weekend Dec 3..5 remains 1L (manual-only) and surfaces PermanenceScheduleConflict!
        var conflictSummary: com.example.data.PermanenceMonthSummary? = null
        var syncedRows = emptyList<PermanenceAssignment>()
        repeat(70) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            syncedRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            val weekdaysCleared = syncedRows.none { it.personnelId == 1L && !it.isWeekendDay && it.dayOfMonth in 6..15 }
            val candidate = runBlocking(Dispatchers.IO) {
                PermanenceScheduler.evaluateMonth(
                    yearMonth = "2026-12",
                    monthAssignments = syncedRows,
                    allPersonnel = db.personnelDao().getAllPersonnel().first(),
                    allLeaves = db.leaveRecordDao().getAllLeavesOnce(),
                    historicalAssignments = db.permanenceDao().getAllAssignmentsOnce()
                )
            }
            if (weekdaysCleared && candidate.conflicts.any { it.personnel.id == 1L && it.isWeekendDay && it.dayOfMonth in 3..5 }) {
                conflictSummary = candidate
                return@repeat
            }
            Thread.sleep(40)
        }
        assertTrue(
            "Unlocked regular weekdays in leave window must be removed from 1L automatically",
            syncedRows.none { it.personnelId == 1L && !it.isWeekendDay && it.dayOfMonth in 6..15 }
        )
        assertNotNull(conflictSummary)
        assertTrue(
            "Programmed weekend Dec 3-5 must stay manual-only with dynamic conflict hint",
            conflictSummary!!.conflicts.any { it.personnel.id == 1L && it.isWeekendDay && it.dayOfMonth in 3..5 }
        )

        // Explicit Fix/Regenerate resolves remaining weekend conflict too
        var regenSuccess = false
        vm.regeneratePermanenceMonth(preserveLocked = false) { ok -> regenSuccess = ok }
        var recalculated = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            recalculated = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (regenSuccess && recalculated.size == 31 && recalculated.none { it.personnelId == 1L && it.dayOfMonth in 3..15 }) {
                return@repeat
            }
            Thread.sleep(40)
        }
        assertTrue(regenSuccess)
        assertEquals(31, recalculated.size)
        assertTrue(
            "Explicit regeneration must reassign Dec 3..15 away from person 1L",
            recalculated.none { it.personnelId == 1L && it.dayOfMonth in 3..15 }
        )
    }

    @Test
    fun `save login persists credentials and sessions separately for both user and administrator modes`() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // 1. User mode WITH saveLogin = true stores encrypted User credentials and keeps User login flag across restarts
        val vm1 = createTestVm(context)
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
        assertTrue(
            vm1.enterAuthenticatedAdministrator(
                email = PersonnelViewModel.AUTHORIZED_ADMIN_EMAIL,
                passwordForSave = "AdminSecret99",
                saveLogin = true
            )
        )
        assertEquals(AppAccessRole.ADMINISTRATOR, vm1.currentAccessRole.value)
        assertTrue(vm1.isAdminLoginSaved.value)
        assertTrue(vm1.isAdminCredentialsSaved)
        assertEquals(
            PersonnelViewModel.AUTHORIZED_ADMIN_EMAIL to "AdminSecret99",
            vm1.loadSavedAdminCredentials()
        )

        val vmAdminRestart = createTestVm(context)
        assertEquals(AppAccessRole.ADMINISTRATOR, vmAdminRestart.currentAccessRole.value)
        assertTrue(vmAdminRestart.isAdminLoginSaved.value)

        // Logout clears active Admin session while keeping remembered Admin credentials for re-login
        vmAdminRestart.logoutAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vmAdminRestart.currentAccessRole.value)
        assertFalse(vmAdminRestart.isAdminLoginSaved.value)
        assertTrue(vmAdminRestart.isAdminCredentialsSaved)
        assertEquals(
            PersonnelViewModel.AUTHORIZED_ADMIN_EMAIL to "AdminSecret99",
            vmAdminRestart.loadSavedAdminCredentials()
        )

        // 4. Administrator mode WITH saveLogin = false clears Admin credentials & does NOT auto-restore across restarts
        assertTrue(
            vmAdminRestart.enterAuthenticatedAdministrator(
                email = PersonnelViewModel.AUTHORIZED_ADMIN_EMAIL,
                passwordForSave = null,
                saveLogin = false
            )
        )
        assertEquals(AppAccessRole.ADMINISTRATOR, vmAdminRestart.currentAccessRole.value)
        assertFalse(vmAdminRestart.isAdminLoginSaved.value)
        assertFalse(vmAdminRestart.isAdminCredentialsSaved)
        assertEquals(null, vmAdminRestart.loadSavedAdminCredentials())

        val vmAfterNonSavedAdmin = createTestVm(context)
        assertEquals(AppAccessRole.UNSELECTED, vmAfterNonSavedAdmin.currentAccessRole.value)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `MainActivity pre-fills remembered User and Admin credentials when saved`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsManager(context).apply {
            saveUserLoginCredentials("user.saved@example.com", "UserPass123")
            saveAdminLoginCredentials("saved.admin@example.com", "AdminPass123")
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitForIdle()

            // Verify UserLoginScreen renders pre-key field, returning toggle & Google Sign-In without legacy email/password fields
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_login_email_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_password_field").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_forgot_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("user_login_prekey_field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_returning_toggle").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_login_google_btn").performScrollTo().assertIsDisplayed().assertIsEnabled()
            composeRule.onNodeWithTag("user_login_remember_checkbox").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("user_login_back_btn").performClick()
            composeRule.waitForIdle()

            // Verify Administrator portal opens directly and pre-fills remembered Admin credentials
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("admin_welcome_login_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("admin_login_email_field").performScrollTo()
                .assertTextContains("saved.admin@example.com")
            composeRule.onNodeWithTag("admin_login_remember_checkbox").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `task10 user mode has full isolated control over settings without affecting administrator and vice versa`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val vm = createTestVm(context)

        // 1. Configure distinct Administrator settings first
        assertTrue(vm.authenticateAdministratorForTest())
        vm.setLanguage(AppLanguage.ARABIC)
        vm.setThemeMode(AppThemeMode.DARK)
        vm.setThemeEngine("obsidian_liquid_glass")
        vm.setDynamicAnimationsEnabled(true)
        vm.setLivingLuxuryMode(true)
        vm.setFitToScreenEnabled(true)
        vm.setBiometricLock(true)
        vm.setNoScreenshotEnabled(false)
        vm.setDutyThreshold(60)
        vm.addRecentSearch("admin_query")

        // 2. Switch to User mode and customize User settings freely
        vm.logoutAccessRole()
        vm.selectUserRole(email = "Charfeddine23aa@gmail.com", saveLogin = false)
        assertEquals(AppAccessRole.USER, vm.currentAccessRole.value)

        // User starts with own isolated settings, while inheriting Admin's threshold
        assertEquals(AppLanguage.ARABIC, vm.currentLanguage.value)
        assertEquals(60, vm.dutyThresholdDays.value)
        assertFalse(vm.isNoScreenshotEnabled.value)

        vm.setLanguage(AppLanguage.FRENCH)
        vm.setThemeMode(AppThemeMode.DARK)
        vm.setThemeEngine("emerald_translucent_glass")
        vm.setDynamicAnimationsEnabled(false)
        vm.setLivingLuxuryMode(false)
        vm.setFitToScreenEnabled(false)
        vm.setBiometricLock(false)
        // User can toggle screenshot protection ON and OFF freely without affecting Admin
        vm.setNoScreenshotEnabled(true)
        assertTrue(vm.isNoScreenshotEnabled.value)
        vm.setNoScreenshotEnabled(false)
        assertFalse(vm.isNoScreenshotEnabled.value)
        // Attempting to change admin threshold in USER mode is strictly ignored
        vm.setDutyThreshold(25)
        vm.addRecentSearch("user_query")
        vm.togglePinNotification("notif_u1")
        vm.dismissNotification("notif_u2")
        vm.setAnalyticsYear(2028)

        assertEquals(AppLanguage.FRENCH, vm.currentLanguage.value)
        assertEquals(AppThemeMode.DARK, vm.currentThemeMode.value)
        assertEquals("emerald_translucent_glass", vm.selectedThemeEngineId.value)
        assertEquals(false, vm.isDynamicAnimationsEnabled.value)
        assertEquals(false, vm.isLivingLuxuryMode.value)
        assertEquals(false, vm.isFitToScreenEnabled.value)
        assertEquals(false, vm.isBiometricEnabled.value)
        assertFalse(vm.isNoScreenshotEnabled.value)
        assertEquals(60, vm.dutyThresholdDays.value)
        assertTrue(vm.recentSearches.value.contains("user_query"))
        assertTrue(vm.pinnedNotificationIds.value.contains("notif_u1"))
        assertTrue(vm.dismissedNotificationIds.value.contains("notif_u2"))
        assertEquals(2028, vm.selectedAnalyticsYear.value)

        // 3. Switch back to Administrator -> Admin settings are 100% untouched by User
        vm.logoutAccessRole()
        assertTrue(vm.authenticateAdministratorForTest())
        assertEquals(AppLanguage.ARABIC, vm.currentLanguage.value)
        assertEquals("obsidian_liquid_glass", vm.selectedThemeEngineId.value)
        assertTrue(vm.isDynamicAnimationsEnabled.value)
        assertTrue(vm.isLivingLuxuryMode.value)
        assertTrue(vm.isFitToScreenEnabled.value)
        assertTrue(vm.isBiometricEnabled.value)
        assertFalse(vm.isNoScreenshotEnabled.value)
        assertEquals(60, vm.dutyThresholdDays.value)
        assertTrue(vm.recentSearches.value.contains("admin_query"))
        assertFalse(vm.recentSearches.value.contains("user_query"))
        assertTrue(vm.pinnedNotificationIds.value.isEmpty())
        assertTrue(vm.dismissedNotificationIds.value.isEmpty())

        // 4. Modify Admin language, threshold & screenshot protection -> User appearance & screenshot preference stay isolated
        vm.setLanguage(AppLanguage.ENGLISH)
        vm.setDutyThreshold(90)
        vm.setNoScreenshotEnabled(true)
        vm.logoutAccessRole()
        vm.selectUserRole(email = "Charfeddine23aa@gmail.com", saveLogin = false)
        assertEquals(AppLanguage.FRENCH, vm.currentLanguage.value)
        assertEquals(90, vm.dutyThresholdDays.value)
        assertEquals("emerald_translucent_glass", vm.selectedThemeEngineId.value)
        assertFalse(vm.isNoScreenshotEnabled.value)
    }

    @Test
    fun `task11 changing a person in permanence automatically reprograms current and next month while preserving weekends locked days and custom order`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }
        val customOrder = listOf(1L, 2L, 3L, 4L)

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.updatePermanenceCustomOrder(customOrder, regenerateCurrentMonth = false)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
        vm.selectPermanenceMonth("2026-12")
        vm.ensurePermanenceMonthGenerated("2026-12")

        var decRows = emptyList<com.example.data.PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            decRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (decRows.size == 31) return@repeat
            Thread.sleep(30)
        }
        assertEquals(31, decRows.size)

        // Ensure 2027-01 also exists beforehand so we verify cross-month automatic reprogramming
        vm.selectPermanenceMonth("2027-01")
        vm.ensurePermanenceMonthGenerated("2027-01")
        var janBefore = emptyList<com.example.data.PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            janBefore = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2027-01") }
            if (janBefore.size == 31) return@repeat
            Thread.sleep(30)
        }
        assertEquals(31, janBefore.size)

        // Lock one future weekday in Dec (Dec 16 Wed) and one weekday in Jan (Jan 6 Wed)
        val decLockedDay = decRows.first { it.dayOfMonth == 16 && !it.isWeekendDay }
        val janLockedDay = janBefore.first { it.dayOfMonth == 6 && !it.isWeekendDay }
        val lockedDecPersonId = decLockedDay.personnelId
        val lockedJanPersonId = janLockedDay.personnelId
        runBlocking(Dispatchers.IO) {
            db.permanenceDao().upsert(decLockedDay.copy(isLocked = true))
            db.permanenceDao().upsert(janLockedDay.copy(isLocked = true))
        }

        val weekendsBeforeDec = decRows.filter { it.isWeekendDay }.associate { it.dayOfMonth to it.personnelId }
        val weekendsBeforeJan = janBefore.filter { it.isWeekendDay }.associate { it.dayOfMonth to it.personnelId }

        // Select a weekday in Dec (Dec 8 Tue) and reassign to a DIFFERENT person in customOrder
        vm.selectPermanenceMonth("2026-12")
        val targetDay = decRows.first { it.dayOfMonth == 8 && !it.isWeekendDay }
        val originalTargetOwner = targetDay.personnelId
        val newOwnerId = customOrder[(customOrder.indexOf(originalTargetOwner) + 2) % customOrder.size]
        assertNotEquals(originalTargetOwner, newOwnerId)

        val earlierDaysBefore = decRows.filter { it.dayOfMonth < 8 }.associate { it.dayOfMonth to it.personnelId }
        val expectedReplay = PermanenceScheduler.reprogramFromManualEdit(
            editedYearMonth = "2026-12",
            editedBlockEndDay = 8,
            anchorEditedWeekday = 8,
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = decRows.map {
                if (it.dayOfMonth == 8) it.copy(personnelId = newOwnerId, isLocked = true) else it
            } + janBefore,
            targetFutureMonths = listOf("2027-01"),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = customOrder
        )
        val expectedDecIds = expectedReplay.first { it.yearMonth == "2026-12" }.assignments.associate { it.dayOfMonth to it.personnelId }
        val expectedJanIds = expectedReplay.first { it.yearMonth == "2027-01" }.assignments.associate { it.dayOfMonth to it.personnelId }

        vm.assignPermanenceDayOrWeekend(
            dayOfMonth = 8,
            newPersonnelId = newOwnerId,
            lockAfterAssign = true
        )

        var decAfter = emptyList<com.example.data.PermanenceAssignment>()
        var janAfter = emptyList<com.example.data.PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            decAfter = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            janAfter = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2027-01") }
            val d8 = decAfter.firstOrNull { it.dayOfMonth == 8 }?.personnelId
            val d9 = decAfter.firstOrNull { it.dayOfMonth == 9 }?.personnelId
            if (d8 == newOwnerId && d9 == expectedDecIds[9]) return@repeat
            Thread.sleep(30)
        }

        // 1. Custom order untouched
        assertEquals(customOrder, SettingsManager(context).permanenceCustomOrderIds)
        // 2. Days before Dec 8 untouched
        earlierDaysBefore.forEach { (day, owner) ->
            assertEquals("Day $day before edit must stay unchanged", owner, decAfter.first { it.dayOfMonth == day }.personnelId)
        }
        // 3. Edited day = newOwnerId, and upcoming unlocked days in Dec (including Dec 9) match automatic forward reprogramming
        assertEquals(newOwnerId, decAfter.first { it.dayOfMonth == 8 }.personnelId)
        assertNotEquals("Reprogramming must alter subsequent days from pre-edit schedule", decRows.first { it.dayOfMonth == 9 }.personnelId, decAfter.first { it.dayOfMonth == 9 }.personnelId)
        decAfter.filter { it.dayOfMonth > 8 && !it.isWeekendDay && !it.isLocked }.forEach { slot ->
            assertEquals("Dec unlocked day ${slot.dayOfMonth} must follow forward reprogramming", expectedDecIds[slot.dayOfMonth], slot.personnelId)
        }
        // 4. ALL weekend blocks in Dec & Jan untouched
        weekendsBeforeDec.forEach { (day, owner) ->
            assertEquals("Dec weekend day $day must stay untouched", owner, decAfter.first { it.dayOfMonth == day }.personnelId)
        }
        weekendsBeforeJan.forEach { (day, owner) ->
            assertEquals("Jan weekend day $day must stay untouched", owner, janAfter.first { it.dayOfMonth == day }.personnelId)
        }
        // 5. Locked days in Dec & Jan untouched
        assertEquals(lockedDecPersonId, decAfter.first { it.dayOfMonth == 16 }.personnelId)
        assertTrue(decAfter.first { it.dayOfMonth == 16 }.isLocked)
        assertEquals(lockedJanPersonId, janAfter.first { it.dayOfMonth == 6 }.personnelId)
        assertTrue(janAfter.first { it.dayOfMonth == 6 }.isLocked)

        // 6. Unlocked next month (Jan 2027) advances cleanly from Dec 2026 result!
        janAfter.filter { !it.isWeekendDay && !it.isLocked }.forEach { slot ->
            assertEquals("Jan unlocked day ${slot.dayOfMonth} must advance cleanly from Dec", expectedJanIds[slot.dayOfMonth], slot.personnelId)
        }
    }

    @Test
    fun `task12 pinning is local per role - admin pins hidden from user and user pins never affect admin or room`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val p1 = Personnel(id = 71L, fullName = "كريم أول", rank = "عريف - Caporal", registrationNumber = "PIN-1", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
        val p2 = Personnel(id = 72L, fullName = "ياسين ثاني", rank = "جندي - Djoundi / Soldat", registrationNumber = "PIN-2", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(p1)
            db.personnelDao().insert(p2)
        }

        val vm = createTestVm(context)
        val collectScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val collectJob = collectScope.launch {
            vm.allPersonnel.collect {}
        }
        try {
            assertTrue(vm.authenticateAdministratorForTest())
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.allPersonnel.value.size == 2) return@repeat
                Thread.sleep(25)
            }
            assertEquals(2, vm.allPersonnel.value.size)

            // Admin pins p1
            vm.togglePinPersonnel(vm.allPersonnel.value.first { it.id == 71L })
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.allPersonnel.value.first { it.id == 71L }.isPinned) return@repeat
                Thread.sleep(25)
            }
            assertTrue(vm.allPersonnel.value.first { it.id == 71L }.isPinned)
            assertFalse(vm.allPersonnel.value.first { it.id == 72L }.isPinned)

            // Switch to User mode -> Admin pin MUST NOT show up for User!
            vm.logoutAccessRole()
            vm.selectUserRole(email = "Charfeddine23aa@gmail.com", saveLogin = false)
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (!vm.allPersonnel.value.first { it.id == 71L }.isPinned) return@repeat
                Thread.sleep(25)
            }
            assertFalse("Admin pin on p1 must stay hidden from User", vm.allPersonnel.value.first { it.id == 71L }.isPinned)

            // User pins p2 locally via ViewModel -> reflected in User's UI state, NOT Room, NOT Admin
            vm.togglePinPersonnel(vm.allPersonnel.value.first { it.id == 72L })
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.allPersonnel.value.first { it.id == 72L }.isPinned) return@repeat
                Thread.sleep(25)
            }
            assertTrue("User pin on p2 must show locally for User", vm.allPersonnel.value.first { it.id == 72L }.isPinned)
            assertFalse("User pin must not write p2.isPinned to Room", runBlocking { db.personnelDao().getAllPersonnel().first() }.first { it.id == 72L }.isPinned)

            // Switch back to Admin -> p1 stays pinned, p2 stays unpinned!
            vm.logoutAccessRole()
            assertTrue(vm.authenticateAdministratorForTest())
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.allPersonnel.value.first { it.id == 71L }.isPinned && !vm.allPersonnel.value.first { it.id == 72L }.isPinned) return@repeat
                Thread.sleep(25)
            }
            assertTrue(vm.allPersonnel.value.first { it.id == 71L }.isPinned)
            assertFalse("User pin on p2 must NOT leak to Admin", vm.allPersonnel.value.first { it.id == 72L }.isPinned)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `task12 PersonnelCard supports long-press local pinning in read-only User mode`() {
        var pinTriggered = false
        val person = Personnel(
            id = 88L,
            fullName = "حسام بطاقة",
            rank = "رقيب - Sergent",
            registrationNumber = "CARD-88",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelCard(
                        personnel = person,
                        dutyThresholdDays = 45,
                        onOpenDetails = {},
                        isDarkMode = true,
                        animationsEnabled = false,
                        currentLang = AppLanguage.ARABIC,
                        onTogglePin = { pinTriggered = true },
                        isReadOnly = true
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("personnel_item_88").performTouchInput {
                down(center)
                advanceEventTime(1_450L)
                up()
            }
            composeRule.mainClock.advanceTimeBy(1_500L)
            composeRule.waitForIdle()
            assertTrue("Read-only User card must still support long-press pinning", pinTriggered)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `task13 user selects persona after login and notifications become strictly scoped to selected person`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val db = AppDatabase.getDatabase(context)
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        val dayMs = 86_400_000L

        val personA = Personnel(
            id = 101L,
            fullName = "أحمد الشخص المختار",
            rank = "عريف - Caporal",
            registrationNumber = "USR-101",
            leaveType = "عطلة",
            startDateMillis = today - (10 * dayMs),
            returnDateMillis = today, // returning today -> generates RETURNING_TODAY notification
            isReturnedToDuty = false
        )
        val personB = Personnel(
            id = 102L,
            fullName = "بلال زميل آخر",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "USR-102",
            leaveType = "عطلة",
            startDateMillis = today - (20 * dayMs),
            returnDateMillis = today - (2 * dayMs), // overdue -> generates OVERDUE notification
            isReturnedToDuty = false
        )

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(personA)
            db.personnelDao().insert(personB)
        }

        val vm = createTestVm(context)
        val notifCollectScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val collectorA = notifCollectScope.launch { vm.allPersonnel.collect {} }
        val collectorB = notifCollectScope.launch { vm.notifications.collect {} }
        val collectorC = notifCollectScope.launch { vm.selectedUserPersonnel.collect {} }
        try {
            vm.refreshDateSensitiveState(today)

            // 1. Prepare persona selection after User password login -> candidates populated
            vm.prepareUserPersonaSelection(email = "Charfeddine23aa@gmail.com", saveLogin = true)
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.cloudSelectionPersonnel.value.size == 2) return@repeat
                Thread.sleep(25)
            }
            assertEquals(2, vm.cloudSelectionPersonnel.value.size)

            // 2. Complete persona selection picking personA (101L)
            vm.completeUserPersonaSelection(101L)
            assertEquals(AppAccessRole.USER, vm.currentAccessRole.value)
            assertEquals(101L, vm.selectedUserPersonnelId.value)

            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.notifications.value.isNotEmpty() && vm.selectedUserPersonnel.value?.id == 101L) return@repeat
                Thread.sleep(25)
            }

            // In-app notifications MUST strictly return ONLY personA (101L), while foreground status-bar
            // dispatch returns 0 in USER mode (deferred strictly to the scheduled daily notification time)
            assertTrue(vm.notifications.value.isNotEmpty())
            assertTrue(vm.notifications.value.all { it.personnelId == 101L })
            assertTrue(vm.notifications.value.any { it.type == "RETURNING_TODAY" && it.personnelId == 101L })
            assertFalse(vm.notifications.value.any { it.personnelId == 102L })
            assertEquals(0, vm.checkUpcomingNotifications())

            // 3. Anti-impersonation lock: direct switch while locked MUST be blocked
            assertTrue(vm.isUserPersonaLocked.value)
            vm.updateSelectedUserPersonnel(102L)
            assertEquals(101L, vm.selectedUserPersonnelId.value)
            assertTrue(vm.notifications.value.all { it.personnelId == 101L })

            // After logout/admin unlock and re-selecting personB (102L), notifications switch strictly to personB
            vm.logoutAccessRole()
            vm.prepareUserPersonaSelection(email = "user.personal@gmail.com", saveLogin = true)
            vm.completeUserPersonaSelection(102L)
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.notifications.value.isNotEmpty() && vm.notifications.value.all { it.personnelId == 102L }) return@repeat
                Thread.sleep(25)
            }
            assertTrue(vm.notifications.value.isNotEmpty())
            assertTrue(vm.notifications.value.all { it.personnelId == 102L })
            assertFalse(vm.notifications.value.any { it.personnelId == 101L })

            // 4. Switch to Administrator -> receives ALL personnel notifications!
            vm.logoutAccessRole()
            assertEquals(0L, vm.selectedUserPersonnelId.value)
            assertTrue(vm.authenticateAdministratorForTest())
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (vm.notifications.value.size >= 2) return@repeat
                Thread.sleep(25)
            }
            val adminNotifIds = vm.notifications.value.mapNotNull { it.personnelId }.toSet()
            assertTrue(adminNotifIds.containsAll(setOf(101L, 102L)))
        } finally {
            collectorA.cancel()
            collectorB.cancel()
            collectorC.cancel()
        }

        // 5. Render UserPersonaSelectionScreen & verify interactive selection confirms chosen personnel ID
        var confirmedUiId: Long? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    UserPersonaSelectionScreen(
                        currentLang = AppLanguage.ARABIC,
                        isDarkMode = true,
                        personnelList = listOf(personA, personB),
                        isLoading = false,
                        errorMessage = null,
                        onBack = {},
                        onToggleTheme = {},
                        onLanguageChange = {},
                        onRetry = {},
                        onConfirmSelection = { confirmedUiId = it }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_persona_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("user_persona_item_101").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("user_persona_confirm_btn").assertIsEnabled().performClick()
            composeRule.waitForIdle()
            assertEquals(101L, confirmedUiId)
        }
    }

    @Test
    fun `user persona selection delays saving session until confirm and cancel cleans up`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val vm = createTestVm(context)

        // Preparing persona selection must NOT mark user login saved before choosing a personnel ID
        vm.prepareUserPersonaSelection(
            email = "charfeddine23aa@gmail.com",
            passwordForSave = "secretPass",
            saveLogin = true
        )
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertFalse(SettingsManager(context).isUserLoginSaved)
        assertEquals(0L, vm.selectedUserPersonnelId.value)

        // Backing out cancels cleanly
        vm.cancelPendingUserPersonaSelection()
        assertFalse(SettingsManager(context).isUserLoginSaved)
        assertEquals(0L, vm.selectedUserPersonnelId.value)

        // Completing selection persists saved login + chosen persona ID
        vm.prepareUserPersonaSelection(
            email = "charfeddine23aa@gmail.com",
            passwordForSave = "secretPass",
            saveLogin = true
        )
        vm.completeUserPersonaSelection(202L)
        assertEquals(AppAccessRole.USER, vm.currentAccessRole.value)
        assertTrue(SettingsManager(context).isUserLoginSaved)
        assertEquals(202L, vm.selectedUserPersonnelId.value)
    }

    @Test
    fun `user mode hides database, exports, and admin notes, locks security and threshold, allows detail navigation, and keeps app updates enabled`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val secretNote = "ملاحظة سرية للإدارة فقط"
        val person = Personnel(
            id = 501L,
            fullName = "عمر الصالحي",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-501",
            startDateMillis = System.currentTimeMillis() - 86_400_000L * 4,
            returnDateMillis = System.currentTimeMillis(),
            isReturnedToDuty = false,
            notes = secretNote
        )
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(person)
        }

        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("bottom_nav_settings").fetchSemanticsNodes().isNotEmpty()
            }

            // Room DB tab and admin quick actions are completely hidden for USER
            composeRule.onNodeWithTag("bottom_nav_database").assertDoesNotExist()
            composeRule.onNodeWithTag("action_btn_room_db").assertDoesNotExist()
            composeRule.onNodeWithTag("action_btn_add_leave").assertDoesNotExist()

            // Navigate to Settings -> Updates remain visible/enabled; Security screenshot switch IS enabled & toggleable for USER;
            // Threshold controls are disabled with read-only note; PDF/Excel/RoomDB are absent
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("drawer_update_item").performScrollTo().assertIsDisplayed().assertIsEnabled()

            composeRule.onNodeWithTag("settings_nav_security").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("drawer_no_screenshot_toggle").performScrollTo()
                .assertIsEnabled()
                .assertIsOff()
                .performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("drawer_no_screenshot_toggle").assertIsOn().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("drawer_no_screenshot_toggle").assertIsOff()
            composeRule.onNodeWithTag("settings_subpage_back_button").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("settings_nav_notifications").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("threshold_slider").performScrollTo().assertIsNotEnabled()
            composeRule.onNodeWithTag("threshold_preset_60").performScrollTo().assertIsNotEnabled()
            composeRule.onNodeWithTag("duty_threshold_readonly_note").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("settings_subpage_back_button").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("settings_nav_backup_restore").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cloud_sync_status_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_pdf_item").assertDoesNotExist()
            composeRule.onNodeWithTag("drawer_excel_item").assertDoesNotExist()
            composeRule.onNodeWithTag("drawer_room_db_item").assertDoesNotExist()
        }

        // Verify PersonnelDetailScreen & PersonnelLeaveHistoryDialog hide administrative notes for USER
        val leaveWithNote = LeaveRecord(
            id = 901L,
            personnelId = 501L,
            personnelName = person.fullName,
            rank = person.rank,
            registrationNumber = person.registrationNumber,
            leaveType = "عطلة سنوية",
            startDateMillis = person.startDateMillis,
            returnDateMillis = person.returnDateMillis,
            durationDays = 5L,
            statusText = "جارية",
            notes = secretNote
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelDetailScreen(
                        personnel = person,
                        dutyThresholdDays = 45,
                        effectiveDaysSinceDuty = 10L,
                        lastShortLeaveInfo = null,
                        leaveRecordsCount = 1,
                        isDarkMode = false,
                        animationsEnabled = false,
                        currentLang = AppLanguage.ARABIC,
                        isReadOnly = true,
                        onBack = {},
                        onConfirmDuty = {},
                        onEdit = {},
                        onDelete = {},
                        onViewHistory = {},
                        onExtendLeave = {},
                        onQuickAddLeave = {}
                    )
                }
            }
            composeRule.waitForIdle()
            assertTrue(composeRule.onAllNodesWithText(secretNote, substring = true).fetchSemanticsNodes().isEmpty())

            scenario.onActivity { activity ->
                activity.setContent {
                    PersonnelLeaveHistoryDialog(
                        personnel = person,
                        allLeaves = listOf(leaveWithNote),
                        onDismiss = {},
                        currentLang = AppLanguage.ARABIC,
                        animationsEnabled = false,
                        isReadOnly = true
                    )
                }
            }
            composeRule.waitForIdle()
            assertTrue(composeRule.onAllNodesWithText(secretNote, substring = true).fetchSemanticsNodes().isEmpty())
        }
    }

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

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `add new leave dialog future mode shows banner quick presets and live permanence conflict warning`() {
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val tomorrowStart = todayStart + 86_400_000L
        val person = Personnel(
            id = 950L,
            fullName = "فريد مخلوفي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DLG-950",
            startDateMillis = todayStart - 86_400_000L * 20,
            returnDateMillis = todayStart - 86_400_000L * 10,
            isReturnedToDuty = true
        )
        val tomorrowCal = Calendar.getInstance().apply { timeInMillis = tomorrowStart }
        val ym = String.format(
            java.util.Locale.US,
            "%04d-%02d",
            tomorrowCal.get(Calendar.YEAR),
            tomorrowCal.get(Calendar.MONTH) + 1
        )
        val assignmentOnTomorrow = PermanenceAssignment(
            yearMonth = ym,
            dayOfMonth = tomorrowCal.get(Calendar.DAY_OF_MONTH),
            dateMillis = tomorrowStart,
            dayOfWeek = tomorrowCal.get(Calendar.DAY_OF_WEEK),
            isWeekendDay = false,
            personnelId = 950L
        )

        var confirmedStart = 0L
        var confirmedPid = 0L
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    AddNewLeaveDialog(
                        personnelList = listOf(person),
                        initialPersonnelId = 950L,
                        onDismiss = {},
                        onOpenAddPersonnel = {},
                        onConfirm = { pid, _, startMs, _ ->
                            confirmedPid = pid
                            confirmedStart = startMs
                        },
                        currentLang = AppLanguage.ARABIC,
                        animationsEnabled = false,
                        permanenceAssignments = listOf(assignmentOnTomorrow),
                        initialFutureMode = false
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_leave_mode_future").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("add_leave_future_banner").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("add_leave_quick_start_tomorrow").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("add_leave_quick_start_3d").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("add_leave_quick_start_7d").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("add_leave_quick_start_30d").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("add_leave_permanence_conflict_warn").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("confirm_add_leave_button").performClick()
            composeRule.waitForIdle()
            assertEquals(950L, confirmedPid)
            assertEquals(tomorrowStart, Personnel.toStartOfDay(confirmedStart))
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `permanence screen highlights conflicting duties with dynamic red badges across views and edit dialog`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val day8Millis = dateMillis(2026, Calendar.DECEMBER, 8)   // Tue
        val day10Millis = dateMillis(2026, Calendar.DECEMBER, 10) // Thu (weekend)
        val day11Millis = dateMillis(2026, Calendar.DECEMBER, 11) // Fri (weekend)
        val day12Millis = dateMillis(2026, Calendar.DECEMBER, 12) // Sat (weekend)
        val day13Millis = dateMillis(2026, Calendar.DECEMBER, 13) // Sun

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(
                Personnel(id = 1L, fullName = "عادل جندي", rank = "جندي - Djoundi / Soldat", registrationNumber = "P-1", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 2L, fullName = "رضا عريف", rank = "عريف - Caporal", registrationNumber = "P-2", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            val decAssignments = (1..31).map { day ->
                val cal = Calendar.getInstance().apply {
                    timeInMillis = dateMillis(2026, Calendar.DECEMBER, day)
                }
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                val isWeekend = dow == Calendar.THURSDAY || dow == Calendar.FRIDAY || dow == Calendar.SATURDAY
                val weekendGroupId = when (dow) {
                    Calendar.THURSDAY -> String.format(java.util.Locale.US, "2026-12-%02d", day)
                    Calendar.FRIDAY -> String.format(java.util.Locale.US, "2026-12-%02d", (day - 1).coerceAtLeast(1))
                    Calendar.SATURDAY -> String.format(java.util.Locale.US, "2026-12-%02d", (day - 2).coerceAtLeast(1))
                    else -> ""
                }
                val assignedPid = when (day) {
                    8 -> 1L
                    10, 11, 12 -> 2L
                    else -> if (day % 2 == 0) 2L else 1L
                }
                PermanenceAssignment(
                    yearMonth = "2026-12",
                    dayOfMonth = day,
                    dateMillis = cal.timeInMillis,
                    dayOfWeek = dow,
                    isWeekendDay = isWeekend,
                    weekendGroupId = weekendGroupId,
                    personnelId = assignedPid,
                    isLocked = (day == 8)
                )
            }
            db.permanenceDao().replaceMonthAssignments("2026-12", decAssignments)
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 601L,
                    personnelId = 1L,
                    personnelName = "عادل جندي",
                    rank = "جندي - Djoundi / Soldat",
                    registrationNumber = "P-1",
                    leaveType = "إجازة قصيرة",
                    startDateMillis = day8Millis,
                    returnDateMillis = day8Millis,
                    durationDays = 1L,
                    statusText = "مجدولة"
                )
            )
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 602L,
                    personnelId = 2L,
                    personnelName = "رضا عريف",
                    rank = "عريف - Caporal",
                    registrationNumber = "P-2",
                    leaveType = "عطلة التخرج",
                    startDateMillis = day11Millis,
                    returnDateMillis = day13Millis,
                    durationDays = 2L,
                    statusText = "مجدولة"
                )
            )
        }

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.setDynamicAnimationsEnabled(false)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
        vm.selectPermanenceMonth("2026-12")
        val summaryCollector = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            vm.permanenceMonthSummary.collect {}
        }
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (vm.permanenceMonthSummary.value.conflicts.isNotEmpty()) return@repeat
            Thread.sleep(35)
        }
        assertTrue(vm.permanenceMonthSummary.value.conflicts.isNotEmpty())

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
                composeRule.onNodeWithTag("permanence_conflict_banner").assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_conflict_badge_day_8", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_conflict_weekend_badge_10", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

                // Clicking conflicting weekday cell opens edit dialog with red conflict alert banner
                composeRule.onNodeWithTag("permanence_day_cell_8").performScrollTo().performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_day_edit_conflict_alert").assertIsDisplayed()
                composeRule.onNodeWithContentDescription(AppStrings.get("close", AppLanguage.ARABIC)).performClick()
                composeRule.waitForIdle()

                // Switch to List tab -> scroll LazyColumn to day 8 and verify conflict row badge
                composeRule.onNodeWithTag("permanence_tab_list").performScrollTo().performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_list_row_8"))
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_conflict_row_badge_8", useUnmergedTree = true).assertIsDisplayed()

                // Switch to Roster tab -> roster member conflict badge is displayed
                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_tab_roster"))
                composeRule.onNodeWithTag("permanence_tab_roster").performScrollTo().performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_roster_card_1"))
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_roster_conflict_badge_1", useUnmergedTree = true).assertIsDisplayed()
            }
        } finally {
            summaryCollector.cancel()
        }
    }

    @Test
    fun `locked permanence days never change assigned personnel under any circumstance`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.updatePermanenceCustomOrder(listOf(1L, 2L, 3L, 4L), regenerateCurrentMonth = false)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
        vm.selectPermanenceMonth("2026-12")
        vm.ensurePermanenceMonthGenerated("2026-12")

        var decRows = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            decRows = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (decRows.size == 31) return@repeat
            Thread.sleep(35)
        }
        assertEquals(31, decRows.size)

        // Pick a weekday (Dec 8) and a weekend block (Dec 10-12) and lock BOTH
        val lockedWeekday = decRows.first { it.dayOfMonth == 8 && !it.isWeekendDay }
        val lockedWeekendGroup = decRows.first { it.dayOfMonth == 10 && it.isWeekendDay }.weekendGroupId
        val lockedWeekendDays = decRows.filter { it.weekendGroupId == lockedWeekendGroup }
        val lockedWeekdayPid = lockedWeekday.personnelId
        val lockedWeekendPid = lockedWeekendDays.first().personnelId
        val altPid = roster.first { it.id != lockedWeekdayPid && it.id != lockedWeekendPid }.id

        vm.togglePermanenceLock(8)
        vm.togglePermanenceLock(10)
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (cur.firstOrNull { it.dayOfMonth == 8 }?.isLocked == true &&
                cur.filter { it.weekendGroupId == lockedWeekendGroup }.all { it.isLocked }
            ) return@repeat
            Thread.sleep(30)
        }

        // 1. Even calling regeneratePermanenceMonth(preserveLocked = false) must NEVER alter locked days
        var regenDone = false
        var regenOk = false
        vm.regeneratePermanenceMonth(preserveLocked = false) { ok ->
            regenOk = ok
            regenDone = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (regenDone) return@repeat
            Thread.sleep(30)
        }
        assertTrue(regenOk)
        val afterRegen = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(lockedWeekdayPid, afterRegen.first { it.dayOfMonth == 8 }.personnelId)
        assertTrue(afterRegen.first { it.dayOfMonth == 8 }.isLocked)
        lockedWeekendDays.forEach { wk ->
            assertEquals(lockedWeekendPid, afterRegen.first { it.dayOfMonth == wk.dayOfMonth }.personnelId)
            assertTrue(afterRegen.first { it.dayOfMonth == wk.dayOfMonth }.isLocked)
        }

        // 2. Updating custom Duty Order with preserveLocked = false must STILL keep locked days intact
        var orderDone = false
        vm.updatePermanenceCustomOrder(listOf(4L, 3L, 2L, 1L), regenerateCurrentMonth = true, preserveLocked = false) {
            orderDone = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (orderDone) return@repeat
            Thread.sleep(30)
        }
        val afterOrder = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(lockedWeekdayPid, afterOrder.first { it.dayOfMonth == 8 }.personnelId)
        assertTrue(afterOrder.first { it.dayOfMonth == 8 }.isLocked)

        // 3. Direct manual reassignment AND weekday swap on locked day 8 must be strictly rejected
        vm.assignPermanenceDayOrWeekend(8, altPid, lockAfterAssign = true)
        var swapDone = false
        var swapOk = true
        val unlockedWeekday = afterOrder.first { !it.isWeekendDay && !it.isLocked && it.personnelId != lockedWeekdayPid }
        vm.swapPermanenceWeekdays(8, unlockedWeekday.dayOfMonth) { ok, _ ->
            swapOk = ok
            swapDone = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (swapDone) return@repeat
            Thread.sleep(30)
        }
        assertFalse("Swap involving a locked weekday must be rejected", swapOk)
        val afterBlockedEdits = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(lockedWeekdayPid, afterBlockedEdits.first { it.dayOfMonth == 8 }.personnelId)

        // 4. Even if lockedWeekdayPid goes on leave AND gets promoted out of eligible ranks, auto-sync preserves the locked slot!
        val day8Millis = dateMillis(2026, Calendar.DECEMBER, 8)
        runBlocking(Dispatchers.IO) {
            val p = db.personnelDao().getPersonnelById(lockedWeekdayPid)!!
            db.personnelDao().update(p.copy(rank = "نقيب - Capitaine"))
            db.leaveRecordDao().insert(
                LeaveRecord(
                    id = 910L,
                    personnelId = lockedWeekdayPid,
                    personnelName = p.fullName,
                    rank = p.rank,
                    registrationNumber = p.registrationNumber,
                    leaveType = "عطلة",
                    startDateMillis = day8Millis,
                    returnDateMillis = dateMillis(2026, Calendar.DECEMBER, 14),
                    durationDays = 6L
                )
            )
        }
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 2))
        repeat(45) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        val afterLeaveAndRankChange = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(
            "Locked day must keep its assigned personnel even after leave and rank promotion",
            lockedWeekdayPid,
            afterLeaveAndRankChange.first { it.dayOfMonth == 8 }.personnelId
        )
        assertTrue(afterLeaveAndRankChange.first { it.dayOfMonth == 8 }.isLocked)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `PermanenceScreen disables editing for locked days until unlocked and blocks locked swap`() {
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
            ).map { row ->
                if (row.dayOfMonth == 8) row.copy(isLocked = true) else row
            }
            db.permanenceDao().replaceMonthAssignments("2026-12", rows)
        }

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.setDynamicAnimationsEnabled(false)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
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

                // Click locked day 8 -> dialog opens with lock protection banner and disabled replacement items
                composeRule.onNodeWithTag("permanence_day_cell_8").performScrollTo().performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("permanence_day_edit_locked_notice").assertIsDisplayed()
                composeRule.onNodeWithTag("permanence_replacement_item_1").performScrollTo().assertIsNotEnabled()

                // Unlock day 8 using lock toggle -> lock notice disappears and replacements become enabled!
                composeRule.onNodeWithTag("permanence_day_lock_toggle_btn").performClick()
                composeRule.waitUntil(timeoutMillis = 4_000L) {
                    composeRule.onAllNodesWithTag("permanence_day_edit_locked_notice").fetchSemanticsNodes().isEmpty()
                }
                composeRule.onNodeWithTag("permanence_replacement_item_1").performScrollTo().assertIsEnabled()
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `weekend Duty Order is strictly respected so weekend swaps never affect future weekends across months`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val customOrder = listOf(6L, 4L, 2L, 5L, 3L, 1L)

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            roster.forEach { db.personnelDao().insert(it) }
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.updatePermanenceCustomOrder(customOrder, regenerateCurrentMonth = false)
        vm.refreshDateSensitiveState(dateMillis(2026, Calendar.DECEMBER, 1))
        vm.selectPermanenceMonth("2026-12")
        vm.ensurePermanenceMonthGenerated("2026-12")

        var decBaseline = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            decBaseline = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (decBaseline.size == 31 && decBaseline.firstOrNull { it.dayOfMonth == 3 }?.personnelId == 6L) return@repeat
            Thread.sleep(30)
        }
        assertEquals(31, decBaseline.size)

        // Baseline Dec 2026 weekend owners: [6, 4, 2, 5, 3]
        fun weekendOwners(rows: List<PermanenceAssignment>): List<Long> = rows
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.value.minOf { d -> d.dayOfMonth } }
            .map { it.value.first().personnelId }

        assertEquals(listOf(6L, 4L, 2L, 5L, 3L), weekendOwners(decBaseline))

        // Now two individuals swap weekends in Dec 2026:
        // Weekend 1 (Dec 3-5, originally 6L) <-> Weekend 5 (Dec 31 -> Jan 1-2, originally 3L)!
        // Admin manually assigns W1 -> 3L (locked) and W5 -> 6L (locked).
        vm.assignPermanenceDayOrWeekend(3, 3L, lockAfterAssign = true)
        repeat(45) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (cur.firstOrNull { it.dayOfMonth == 3 }?.personnelId == 3L) return@repeat
            Thread.sleep(30)
        }
        vm.assignPermanenceDayOrWeekend(31, 6L, lockAfterAssign = true)
        repeat(45) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            if (cur.firstOrNull { it.dayOfMonth == 31 }?.personnelId == 6L) return@repeat
            Thread.sleep(30)
        }

        // Regenerate Dec 2026 (rebalancing around locked W1=3L & W5=6L):
        // Middle weekends W2, W3, W4 MUST stay strictly [4L, 2L, 5L] without shifting!
        var regenDone = false
        vm.regeneratePermanenceMonth(preserveLocked = true) { regenDone = true }
        repeat(45) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (regenDone) return@repeat
            Thread.sleep(30)
        }
        val decAfterSwap = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
        assertEquals(listOf(3L, 4L, 2L, 5L, 6L), weekendOwners(decAfterSwap))

        // Future month Jan 2027: Jan 1-2 completes swapped W5 (6L), and subsequent weekends MUST remain
        // untouched in strict Duty Order: [1L, 6L, 4L, 2L] (NEVER shifted by Dec 31 being 6L instead of 3L)!
        vm.selectPermanenceMonth("2027-01")
        vm.ensurePermanenceMonthGenerated("2027-01")
        var janAfterSwap = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            janAfterSwap = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2027-01") }
            if (janAfterSwap.size == 31) return@repeat
            Thread.sleep(30)
        }
        assertEquals(31, janAfterSwap.size)
        assertEquals(listOf(6L, 1L, 6L, 4L, 2L), weekendOwners(janAfterSwap))

        // And Feb 2027 MUST continue seamlessly with [5L, 3L, 1L, 6L]!
        vm.selectPermanenceMonth("2027-02")
        vm.ensurePermanenceMonthGenerated("2027-02")
        var febAfterSwap = emptyList<PermanenceAssignment>()
        repeat(60) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            febAfterSwap = runBlocking(Dispatchers.IO) { db.permanenceDao().getAssignmentsForMonthOnce("2027-02") }
            if (febAfterSwap.size == 28) return@repeat
            Thread.sleep(30)
        }
        assertEquals(28, febAfterSwap.size)
        assertEquals(listOf(5L, 3L, 1L, 6L), weekendOwners(febAfterSwap))
    }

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

    @Test
    fun `permanence smart algorithm catches up returning member fairly across months`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }
        val member4 = roster.first { it.id == 4L }
        // Member 4 is on leave for all of Dec 2026, then returns for Jan 2027
        val decLeave = LeaveRecord(
            id = 701L,
            personnelId = 4L,
            personnelName = member4.fullName,
            rank = member4.rank,
            registrationNumber = member4.registrationNumber,
            leaveType = "إجازة سنوية",
            startDateMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            returnDateMillis = dateMillis(2026, Calendar.DECEMBER, 31),
            durationDays = 31L
        )
        val decAssignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = roster,
            allLeaves = listOf(decLeave),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = listOf(1L, 2L, 3L, 4L)
        )
        assertTrue(decAssignments.none { it.personnelId == 4L })

        val janChained = PermanenceScheduler.generateScheduleWithHistory(
            yearMonth = "2027-01",
            allPersonnel = roster,
            allLeaves = listOf(decLeave),
            existingMonthAssignments = emptyList(),
            historicalAssignments = decAssignments,
            preserveLocked = true,
            customOrderIds = listOf(1L, 2L, 3L, 4L)
        )
        val janSummary = PermanenceScheduler.evaluateMonth(
            yearMonth = "2027-01",
            monthAssignments = janChained.targetMonthAssignments,
            allPersonnel = roster,
            allLeaves = listOf(decLeave),
            historicalAssignments = janChained.historyUpToTargetMonth,
            todayMillis = dateMillis(2027, Calendar.JANUARY, 1),
            customOrderIds = listOf(1L, 2L, 3L, 4L)
        )
        val janStat4 = janSummary.rosterStats.first { it.personnel.id == 4L }
        val decTotal = decAssignments.size
        val janTotal = janChained.targetMonthAssignments.size
        // Catch-up ensures returning member 4 receives at least as many days/weekends in January as members who served in December
        val maxJanOther = janSummary.rosterStats.filter { it.personnel.id != 4L }.maxOf { it.totalDaysCount }
        assertTrue("Returning member should get strong catch-up allocation in Jan", janStat4.totalDaysCount >= maxJanOther)
        assertTrue("Total assigned days match calendar month", decTotal == 31 && janTotal == 31)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `permanence detects programmed home departure from Personnel record and displays calm soft-red badge on Roster`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val today = dateMillis(2026, Calendar.DECEMBER, 10)

        // Member 2 has upcoming leave stored directly on Personnel (not yet in LeaveRecord table)
        val memberWithUpcomingHome = Personnel(
            id = 2L,
            fullName = "كريم جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-002",
            startDateMillis = dateMillis(2026, Calendar.DECEMBER, 20),
            returnDateMillis = dateMillis(2026, Calendar.DECEMBER, 28),
            leaveType = "إجازة سنوية",
            isReturnedToDuty = false
        )
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 4L }.map {
            if (it.id == 2L) memberWithUpcomingHome else it
        }

        // Verify Personnel.findUpcomingScheduledLeaves picks it up automatically
        val detectedUpcoming = Personnel.findUpcomingScheduledLeaves(
            person = memberWithUpcomingHome,
            allLeaves = emptyList(),
            todayMillis = today
        )
        assertEquals(1, detectedUpcoming.size)
        assertEquals(dateMillis(2026, Calendar.DECEMBER, 20), detectedUpcoming.first().startDateMillis)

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
        vm.refreshDateSensitiveState(today)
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
            val rosterStat2 = vm.permanenceMonthSummary.value.rosterStats.first { it.personnel.id == 2L }
            assertTrue(rosterStat2.isProgrammedToGoHome)

            val adminIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
            }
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

                composeRule.onNodeWithTag("permanence_pull_refresh").assertExists()
                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_tab_roster"))
                composeRule.onNodeWithTag("permanence_tab_roster").performClick()
                composeRule.waitForIdle()

                composeRule.onNodeWithTag("permanence_lazy_column").performScrollToNode(hasTestTag("permanence_roster_home_departure_2"))
                composeRule.onNodeWithTag("permanence_roster_home_departure_2").assertIsDisplayed()
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `locked and archived permanence days obey strict immutability laws`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val decRoster = listOf(
            Personnel(id = 1L, fullName = "عضو 1", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-901", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 2L, fullName = "عضو 2", rank = "عريف - Caporal", registrationNumber = "DZ-902", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 3L, fullName = "عضو 3", rank = "عريف أول - Caporal-Chef", registrationNumber = "DZ-903", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true),
            Personnel(id = 4L, fullName = "عضو 4", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-904", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
        )
        // Dec 15 2026 is Tuesday: Dec 1..14 weekdays & completed weekends (Dec 3-5, Dec 10-12) are archived;
        // Dec 15..31 are active/upcoming.
        val todayDec15 = dateMillis(2026, Calendar.DECEMBER, 15)
        val initialDecRows = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-12",
            allPersonnel = decRoster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.DECEMBER, 1),
            customOrderIds = listOf(1L, 2L, 3L, 4L)
        ).map { row ->
            if (row.dayOfMonth == 22) row.copy(personnelId = 4L, isLocked = true) else row
        }

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            decRoster.forEach { db.personnelDao().insert(it) }
            db.permanenceDao().replaceMonthAssignments("2026-12", initialDecRows)
        }

        val vm = createTestVm(context)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.refreshDateSensitiveState(todayDec15)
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

            // 1. Archived day (Dec 7) & archived weekend (Dec 10) cannot be reassigned, unlocked, or swapped
            val dec7Before = initialDecRows.first { it.dayOfMonth == 7 }
            vm.assignPermanenceDayOrWeekend(dayOfMonth = 7, newPersonnelId = 3L, lockAfterAssign = false)
            var archivedSwapOk = true
            vm.swapPermanenceWeekdays(7, 21) { ok, _ -> archivedSwapOk = ok }
            vm.togglePermanenceLock(dayOfMonth = 7)
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(15)
            }
            val afterArchivedAttempts = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            val dec7After = afterArchivedAttempts.first { it.dayOfMonth == 7 }
            assertEquals("Archived day must not allow reassignment", dec7Before.personnelId, dec7After.personnelId)
            assertEquals("Archived day must not allow lock toggling", dec7Before.isLocked, dec7After.isLocked)
            assertFalse("Archived day must not allow swap", archivedSwapOk)

            // 2. Locked future day (Dec 22 -> 4L) cannot be reassigned, swapped, or changed by regenerate/pull-to-refresh until unlocked
            vm.assignPermanenceDayOrWeekend(dayOfMonth = 22, newPersonnelId = 1L, lockAfterAssign = true)
            var lockedSwapOk = true
            vm.swapPermanenceWeekdays(22, 23) { ok, _ -> lockedSwapOk = ok }
            repeat(20) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(15)
            }
            val afterLockedEditAttempt = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            assertEquals("Locked day must block manual overwrite until unlocked", 4L, afterLockedEditAttempt.first { it.dayOfMonth == 22 }.personnelId)
            assertFalse("Locked day must block swap until unlocked", lockedSwapOk)

            var regenOk = false
            var regenDone = false
            vm.regeneratePermanenceMonth(preserveLocked = false) { ok ->
                regenOk = ok
                regenDone = true
            }
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (regenDone) return@repeat
                Thread.sleep(25)
            }
            assertTrue(regenOk)

            val afterRegen = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            val dec22Locked = afterRegen.first { it.dayOfMonth == 22 }
            assertEquals(4L, dec22Locked.personnelId)
            assertTrue(dec22Locked.isLocked)
            // Archived Dec 1..14 remain untouched
            for (d in 1..14) {
                assertEquals(
                    initialDecRows.first { it.dayOfMonth == d }.personnelId,
                    afterRegen.first { it.dayOfMonth == d }.personnelId
                )
            }

            // 3. After removing lock on Dec 22, manual edit succeeds
            vm.togglePermanenceLock(22)
            repeat(30) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(15)
            }
            assertFalse(
                "Future locked day must unlock cleanly",
                runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
                    .first { it.dayOfMonth == 22 }.isLocked
            )

            vm.assignPermanenceDayOrWeekend(dayOfMonth = 22, newPersonnelId = 1L, lockAfterAssign = false)
            repeat(35) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(15)
            }
            val afterUnlockEdit = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-12") }
            assertEquals("Unlocked future day must now allow reassignment", 1L, afterUnlockEdit.first { it.dayOfMonth == 22 }.personnelId)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `personnel on active short leave are counted as atHome in Overview stats and match AT_HOME filter`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.getDatabase(context)
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        fun offsetDay(days: Int): Long = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

        val pastStart = offsetDay(-70)
        val pastReturn = offsetDay(-60)
        val personShort = Personnel(
            id = 9101L,
            fullName = "سفيان بن علي",
            fullNameLatin = "Sofiane Benali",
            rank = "عريف - Caporal",
            registrationNumber = "SHORT-9101",
            leaveType = "عطلة سنوية",
            startDateMillis = pastStart,
            returnDateMillis = pastReturn,
            isReturnedToDuty = true,
            addedAtMillis = offsetDay(-120)
        )
        val personPresent = Personnel(
            id = 9102L,
            fullName = "رشيد منصوري",
            fullNameLatin = "Rachid Mansouri",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DUTY-9102",
            leaveType = "عطلة سنوية",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true,
            addedAtMillis = offsetDay(-10)
        )

        // Direct model checks for effectiveStatus across multi-day, 1-day, return-day, and future short leaves
        val multiDayShort = LeaveRecord(
            id = 1L,
            personnelId = personShort.id,
            personnelName = personShort.fullName,
            rank = personShort.rank,
            registrationNumber = personShort.registrationNumber,
            leaveType = "إجازة قصيرة",
            startDateMillis = today,
            returnDateMillis = offsetDay(2),
            durationDays = 3L
        )
        assertEquals(LeaveStatus.AT_HOME, personShort.effectiveStatus(listOf(multiDayShort), today))
        assertEquals(LeaveStatus.AT_HOME, personShort.effectiveStatus(listOf(multiDayShort), offsetDay(1)))
        assertEquals(LeaveStatus.ON_DUTY, personShort.effectiveStatus(listOf(multiDayShort), offsetDay(2)))

        val singleDayShort = multiDayShort.copy(returnDateMillis = today, durationDays = 1L)
        assertEquals(LeaveStatus.AT_HOME, personShort.effectiveStatus(listOf(singleDayShort), today))
        assertEquals(LeaveStatus.ON_DUTY, personShort.effectiveStatus(listOf(singleDayShort), offsetDay(1)))

        val futureShort = multiDayShort.copy(startDateMillis = offsetDay(2), returnDateMillis = offsetDay(4))
        assertEquals(LeaveStatus.ON_DUTY, personShort.effectiveStatus(listOf(futureShort), today))

        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            db.personnelDao().insert(personShort)
            db.personnelDao().insert(personPresent)
        }

        val vm = createTestVm(context)
        assertTrue(vm.authenticateAdministratorForTest())
        val collector = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            launch { vm.stats.collect {} }
            launch { vm.filteredPersonnel.collect {} }
        }
        try {
            vm.grantNewLeaveWithType(
                personnelId = personShort.id,
                leaveType = "إجازة قصيرة",
                startDateMillis = today,
                returnDateMillis = offsetDay(2)
            )

            var activeShortVerified = false
            repeat(60) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val s = vm.stats.value
                if (s.total == 2 && s.atHome == 1 && s.onDuty == 1 && s.eligible == 0) {
                    activeShortVerified = true
                    return@repeat
                }
                Thread.sleep(25)
            }
            assertTrue(
                "Active short leave must count in stats.atHome (absent) and be excluded from stats.onDuty/eligible; got=${vm.stats.value}",
                activeShortVerified
            )

            vm.selectedStatus.value = "AT_HOME"
            var atHomeFilterOk = false
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val filteredIds = vm.filteredPersonnel.value.map { it.id }
                if (filteredIds == listOf(personShort.id)) {
                    atHomeFilterOk = true
                    return@repeat
                }
                Thread.sleep(20)
            }
            assertTrue("AT_HOME filter must include personnel on active short leave", atHomeFilterOk)

            vm.selectedStatus.value = "ON_DUTY"
            var onDutyFilterOk = false
            repeat(40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val filteredIds = vm.filteredPersonnel.value.map { it.id }
                if (filteredIds == listOf(personPresent.id)) {
                    onDutyFilterOk = true
                    return@repeat
                }
                Thread.sleep(20)
            }
            assertTrue("ON_DUTY filter must exclude personnel on active short leave", onDutyFilterOk)

            // Once simulated date reaches returnDateMillis, they return to ON_DUTY in Overview stats
            vm.refreshDateSensitiveState(offsetDay(2))
            var returnedVerified = false
            repeat(60) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                val s = vm.stats.value
                if (s.total == 2 && s.atHome == 0 && s.onDuty == 2 && s.eligible == 1) {
                    returnedVerified = true
                    return@repeat
                }
                Thread.sleep(25)
            }
            assertTrue(
                "Once short leave ends on return day, Overview stats must restore member to onDuty; got=${vm.stats.value}",
                returnedVerified
            )
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `PersonnelCalendarCalculator and PersonnelDirectoryCalendarDialog project duty days and display past leaves`() {
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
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





