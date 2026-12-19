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
class ProImprovementsRobolectricTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context

    @Before
    fun setupCleanState() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("app_saved_credentials_vault", Context.MODE_PRIVATE).edit().clear().commit()
        SettingsManager(context).apply {
            isAdminPasswordVerified = false
            isAdminLoginSaved = false
            isUserLoginSaved = false
            savedAccessRole = ""
            language = "ar"
            clearUserLoginCredentials()
            clearAdminLoginCredentials()
        }
    }

    private fun startOfDayOffset(daysOffset: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, daysOffset)
        }
        return cal.timeInMillis
    }

    @Test
    fun roomMigration_10_to_11_createsAllIndicesCleanlyAndPreservesRows() {
        val dbName = "migration_10_11_test_db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(10) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personnel (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fullName TEXT NOT NULL,
                        fullNameLatin TEXT NOT NULL DEFAULT '',
                        rank TEXT NOT NULL,
                        registrationNumber TEXT NOT NULL,
                        startDateMillis INTEGER NOT NULL,
                        returnDateMillis INTEGER NOT NULL,
                        isReturnedToDuty INTEGER NOT NULL,
                        leaveType TEXT NOT NULL,
                        wilaya TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        addedAtMillis INTEGER NOT NULL DEFAULT 0,
                        isPinned INTEGER NOT NULL DEFAULT 0,
                        pinnedAtMillis INTEGER NOT NULL DEFAULT 0,
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        deletedAtMillis INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS leave_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        personnelId INTEGER NOT NULL,
                        personnelName TEXT NOT NULL,
                        personnelNameLatin TEXT NOT NULL DEFAULT '',
                        personnelRank TEXT NOT NULL,
                        registrationNumber TEXT NOT NULL,
                        leaveType TEXT NOT NULL,
                        startDateMillis INTEGER NOT NULL,
                        returnDateMillis INTEGER NOT NULL,
                        wilaya TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        recordedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS permanence_assignments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        yearMonth TEXT NOT NULL,
                        dayOfMonth INTEGER NOT NULL,
                        dateMillis INTEGER NOT NULL,
                        dayOfWeek INTEGER NOT NULL,
                        isWeekendDay INTEGER NOT NULL,
                        weekendGroupId TEXT NOT NULL DEFAULT '',
                        personnelId INTEGER NOT NULL,
                        isLocked INTEGER NOT NULL DEFAULT 0,
                        updatedAtMillis INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO personnel (id, fullName, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes) " +
                        "VALUES (77, 'أمين تجريبي', 'عريف', 'DZ-77', 1000, 2000, 1, 'إجازة سنوية', '16 - الجزائر', '')"
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_10_11.migrate(db)

        val expectedIndices = listOf(
            "index_personnel_isDeleted",
            "index_personnel_returnDateMillis",
            "index_personnel_isPinned_pinnedAtMillis",
            "index_leave_records_personnelId",
            "index_leave_records_startDateMillis_returnDateMillis"
        )
        val foundIndices = mutableSetOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type='index'").use { c ->
            while (c.moveToNext()) {
                foundIndices.add(c.getString(0))
            }
        }
        assertTrue(expectedIndices.all { it in foundIndices })

        db.query("SELECT fullName FROM personnel WHERE id = 77").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("أمين تجريبي", c.getString(0))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun notificationCenterBuilder_emitsPermanenceAlertsAndScopesForUserPersona() {
        val today = startOfDayOffset(0)
        val tomorrow = startOfDayOffset(1)
        val p1 = Personnel(
            id = 10L,
            fullName = "سعيد جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-10",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        val p2 = Personnel(
            id = 20L,
            fullName = "ناصر عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-20",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        val assignments = listOf(
            PermanenceAssignment(
                id = 1L,
                yearMonth = "2026-12",
                dayOfMonth = 2,
                dateMillis = today,
                dayOfWeek = Calendar.WEDNESDAY,
                isWeekendDay = false,
                personnelId = 10L
            ),
            PermanenceAssignment(
                id = 2L,
                yearMonth = "2026-12",
                dayOfMonth = 3,
                dateMillis = tomorrow,
                dayOfWeek = Calendar.THURSDAY,
                isWeekendDay = false,
                personnelId = 20L
            )
        )

        val adminNotifs = NotificationCenterBuilder.buildNotifications(
            allPersonnel = listOf(p1, p2),
            allLeaves = emptyList(),
            permanenceAssignments = assignments,
            pinnedIds = emptySet(),
            dismissedIds = emptySet(),
            role = AppAccessRole.ADMINISTRATOR,
            selectedUserPersonnelId = -1L,
            dutyThresholdDays = 30,
            lang = AppLanguage.ARABIC,
            nowMillis = today + 1000L
        )
        assertTrue(adminNotifs.any { it.type == "PERMANENCE_TODAY" && it.personnelId == 10L })
        assertTrue(adminNotifs.any { it.type == "PERMANENCE_TOMORROW" && it.personnelId == 20L })

        val userNotifs = NotificationCenterBuilder.buildNotifications(
            allPersonnel = listOf(p1, p2),
            allLeaves = emptyList(),
            permanenceAssignments = assignments,
            pinnedIds = emptySet(),
            dismissedIds = emptySet(),
            role = AppAccessRole.USER,
            selectedUserPersonnelId = 10L,
            dutyThresholdDays = 30,
            lang = AppLanguage.ARABIC,
            nowMillis = today + 1000L
        )
        assertTrue(userNotifs.isNotEmpty())
        assertTrue(userNotifs.all { it.personnelId == 10L })
        assertFalse(userNotifs.any { it.personnelId == 20L })
    }

    @Test
    fun leaveNotificationHelper_checkDailyAlerts_postsScopedPermanenceNotification() {
        Shadows.shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val today = startOfDayOffset(0)
        val p1 = Personnel(
            id = 51L,
            fullName = "طارق خفير",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-51",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        val assignment = PermanenceAssignment(
            id = 5L,
            yearMonth = "2026-12",
            dayOfMonth = 2,
            dateMillis = today,
            dayOfWeek = Calendar.WEDNESDAY,
            isWeekendDay = false,
            personnelId = 51L
        )

        LeaveNotificationHelper.checkDailyAlerts(
            context = context,
            personnelList = listOf(p1),
            permanenceAssignments = listOf(assignment),
            scopedPersonnelId = 51L,
            allKnownIds = listOf(51L),
            lang = "ar",
            nowMillis = today + 1000L
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val posted = Shadows.shadowOf(nm).allNotifications
        assertTrue(posted.isNotEmpty())
    }

    @Test
    fun appUpdateManager_rejectsInvalidOrTamperedApkWithSignatureMismatch() {
        val cacheUpdates = File(context.cacheDir, "updates").apply { mkdirs() }
        val fakeApk = File(cacheUpdates, "tampered_update.apk")
        fakeApk.writeText("NOT_A_VALID_SIGNED_APK_ARCHIVE")

        assertFalse(AppUpdateManager.verifyApkSignatureMatchesCurrentApp(context, fakeApk))
        val installResult = AppUpdateManager.launchSystemPackageInstaller(context, fakeApk)
        assertEquals(InstallLaunchResult.SIGNATURE_MISMATCH, installResult)
        assertFalse("Tampered APK should be deleted upon signature mismatch", fakeApk.exists())
    }

    @Test
    fun savedCredentialVault_purgesCorruptedCiphertextGracefully() {
        val vault = SavedCredentialVault(context)
        vault.saveCredentials(SavedCredentialVault.ROLE_USER, "charfeddine23aa@gmail.com", "secret-123")
        val loaded = vault.loadCredentials(SavedCredentialVault.ROLE_USER)
        assertEquals("charfeddine23aa@gmail.com" to "secret-123", loaded)

        val prefs = context.getSharedPreferences("app_saved_credentials_vault", Context.MODE_PRIVATE)
        prefs.edit().putString("cred_v1_${SavedCredentialVault.ROLE_USER}", "corrupted:notbase64@@@").commit()

        val afterCorruption = vault.loadCredentials(SavedCredentialVault.ROLE_USER)
        assertNull(afterCorruption)
        assertNull(prefs.getString("cred_v1_${SavedCredentialVault.ROLE_USER}", null))
    }

    @Test
    fun permanencePdfExporter_createsMultiPagePdfAndViewModelBlocksUserExport() {
        val roster = listOf(
            Personnel(
                id = 1L,
                fullName = "أحمد خفارة",
                rank = "جندي - Djoundi / Soldat",
                registrationNumber = "DZ-01",
                startDateMillis = startOfDayOffset(-30),
                returnDateMillis = startOfDayOffset(-15),
                isReturnedToDuty = true
            ),
            Personnel(
                id = 2L,
                fullName = "بلال خفارة",
                rank = "عريف - Caporal",
                registrationNumber = "DZ-02",
                startDateMillis = startOfDayOffset(-30),
                returnDateMillis = startOfDayOffset(-15),
                isReturnedToDuty = true
            )
        )
        val cal = Calendar.getInstance()
        val yearMonth = "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        val assignments = PermanenceScheduler.generateSchedule(
            yearMonth = yearMonth,
            allPersonnel = roster,
            allLeaves = emptyList()
        )
        val summary = PermanenceScheduler.evaluateMonth(
            yearMonth = yearMonth,
            monthAssignments = assignments,
            allPersonnel = roster,
            allLeaves = emptyList(),
            historicalAssignments = emptyList()
        )

        val renderedPages = mutableListOf<Int>()
        var closedCalled = false
        val recordingAdapter = object : PdfExporter.PermanencePdfAdapter {
            private var activeFinishedPages = 0
            override fun startPage(width: Int, height: Int, pageNumber: Int): android.graphics.Canvas {
                renderedPages.add(pageNumber)
                return android.graphics.Canvas(
                    android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                )
            }

            override fun finishPage() {
                activeFinishedPages++
            }

            override fun writeTo(file: File) {
                file.writeText("%PDF-1.4\n%pages=$activeFinishedPages\n")
            }

            override fun close() {
                closedCalled = true
            }
        }

        val pdfFile = PdfExporter.buildPermanencePdfFileWithAdapter(
            context = context,
            summary = summary,
            lang = AppLanguage.ARABIC,
            pdfAdapter = recordingAdapter
        )
        assertTrue(pdfFile.exists())
        assertTrue(pdfFile.length() > 10L)
        assertTrue("Expected at least 2 pages (schedule + roster fairness summary)", renderedPages.size >= 2)
        assertEquals(listOf(1, 2), renderedPages.take(2))
        assertTrue(closedCalled)

        // Verify USER role cannot invoke ViewModel.exportPermanencePdf
        val vm = PersonnelViewModel(context.applicationContext as Application)
        vm.setRobolectricTestRole(AppAccessRole.USER)
        pdfFile.delete()
        vm.exportPermanencePdf(context)
        assertFalse("USER role must never export permanence PDF", pdfFile.exists())
    }

    @Test
    fun notificationDeepLinkIntent_opensPersonnelDetailAndPermanenceTab() {
        val targetPerson = Personnel(
            id = 88L,
            fullName = "مراد تنبيه",
            fullNameLatin = "Mourad Alert",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-88",
            startDateMillis = startOfDayOffset(-5),
            returnDateMillis = startOfDayOffset(5),
            isReturnedToDuty = false
        )
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).personnelDao().insert(targetPerson)
        }

        val detailIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
            putExtra("open_notifications", true)
            putExtra("personnel_id", 88L)
        }
        ActivityScenario.launch<MainActivity>(detailIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("personnel_detail_back_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("personnel_detail_screen").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithText("مراد تنبيه", substring = true).fetchSemanticsNodes().isNotEmpty())
        }

        val permIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
            putExtra("open_notifications", true)
            putExtra("open_permanence", true)
        }
        ActivityScenario.launch<MainActivity>(permIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("permanence_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("permanence_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("permanence_screen_title").assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w1000dp-h700dp")
    fun expandedWidth_displaysNavigationRailAndDashboardListDetailSplitPane() {
        val eligiblePerson = Personnel(
            id = 99L,
            fullName = "فريد توسيع",
            fullNameLatin = "Farid Expanded",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-99",
            startDateMillis = startOfDayOffset(-70),
            returnDateMillis = startOfDayOffset(-50),
            isReturnedToDuty = true
        )
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).personnelDao().insert(eligiblePerson)
        }

        val expandedIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(expandedIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("app_navigation_rail").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("app_navigation_rail").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithTag("bottom_nav_panel").fetchSemanticsNodes().isEmpty())
            composeRule.onNodeWithTag("dashboard_lazy_column").assertIsDisplayed()
            composeRule.onNodeWithTag("home_next_permanence_card").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_detail_pane").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_detail_placeholder").assertIsDisplayed()

            composeRule.onNodeWithTag("nav_rail_records").performClick()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("records_lazy_column").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("records_lazy_column")
                .performScrollToNode(hasTestTag("personnel_item_99"))
            composeRule.onNodeWithTag("personnel_item_99").performClick()

            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("personnel_detail_back_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("personnel_detail_back_btn").performClick()
            composeRule.onNodeWithTag("nav_rail_dashboard").performClick()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("dashboard_detail_pane").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_lazy_column").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_detail_pane").assertIsDisplayed()
        }
    }

    @Test
    fun dashboardGreeting_displaysSelectedUserNameDirectlyAfterGreeting() {
        val selectedUser = Personnel(
            id = 77L,
            fullName = "كريم المستخدم",
            fullNameLatin = "Karim User",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-77",
            startDateMillis = startOfDayOffset(-20),
            returnDateMillis = startOfDayOffset(-10),
            isReturnedToDuty = true
        )
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).personnelDao().insert(selectedUser)
        }
        SettingsManager(context).userSettings.selectedUserPersonnelId = 77L

        val userIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.USER.name)
        }
        ActivityScenario.launch<MainActivity>(userIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("dashboard_greeting_text").fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText("كريم المستخدم", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_greeting_text").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_role_pill").assertDoesNotExist()
            assertTrue(
                composeRule.onAllNodesWithText("كريم المستخدم", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            )
            assertTrue(
                composeRule.onAllNodesWithText("Synced", substring = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
            composeRule.onNodeWithTag("home_account_avatar_btn").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("account_profile_hero_card").assertIsDisplayed()
            assertTrue(
                composeRule.onAllNodesWithText("User", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            )
        }

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, AppAccessRole.ADMINISTRATOR.name)
        }
        ActivityScenario.launch<MainActivity>(adminIntent).use {
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithTag("dashboard_greeting_text").fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText("المسؤول", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("dashboard_greeting_text").assertIsDisplayed()
            composeRule.onNodeWithTag("dashboard_role_pill").assertDoesNotExist()
            composeRule.onNodeWithTag("home_account_avatar_btn").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_access_role_page").assertIsDisplayed()
            composeRule.onNodeWithTag("account_profile_hero_card").assertIsDisplayed()
            assertTrue(
                composeRule.onAllNodesWithText("Admin", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            )
        }
    }

    @Test
    fun adminNotifications_sendOnceAndSuppressPermanentlyAfterViewing() {
        Shadows.shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val today = startOfDayOffset(0)
        val person = Personnel(
            id = 61L,
            fullName = "ياسين إشعار",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-61",
            startDateMillis = startOfDayOffset(-5),
            returnDateMillis = startOfDayOffset(1),
            isReturnedToDuty = false
        )
        val settingsManager = SettingsManager(context)
        val adminStore = settingsManager.adminSettings
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = Shadows.shadowOf(nm)

        // First dispatch: posts alert and records its occurrenceKey
        val dispatchedKeys = mutableListOf<String>()
        val firstCount = LeaveNotificationHelper.checkApproachingLeaves(
            context = context,
            list = listOf(person),
            lang = "ar",
            nowMillis = today + 1_000L,
            alreadyDispatchedKeys = adminStore.dispatchedNotificationKeys,
            viewedKeys = adminStore.viewedNotificationKeys,
            onDispatchedKeys = { dispatchedKeys.addAll(it) }
        )
        assertTrue(firstCount > 0)
        assertTrue(dispatchedKeys.isNotEmpty())
        adminStore.markNotificationsDispatched(dispatchedKeys)

        // Re-running on re-entry must NOT repeat already dispatched alert
        nm.cancelAll()
        val repeatCount = LeaveNotificationHelper.checkApproachingLeaves(
            context = context,
            list = listOf(person),
            lang = "ar",
            nowMillis = today + 2_000L,
            alreadyDispatchedKeys = adminStore.dispatchedNotificationKeys,
            viewedKeys = adminStore.viewedNotificationKeys
        )
        assertEquals(0, repeatCount)

        // Mark viewed and verify permanent suppression even if dispatched store is cleared
        adminStore.markNotificationsViewed(dispatchedKeys)
        adminStore.dispatchedNotificationKeys = emptySet()
        val afterViewCount = LeaveNotificationHelper.checkApproachingLeaves(
            context = context,
            list = listOf(person),
            lang = "ar",
            nowMillis = today + 3_000L,
            alreadyDispatchedKeys = adminStore.dispatchedNotificationKeys,
            viewedKeys = adminStore.viewedNotificationKeys
        )
        assertEquals(0, afterViewCount)
    }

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
            durationDays = 8L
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
        assertEquals(4L, report2026.totalDaysInYear) // Jan 1..4 (return Jan 5)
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
