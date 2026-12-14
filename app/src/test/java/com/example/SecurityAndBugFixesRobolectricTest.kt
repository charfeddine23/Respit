package com.example

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.SyncedAppSettings
import com.example.data.AppDatabase
import com.example.data.LeaveAnalyticsCalculator
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.example.data.SettingsManager
import com.example.ui.PersonnelViewModel
import com.example.ui.components.BiometricLockScreen
import com.example.ui.components.findFragmentActivity
import com.example.util.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityAndBugFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        context.getSharedPreferences("cloud_sync_meta_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `formatCsvCell neutralizes formula triggers and normalizes newlines`() {
        assertEquals("\"'=SUM(A1:A5)\"", PersonnelViewModel.formatCsvCell("=SUM(A1:A5)"))
        assertEquals("\"'+cmd|' /C calc'!A0\"", PersonnelViewModel.formatCsvCell("+cmd|' /C calc'!A0"))
        assertEquals("\"'-1+1\"", PersonnelViewModel.formatCsvCell("-1+1"))
        assertEquals("\"'@SUM(1+1)\"", PersonnelViewModel.formatCsvCell("@SUM(1+1)"))
        assertEquals("\"'  =1+1\"", PersonnelViewModel.formatCsvCell("  =1+1"))
        assertEquals("\"'\t=1+1\"", PersonnelViewModel.formatCsvCell("\t=1+1"))
        assertEquals("\"hello\u0020=FORMULA()\"", PersonnelViewModel.formatCsvCell("hello\n=FORMULA()"))
        assertEquals("\"\"\"Quoted\"\" Value\"", PersonnelViewModel.formatCsvCell("\"Quoted\" Value"))
        assertEquals("\"Normal Rank\"", PersonnelViewModel.formatCsvCell("Normal Rank"))
    }

    @Test
    fun `LeaveAnalyticsCalculator preserves fullNameLatin for orphan leave records`() {
        val orphanLeave = LeaveRecord(
            id = 101L,
            personnelId = 999L,
            personnelName = "ياسين بن علي",
            personnelNameLatin = "Yacine Benali",
            rank = "نقيب - Capitaine",
            registrationNumber = "DZ-999111",
            leaveType = "عطلة سنوية",
            startDateMillis = 1_767_225_600_000L, // 2026-01-01
            returnDateMillis = 1_768_089_600_000L, // 2026-01-11
            durationDays = 10L,
            statusText = "مكتملة",
            destinationWilaya = "16 - الجزائر - Alger",
            notes = "",
            createdAtMillis = 1_767_225_600_000L
        )
        val report = LeaveAnalyticsCalculator.computeReport(
            personnelList = emptyList(),
            allLeaves = listOf(orphanLeave),
            selectedYear = 2026,
            dutyThresholdDays = 45,
            todayMillis = 1_770_000_000_000L
        )
        val stat = report.personnelAnnualStats.firstOrNull { it.registrationNumber == "DZ-999111" }
        assertNotNull(stat)
        assertEquals("ياسين بن علي", stat!!.fullName)
        assertEquals("Yacine Benali", stat.fullNameLatin)
        assertEquals("Yacine Benali", stat.getLocalizedName(AppLanguage.FRENCH))
        assertEquals("Yacine Benali", stat.getLocalizedName(AppLanguage.ENGLISH))
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun `findFragmentActivity unwraps ContextWrapper and BiometricLockScreen fails closed without FragmentActivity`() {
        val fragmentActivity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val nestedWrapper = ContextWrapper(ContextWrapper(fragmentActivity))
        assertEquals(fragmentActivity, nestedWrapper.findFragmentActivity())
        assertNull(context.findFragmentActivity())

        var unlocked = false
        composeTestRule.setContent {
            BiometricLockScreen(
                onUnlockSuccess = { unlocked = true },
                isDarkMode = true,
                currentLang = AppLanguage.ENGLISH,
                animationsEnabled = false
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_lock_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_unlock_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse("BiometricLockScreen must fail closed when no FragmentActivity host exists", unlocked)
    }

    @Test
    fun `FirestoreCloudSyncManager durable offline deletion blocks remote resurrection until cleared`() = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        val settingsManager = SettingsManager(context)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val syncManager = FirestoreCloudSyncManager(
            context = context,
            repository = repository,
            firestore = null,
            scope = scope,
            readLocalSettings = {
                SyncedAppSettings(
                    dutyThresholdDays = settingsManager.dutyThresholdDays,
                    themeMode = settingsManager.themeMode.code,
                    selectedThemeEngineId = "",
                    lastCustomThemeEngineId = "",
                    language = "ar",
                    isDynamicAnimationsEnabled = true,
                    isLivingLuxuryMode = false,
                    isBiometricEnabled = false,
                    isNoScreenshotEnabled = false,
                    isFitToScreenEnabled = false,
                    isDriveSyncEnabled = false,
                    lastDriveBackupTime = 0L,
                    selectedAnalyticsYear = 2026,
                    pinnedNotificationIds = emptyList(),
                    dismissedNotificationIds = emptyList(),
                    recentSearches = emptyList(),
                    permanenceCustomOrderIds = emptyList(),
                    updatedAtMillis = 1L
                )
            },
            applyRemoteSettings = {},
            onLastBackupTimestampSynced = {}
        )
        try {
            val remotePerson = Personnel(
                id = 501L,
                fullName = "محذوف محلياً",
                fullNameLatin = "Deleted Locally",
                rank = "رقيب - Sergent",
                registrationNumber = "DZ-501501",
                startDateMillis = 1_767_225_600_000L,
                returnDateMillis = 1_768_089_600_000L,
                isReturnedToDuty = false
            )
            val remotePerm = PermanenceAssignment(
                id = 12L,
                yearMonth = "2026-12",
                dayOfMonth = 20,
                dateMillis = 1_797_724_800_000L,
                dayOfWeek = 1,
                isWeekendDay = false,
                weekendGroupId = "",
                personnelId = 501L,
                isLocked = false,
                updatedAtMillis = 100L
            )
            val permDocKey = com.example.cloud.FirestoreSyncMapper.permanenceDocId(remotePerm)

            syncManager.markPersonnelDeletedLocally(remotePerson.id)
            syncManager.markPermanenceDeletedLocally(listOf(permDocKey))

            syncManager.applyRemoteStateAuthoritativeToLocal(
                remotePersonnel = listOf(remotePerson),
                remoteLeaves = emptyList(),
                remotePermanence = listOf(remotePerm),
                remoteSettings = null,
                allowDeleteMissing = true
            )

            assertTrue(
                "Locally deleted personnel must not be resurrected by remote snapshot while pending delete",
                repository.getAllPersonnelIncludingDeletedOnce().none { it.id == remotePerson.id }
            )
            assertTrue(
                "Locally deleted permanence slot must not be resurrected by remote snapshot while pending delete",
                repository.getAllPermanenceOnce().none {
                    com.example.cloud.FirestoreSyncMapper.permanenceDocId(it) == permDocKey
                }
            )

            // Clearing pending deletion allows remote apply again (simulating undo / restored item)
            syncManager.clearPendingPersonnelDeletion(remotePerson.id)
            syncManager.clearPendingPermanenceDeletions(listOf(permDocKey))

            syncManager.applyRemoteStateAuthoritativeToLocal(
                remotePersonnel = listOf(remotePerson),
                remoteLeaves = emptyList(),
                remotePermanence = listOf(remotePerm),
                remoteSettings = null,
                allowDeleteMissing = true
            )
            assertTrue(repository.getAllPersonnelIncludingDeletedOnce().any { it.id == remotePerson.id })
            assertTrue(repository.getAllPermanenceOnce().any {
                com.example.cloud.FirestoreSyncMapper.permanenceDocId(it) == permDocKey
            })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `Personnel signedDaysBetween handles spring and autumn DST transitions cleanly`() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            // Spring forward: 2026-03-08 00:00 -> 2026-03-09 00:00 (23-hour elapsed day)
            val springStart = Calendar.getInstance().apply {
                set(2026, Calendar.MARCH, 8, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val springNext = Calendar.getInstance().apply {
                set(2026, Calendar.MARCH, 9, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            assertEquals(1L, Personnel.signedDaysBetween(springStart, springNext))

            // Fall back: 2026-11-01 00:00 -> 2026-11-02 00:00 (25-hour elapsed day)
            val fallStart = Calendar.getInstance().apply {
                set(2026, Calendar.NOVEMBER, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val fallNext = Calendar.getInstance().apply {
                set(2026, Calendar.NOVEMBER, 2, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            assertEquals(1L, Personnel.signedDaysBetween(fallStart, fallNext))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
