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
class PermanenceConflictsAndLocksTest : PermanenceAndRoleGateTestBase() {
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

        SettingsManager(context).permanenceCustomOrderIds = customOrder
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
}
