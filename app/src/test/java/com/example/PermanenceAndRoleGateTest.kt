package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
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
            yearMonth = "2026-06",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.JUNE, 1)
        )
        assertEquals(30, assignments.size)
        val assignedIds = assignments.map { it.personnelId }.toSet()
        assertFalse(assignedIds.contains(7L))
        assertFalse(assignedIds.contains(8L))
        assertTrue(assignedIds.all { it in 1L..6L })
    }

    @Test
    fun `permanence assigns same person to Thu-Fri-Sat weekend avoids Tuesday clustering and maximizes fairness`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val assignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-06", // 30 days across 6 eligible personnel -> 5 days each
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.JUNE, 1)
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

        // 4. Ultra-fairness across 6 eligible people over 30 days -> spread <= 1 day
        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = "2026-06",
            monthAssignments = assignments,
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = assignments,
            todayMillis = dateMillis(2026, Calendar.JUNE, 1)
        )
        assertTrue("Expected fairness spread <= 1 day, got ${summary.fairnessSpreadDays}", summary.fairnessSpreadDays <= 1)
        assertTrue("Expected zero conflicts, got ${summary.conflicts.size}", summary.conflicts.isEmpty())
    }

    @Test
    fun `permanence keeps person with programmed leave on roster and automatically resumes upon return`() {
        val leaveStart = dateMillis(2026, Calendar.MAY, 5)
        val leaveReturn = dateMillis(2026, Calendar.MAY, 18) // back on duty May 18 onward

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
            yearMonth = "2026-05",
            allPersonnel = roster,
            allLeaves = leaves,
            todayMillis = dateMillis(2026, Calendar.MAY, 1)
        )

        val person10Days = assignments.filter { it.personnelId == 10L }.map { it.dayOfMonth }
        // Must NEVER be scheduled during leave days May 5..17
        assertTrue(person10Days.none { it in 5..17 })
        // Must still be retained in roster and scheduled after returning (May 18..31)
        assertTrue("Returning member must resume permanence after May 18", person10Days.any { it >= 18 })

        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = "2026-05",
            monthAssignments = assignments,
            allPersonnel = roster,
            allLeaves = leaves,
            historicalAssignments = assignments,
            todayMillis = dateMillis(2026, Calendar.MAY, 1)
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
        assertTrue(vm.authenticateAdministrator("charfeddine23a"))
        vm.selectPermanenceMonth("2026-06")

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

        val monthRows = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-06") }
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
        val afterWeekdaySwap = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-06") }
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
        val afterBlockedSwap = runBlocking { db.permanenceDao().getAssignmentsForMonthOnce("2026-06") }
        assertEquals(weekendDay.personnelId, afterBlockedSwap.first { it.dayOfMonth == weekendDay.dayOfMonth }.personnelId)
    }

    @Test
    fun `role gate enforces read-only user mode and unlocks admin only with charfeddine23a`() {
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

        // 3. Switch to Administrator with exact password charfeddine23a -> full mutation rights unlocked
        vm.switchAccessRole()
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertTrue(vm.authenticateAdministrator("charfeddine23a"))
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
    fun `MainActivity displays RoleGateScreen supports User read-only view and Administrator password unlock`() {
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

            // 1. Entry opens at RoleGateScreen
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_user_enter_btn").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            // 2. Entered as User (read-only): Dashboard visible, FAB hidden, Permanence tab opens read-only schedule
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("dashboard_role_pill").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_role_pill").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_fab").assertDoesNotExist()

            composeRule.onNodeWithTag("bottom_nav_permanence").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_readonly_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_order_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_swap_open_btn").assertDoesNotExist()
            composeRule.onNodeWithTag("permanence_smart_generate_btn").assertDoesNotExist()

            // 3. Switch back to Role Gate via Settings Drawer -> test Admin wrong & right password
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_nav_switch_role").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_admin_expand_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("role_admin_password_field").performScrollTo().performTextInput("wrong123")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_admin_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("role_admin_password_field")
                .performScrollTo()
                .performTextReplacement("charfeddine23a")
            composeRule.onNodeWithTag("role_admin_submit_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            // 4. Administrator unlocked -> FAB visible and Permanence edit & order tools unlocked
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("dashboard_fab").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_fab").assertIsDisplayed()

            composeRule.onNodeWithTag("bottom_nav_permanence").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_smart_generate_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_order_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_swap_open_btn").assertIsDisplayed()

            // 5. Open Custom Order Dialog, move person 2 above person 1, save & persist
            composeRule.onNodeWithTag("permanence_order_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_order_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_order_up_2").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("permanence_order_save_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("permanence_order_dialog").assertDoesNotExist()
            val savedOrder = com.example.data.SettingsManager(context).permanenceCustomOrderIds
            assertEquals(listOf(2L, 1L), savedOrder)
        }
    }

    @Test
    fun `permanence rotates weekends strictly one person per week in custom order and continues across months`() {
        val roster = sampleRosterWithMixedRanks().filter { it.id <= 6L }
        val customOrder = listOf(6L, 4L, 2L, 5L, 3L, 1L)

        // June 2026 starts Monday June 1 and has 4 weekend blocks: June 4-6, June 11-13, June 18-20, June 25-27
        val juneAssignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-06",
            allPersonnel = roster,
            allLeaves = emptyList(),
            todayMillis = dateMillis(2026, Calendar.JUNE, 1),
            customOrderIds = customOrder
        )

        val juneWeekendOwners = juneAssignments
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.value.minOf { row -> row.dayOfMonth } }
            .map { it.value.first().personnelId }

        assertEquals(listOf(6L, 4L, 2L, 5L), juneWeekendOwners)

        // First weekdays (Mon 1, Tue 2, Wed 3): since person 6 has Thu-Sat (4-6), 6 is avoided on Tue/Wed; order starts with 6 on Mon 1, then 4 on Tue 2, then 2 on Wed 3!
        val juneByDay = juneAssignments.associateBy { it.dayOfMonth }
        assertNotEquals(juneByDay[4]?.personnelId, juneByDay[2]?.personnelId) // Tue != Thu weekend
        assertNotEquals(juneByDay[4]?.personnelId, juneByDay[3]?.personnelId) // Wed != Thu weekend

        // Continuing into July 2026: weekend rotation picks up cleanly at index 4 -> 3L, 1L, then wraps 6L, 4L!
        val julyAssignments = PermanenceScheduler.generateSchedule(
            yearMonth = "2026-07",
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = juneAssignments,
            todayMillis = dateMillis(2026, Calendar.JULY, 1),
            customOrderIds = customOrder
        )

        val julyWeekendOwners = julyAssignments
            .filter { it.isWeekendDay }
            .groupBy { it.weekendGroupId }
            .entries
            .sortedBy { it.value.minOf { row -> row.dayOfMonth } }
            .map { it.value.first().personnelId }

        assertEquals(listOf(3L, 1L, 6L, 4L, 2L), julyWeekendOwners)
    }
}
