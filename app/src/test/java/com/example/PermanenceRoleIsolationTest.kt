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
class PermanenceRoleIsolationTest : PermanenceAndRoleGateTestBase() {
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
}
