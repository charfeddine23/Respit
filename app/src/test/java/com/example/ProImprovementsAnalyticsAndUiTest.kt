package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.auth.SavedCredentialVault
import com.example.data.AppDatabase
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.ui.AppAccessRole
import com.example.ui.NotificationCenterBuilder
import com.example.ui.PersonnelViewModel
import com.example.util.AppLanguage
import com.example.util.AppUpdateManager
import com.example.util.InstallLaunchResult
import com.example.util.LeaveNotificationHelper
import com.example.util.PdfExporter
import com.example.worker.DailyAlertScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProImprovementsAnalyticsAndUiTest : ProImprovementsTestBase() {
    @Test
    fun userMode_blocksForegroundNotifications_andComputes2000DailyWindowAccurately() {
        Shadows.shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val tomorrow = startOfDayOffset(1)
        val user = Personnel(
            id = 72L,
            fullName = "أنس خفارة الغد",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-72",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        val tomorrowAssignment = PermanenceAssignment(
            id = 72L,
            yearMonth = "2026-12",
            dayOfMonth = 3,
            dateMillis = tomorrow,
            dayOfWeek = Calendar.THURSDAY,
            isWeekendDay = false,
            personnelId = 72L
        )
        runBlocking(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(context)
            db.personnelDao().insert(user)
            db.permanenceDao().upsertAll(listOf(tomorrowAssignment))
        }

        SettingsManager(context).userSettings.selectedUserPersonnelId = 72L
        val vm = PersonnelViewModel(context.applicationContext as Application)
        vm.setRobolectricTestRole(AppAccessRole.USER)
        val sentForegroundCount = vm.checkUpcomingNotifications()
        assertEquals(0, sentForegroundCount)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        assertTrue(Shadows.shadowOf(nm).allNotifications.isEmpty())

        val cal1930 = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val cal2005 = Calendar.getInstance().apply {
            timeInMillis = cal1930.timeInMillis
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 5)
        }
        assertFalse(DailyAlertScheduler.isAtOrAfterTodayScheduledTime(cal1930.timeInMillis, 20, 0))
        assertTrue(DailyAlertScheduler.isAtOrAfterTodayScheduledTime(cal2005.timeInMillis, 20, 0))

        val nextFrom1930 = Calendar.getInstance().apply {
            timeInMillis = DailyAlertScheduler.computeNextTriggerMillis(cal1930.timeInMillis, 20, 0)
        }
        assertEquals(cal1930.get(Calendar.DAY_OF_YEAR), nextFrom1930.get(Calendar.DAY_OF_YEAR))
        assertEquals(20, nextFrom1930.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextFrom1930.get(Calendar.MINUTE))

        val nextFrom2005 = Calendar.getInstance().apply {
            timeInMillis = DailyAlertScheduler.computeNextTriggerMillis(cal2005.timeInMillis, 20, 0)
        }
        assertTrue(nextFrom2005.timeInMillis > cal2005.timeInMillis)
        assertEquals(20, nextFrom2005.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun adminSettings_exposesUserAccessLogAndNotificationTime_whileUserModeLocksBoth() {
        val user = Personnel(
            id = 83L,
            fullName = "عمر الصلاحيات",
            fullNameLatin = "Omar Perms",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-83",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).personnelDao().insert(user)
        }
        SettingsManager(context).userSettings.selectedUserPersonnelId = 83L

        // Verify ViewModel guards
        val vm = PersonnelViewModel(context.applicationContext as Application)
        vm.setRobolectricTestRole(AppAccessRole.USER)
        vm.setUserNotificationSchedule(22, 15)
        assertEquals(20, vm.userNotificationHour.value)
        vm.setRobolectricTestRole(AppAccessRole.ADMINISTRATOR)
        vm.setUserNotificationSchedule(21, 30)
        assertEquals(21, vm.userNotificationHour.value)
        assertEquals(30, vm.userNotificationMinute.value)

        // Admin UI check
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("bottom_nav_settings").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("settings_nav_switch_role").fetchSemanticsNodes().isNotEmpty()
            }
            // Standalone drawer rows were moved into Access Role & Permissions hub
            assertTrue(composeRule.onAllNodesWithTag("settings_nav_user_access_log").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithTag("settings_nav_workspace_access").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithTag("settings_nav_super_admin_console").fetchSemanticsNodes().isEmpty())

            composeRule.onNodeWithTag("settings_nav_switch_role").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("access_role_tab_logs").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("access_role_tab_logs").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("settings_user_access_log_page").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_subpage_back_button").assertDoesNotExist()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("settings_nav_notifications").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("drawer_update_item").performScrollTo()
            composeRule.onNodeWithTag("settings_nav_notifications").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("admin_user_notif_time_card").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_notifications_page").performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("notif_preset_21_00").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(21, SettingsManager(context).userNotificationHour)
        }

        // User UI check: user_access_log must be hidden, schedule card must be read-only
        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("bottom_nav_settings").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("settings_nav_notifications").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(composeRule.onAllNodesWithTag("settings_nav_user_access_log").fetchSemanticsNodes().isEmpty())
            composeRule.onNodeWithTag("drawer_update_item").performScrollTo()
            composeRule.onNodeWithTag("settings_nav_notifications").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("user_notif_schedule_readonly_note").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(composeRule.onAllNodesWithTag("notif_hour_plus").fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun appearance_liquidGlassLab_displaysAndResetsAllFourNewOpticsUniforms() {
        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("bottom_nav_settings").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("settings_nav_appearance").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_nav_appearance").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("appearance_liquid_glass_lab_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_appearance_page").performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("appearance_liquid_glass_agsl_switch").performClick()
            composeRule.waitForIdle()
            assertTrue(SettingsManager(context).liquidGlassOpticsConfig.isFullAppGlassEnabled)

            composeRule.onNodeWithTag("appearance_liquid_glass_lab_button").performClick()
            composeRule.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("liquid_glass_lab_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("liquid_glass_full_app_toggle_card").assertDoesNotExist()
            composeRule.onNodeWithTag("liquid_glass_full_app_switch").assertDoesNotExist()
            composeRule.onNodeWithTag("liquid_glass_lab_back_button").assertDoesNotExist()
            composeRule.onNodeWithTag("optics_controls_toggle").assertDoesNotExist()
            composeRule.onNodeWithTag("liquid_glass_lens_preview").assertIsDisplayed()
            composeRule.onNodeWithTag("optics_controls_sheet").assertIsDisplayed()

            composeRule.onNodeWithTag("optics_slider_edge_falloff").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("optics_slider_lens_zoom").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("optics_slider_refraction_curve").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("optics_slider_chromatic_dispersion").performScrollTo().assertIsDisplayed()

            // Verify reset button restores all 10 optical uniforms while keeping full-app glass active
            SettingsManager(context).liquidGlassOpticsConfig = LiquidGlassOpticsConfig(
                isFullAppGlassEnabled = true,
                cornerRadiusDp = 16f,
                blurIntensity = 12f,
                refraction = 0.65f,
                specularRim = 0.70f,
                tintScrim = 0.40f,
                accentGlow = 0.60f,
                edgeFalloff = 0.50f,
                lensZoom = 0.96f,
                refractionCurve = 3.6f,
                dispersion = 0.25f
            )
            composeRule.onNodeWithTag("optics_reset_button").performClick()
            composeRule.waitForIdle()
            val resetConfig = SettingsManager(context).liquidGlassOpticsConfig
            assertTrue(resetConfig.isFullAppGlassEnabled)
            assertEquals(36f, resetConfig.cornerRadiusDp, 0.001f)
            assertEquals(8f, resetConfig.blurIntensity, 0.001f)
            assertEquals(1.0f, resetConfig.refraction, 0.001f)
            assertEquals(0.67f, resetConfig.specularRim, 0.001f)
            assertEquals(0.0f, resetConfig.tintScrim, 0.001f)
            assertEquals(0.0f, resetConfig.accentGlow, 0.001f)
            assertEquals(0.40f, resetConfig.edgeFalloff, 0.001f)
            assertEquals(0.90f, resetConfig.lensZoom, 0.001f)
            assertEquals(4.0f, resetConfig.refractionCurve, 0.001f)
            assertEquals(0.09f, resetConfig.dispersion, 0.001f)

            // Navigate back from The Lab via system back -> returns to Appearance page cleanly
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("appearance_liquid_glass_agsl_switch").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("bottom_nav_panel").assertIsDisplayed()
            composeRule.onNodeWithTag("header_notifications_button").assertIsDisplayed()
            composeRule.onNodeWithTag("header_theme_toggle").assertIsDisplayed()
        }
    }

    @Test
    fun dateFormats_returnsStableBidiAndPlainIsoStrings() {
        assertEquals("-", com.example.util.DateFormats.formatIsoDate(0L))
        assertEquals("-", com.example.util.DateFormats.formatIsoDateBidiSafe(0L))
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MARCH, 15, 10, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val plain = com.example.util.DateFormats.formatIsoDate(cal.timeInMillis)
        val bidi = com.example.util.DateFormats.formatIsoDateBidiSafe(cal.timeInMillis)
        assertEquals("2026-03-15", plain)
        assertEquals("\u200E2026-03-15\u200E", bidi)
    }

    @Test
    fun leaveAnalyticsCalculator_includesCrossYearLeavesInBothYearsWithClippedDays() {
        fun dayMillis(year: Int, monthZeroBased: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(year, monthZeroBased, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val p = Personnel(
            id = 10L,
            fullName = "كريم عبوري",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-CROSS",
            startDateMillis = dayMillis(2025, Calendar.DECEMBER, 28),
            returnDateMillis = dayMillis(2026, Calendar.JANUARY, 5),
            isReturnedToDuty = true
        )
        val crossLeave = com.example.data.LeaveRecord(
            id = 1L,
            personnelId = 10L,
            personnelName = p.fullName,
            rank = p.rank,
            registrationNumber = p.registrationNumber,
            leaveType = "عطلة سنوية",
            startDateMillis = p.startDateMillis,
            returnDateMillis = p.returnDateMillis,
            durationDays = 9L
        )

        val report2025 = com.example.data.LeaveAnalyticsCalculator.computeReport(
            personnelList = listOf(p),
            allLeaves = listOf(crossLeave),
            selectedYear = 2025,
            dutyThresholdDays = 45,
            todayMillis = dayMillis(2026, Calendar.FEBRUARY, 1)
        )
        val report2026 = com.example.data.LeaveAnalyticsCalculator.computeReport(
            personnelList = listOf(p),
            allLeaves = listOf(crossLeave),
            selectedYear = 2026,
            dutyThresholdDays = 45,
            todayMillis = dayMillis(2026, Calendar.FEBRUARY, 1)
        )

        assertEquals(1, report2025.totalLeavesInYear)
        assertEquals(4L, report2025.totalDaysInYear) // Dec 28..31
        assertEquals(1, report2025.monthlyStats[Calendar.DECEMBER].leaveCount)

        assertEquals(1, report2026.totalLeavesInYear)
        assertEquals(5L, report2026.totalDaysInYear) // Jan 1..5 inclusive
        assertEquals(1, report2026.monthlyStats[Calendar.JANUARY].leaveCount)
        assertEquals(1, report2026.personnelAnnualStats.first().leavesCountInYear)
    }

    @Test
    fun appUpdateManager_comparesPreReleaseAndStableSemVerCorrectly() {
        assertTrue(AppUpdateManager.compareVersions("1.43.0", "1.43.0-beta") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.43.0-beta", "1.43.0") < 0)
        assertTrue(AppUpdateManager.compareVersions("1.43.0-rc.1", "1.43.0-beta.2") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.43.0-beta.10", "1.43.0-beta.2") > 0)
        assertEquals(0, AppUpdateManager.compareVersions("v1.43.0-rc.1", "1.43.0-rc.1"))
    }

    @Test
    fun importMergeDeduplicatesAndUndoRestoresTrashAndPermanenceSnapshot() {
        val db = AppDatabase.getDatabase(context)
        val activePerson = Personnel(
            id = 1L,
            fullName = "فرد نشط",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-UNQ-1",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true
        )
        val trashedPerson = Personnel(
            id = 2L,
            fullName = "فرد محذوف",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-UNQ-2",
            startDateMillis = 0L,
            returnDateMillis = 0L,
            isReturnedToDuty = true,
            isDeleted = true,
            deletedAtMillis = 123_456L
        )
        val perm = PermanenceAssignment(
            yearMonth = "2026-12",
            dayOfMonth = 5,
            dateMillis = startOfDayOffset(5),
            dayOfWeek = Calendar.SATURDAY,
            isWeekendDay = true,
            personnelId = 1L,
            isLocked = true
        )
        runBlocking(Dispatchers.IO) {
            db.personnelDao().insertAll(listOf(activePerson, trashedPerson))
            db.permanenceDao().upsert(perm)
        }

        val vm = PersonnelViewModel(context.applicationContext as Application)
        assertTrue(vm.authenticateAdministratorForTest())
        vm.updatePermanenceCustomOrder(listOf(1L), regenerateCurrentMonth = false)
        repeat(20) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }

        val mergePayload = """
            {
              "version": 3,
              "personnel": [
                {
                  "id": 999,
                  "fullName": "فرد نشط محدث",
                  "rank": "عريف أول - Caporal-Chef",
                  "registrationNumber": "DZ-UNQ-1",
                  "startDateMillis": 0,
                  "returnDateMillis": 0,
                  "isReturnedToDuty": true,
                  "leaveType": "",
                  "wilaya": "16 - الجزائر - Alger",
                  "notes": ""
                }
              ],
              "permanenceAssignments": [
                {
                  "yearMonth": "2026-12",
                  "dayOfMonth": 5,
                  "dateMillis": ${startOfDayOffset(5)},
                  "dayOfWeek": ${Calendar.SATURDAY},
                  "isWeekendDay": true,
                  "weekendGroupId": "",
                  "personnelId": 999,
                  "isLocked": false,
                  "updatedAtMillis": 1000
                }
              ]
            }
        """.trimIndent()

        var importDone = false
        var importSuccess = false
        vm.importPersonnelFromJson(mergePayload, replaceAll = false) { ok, _ ->
            importSuccess = ok
            importDone = true
        }
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (importDone) return@repeat
            Thread.sleep(25)
        }
        assertTrue(importSuccess)

        val afterMerge = runBlocking(Dispatchers.IO) { db.personnelDao().getAllPersonnelIncludingDeletedOnce() }
        assertEquals(2, afterMerge.size) // No duplicate DZ-UNQ-1 row!
        val updatedOne = afterMerge.first { it.registrationNumber == "DZ-UNQ-1" }
        assertEquals(1L, updatedOne.id)
        assertEquals("فرد نشط محدث", updatedOne.fullName)
        val mergedDay5 = runBlocking(Dispatchers.IO) { db.permanenceDao().getAllAssignmentsOnce() }
            .first { it.yearMonth == "2026-12" && it.dayOfMonth == 5 }
        assertFalse(mergedDay5.isLocked)

        // Undo must restore original personnel (including trash), locked permanence slot & custom order
        vm.undo()
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val afterUndo = runBlocking(Dispatchers.IO) { db.personnelDao().getAllPersonnelIncludingDeletedOnce() }
        assertEquals(2, afterUndo.size)
        assertEquals("فرد نشط", afterUndo.first { it.id == 1L }.fullName)
        assertTrue(afterUndo.first { it.id == 2L }.isDeleted)
        val undoneDay5 = runBlocking(Dispatchers.IO) { db.permanenceDao().getAllAssignmentsOnce() }
            .first { it.yearMonth == "2026-12" && it.dayOfMonth == 5 }
        assertTrue(undoneDay5.isLocked)
        assertEquals(listOf(1L), vm.permanenceCustomOrderIds.value)

        // clearAllRoomData clears both personnel & permanence cleanly
        vm.clearAllRoomData()
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertTrue(runBlocking(Dispatchers.IO) { db.personnelDao().getAllPersonnelIncludingDeletedOnce() }.isEmpty())
        assertTrue(runBlocking(Dispatchers.IO) { db.permanenceDao().getAllAssignmentsOnce() }.isEmpty())
        assertTrue(vm.permanenceCustomOrderIds.value.isEmpty())
    }

    @Test
    fun permanencePdfLocalizationStrings_existAcrossAllFourLanguages() {
        val keys = listOf(
            "permanence_pdf_title",
            "permanence_pdf_col_date",
            "permanence_pdf_col_person",
            "permanence_pdf_col_rank",
            "permanence_pdf_col_type"
        )
        AppLanguage.entries.forEach { lang ->
            keys.forEach { key ->
                val value = com.example.util.AppStrings.get(key, lang)
                assertTrue("Missing $key for ${lang.code}", value.isNotBlank() && value != key)
            }
        }
        assertEquals("Office Permanence Schedule", com.example.util.AppStrings.get("permanence_pdf_title", AppLanguage.ENGLISH))
        assertEquals("Rank", com.example.util.AppStrings.get("permanence_pdf_col_rank", AppLanguage.ENGLISH))
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun authLoginUiRedesign_unifiedTopBarAndLocalizationStrings_workProperly() {
        val authKeys = listOf(
            "auth_user_portal_badge",
            "auth_user_portal_title",
            "auth_user_portal_subtitle",
            "auth_admin_portal_badge",
            "auth_admin_portal_title",
            "auth_admin_portal_subtitle",
            "auth_or_divider",
            "auth_network_error",
            "auth_persona_count_suffix"
        )
        AppLanguage.entries.forEach { lang ->
            authKeys.forEach { key ->
                val value = com.example.util.AppStrings.get(key, lang)
                assertTrue("Missing $key for ${lang.code}", value.isNotBlank() && value != key)
            }
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("role_gate_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("role_gate_theme_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("role_gate_lang_btn").assertIsDisplayed()

            val settings = SettingsManager(context)
            val initialDark = settings.isDarkMode
            composeRule.onNodeWithTag("role_gate_theme_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(!initialDark, SettingsManager(context).isDarkMode)
        }
    }
}
