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
class PermanenceScheduleRotationTest : PermanenceAndRoleGateTestBase() {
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
}
