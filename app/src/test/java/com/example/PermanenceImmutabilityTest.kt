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
class PermanenceImmutabilityTest : PermanenceAndRoleGateTestBase() {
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
}
