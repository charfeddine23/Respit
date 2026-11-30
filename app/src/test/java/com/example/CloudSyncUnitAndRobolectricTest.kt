package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.CloudSyncPhase
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.SyncedAppSettings
import com.example.data.AppDatabase
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.ui.PersonnelViewModel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudSyncUnitAndRobolectricTest {

    private lateinit var context: Context
    private lateinit var application: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        application = ApplicationProvider.getApplicationContext()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        SettingsManager(context).apply {
            isAdminPasswordVerified = false
            savedAccessRole = ""
            language = "ar"
            dutyThresholdDays = 45
            settingsUpdatedAtMillis = 0L
        }
    }

    @Test
    fun `personnel mapper includes all rule keys and preserves soft delete and pin flags`() {
        val person = Personnel(
            id = 42L,
            fullName = "أحمد بن علي",
            fullNameLatin = "Ahmed Benali",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-424242",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            isReturnedToDuty = false,
            leaveType = "عطلة سنوية",
            wilaya = "16 - الجزائر - Alger",
            notes = "ملاحظة اختبار",
            addedAtMillis = 1_699_000_000_000L,
            isPinned = true,
            pinnedAtMillis = 1_700_100_000_000L,
            isDeleted = true,
            deletedAtMillis = 1_700_900_000_000L
        )

        val createMap = FirestoreSyncMapper.personnelToMap(person, 123456L, includeCreatedAt = true)
        val updateMap = FirestoreSyncMapper.personnelToMap(person, 123456L, includeCreatedAt = false)

        val expectedKeys = setOf(
            "roomId", "fullName", "fullNameLatin", "rank", "registrationNumber",
            "startDateMillis", "returnDateMillis", "isReturnedToDuty", "leaveType",
            "wilaya", "notes", "addedAtMillis", "isPinned", "pinnedAtMillis",
            "isDeleted", "deletedAtMillis", "updatedAtMillis", "createdAt", "updatedAt"
        )

        assertEquals(expectedKeys, createMap.keys)
        assertEquals(expectedKeys - "createdAt", updateMap.keys)
        assertFalse(createMap.containsKey("id"))
        assertEquals(42L, createMap["roomId"])
        assertEquals(true, createMap["isPinned"])
        assertEquals(true, createMap["isDeleted"])
        assertEquals("42", FirestoreSyncMapper.personnelDocId(person))
    }

    @Test
    fun `leave permanence and settings mappers match exact rule keysets and bounds`() {
        val leave = LeaveRecord(
            id = 7L,
            personnelId = 42L,
            personnelName = "أحمد بن علي",
            personnelNameLatin = "Ahmed Benali",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-424242",
            leaveType = "إجازة",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            durationDays = 10L,
            statusText = "جارية",
            destinationWilaya = "16 - الجزائر - Alger",
            notes = "",
            createdAtMillis = 1_700_000_000_000L
        )
        val leaveMap = FirestoreSyncMapper.leaveToMap(leave, 999L, includeCreatedAt = true)
        assertEquals(17, leaveMap.size)
        assertEquals("7", FirestoreSyncMapper.leaveDocId(leave))

        val permanence = PermanenceAssignment(
            id = 3L,
            yearMonth = "2026-12",
            dayOfMonth = 15,
            dateMillis = 1_797_292_800_000L,
            dayOfWeek = 3,
            isWeekendDay = false,
            weekendGroupId = "",
            personnelId = 42L,
            isLocked = true,
            updatedAtMillis = 555L
        )
        val permMap = FirestoreSyncMapper.permanenceToMap(permanence, 666L, includeCreatedAt = false)
        assertEquals("2026-12_15", FirestoreSyncMapper.permanenceDocId(permanence))
        assertFalse(permMap.containsKey("createdAt"))
        assertEquals(true, permMap["isLocked"])

        val settings = SyncedAppSettings(
            dutyThresholdDays = 999, // clamped to 365
            themeMode = "invalid", // clamped to light
            selectedThemeEngineId = "aurora_borealis_glass",
            lastCustomThemeEngineId = "aurora_borealis_glass",
            language = "xx", // clamped to ar
            isDynamicAnimationsEnabled = false,
            isLivingLuxuryMode = true,
            isBiometricEnabled = true,
            isNoScreenshotEnabled = true,
            isFitToScreenEnabled = true,
            isDriveSyncEnabled = true,
            lastDriveBackupTime = 123L,
            selectedAnalyticsYear = 1990, // clamped to 2000
            pinnedNotificationIds = listOf("a", "a", "b"),
            dismissedNotificationIds = listOf("c"),
            recentSearches = (1..15).map { "query$it" }, // capped to 10
            permanenceCustomOrderIds = listOf(10L, -1L, 10L, 20L),
            updatedAtMillis = 777L
        )
        val settingsMap = FirestoreSyncMapper.settingsToMap(settings, 888L, includeCreatedAt = true)
        assertEquals(365, settingsMap["dutyThresholdDays"])
        assertEquals("light", settingsMap["themeMode"])
        assertEquals("ar", settingsMap["language"])
        assertEquals(2000, settingsMap["selectedAnalyticsYear"])
        assertEquals(10, (settingsMap["recentSearches"] as List<*>).size)
        assertEquals(listOf(10L, 20L), settingsMap["permanenceCustomOrderIds"])
        assertEquals(20, settingsMap.size)
    }

    @Test
    fun `change signatures detect field mutations reliably`() {
        val base = Personnel(
            id = 5L,
            fullName = "كمال",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-005",
            startDateMillis = 100L,
            returnDateMillis = 200L,
            isReturnedToDuty = false
        )
        val deleted = base.copy(isDeleted = true, deletedAtMillis = 300L)
        val pinned = base.copy(isPinned = true, pinnedAtMillis = 400L)
        assertNotEquals(
            FirestoreSyncMapper.personnelSignature(base),
            FirestoreSyncMapper.personnelSignature(deleted)
        )
        assertNotEquals(
            FirestoreSyncMapper.personnelSignature(base),
            FirestoreSyncMapper.personnelSignature(pinned)
        )
    }

    @Test
    fun `guest mode stays local only and updates local settings timestamp`() {
        val vm = PersonnelViewModel(application)
        vm.enterGuestAdministrator()
        vm.triggerCloudSyncOnAppEntry()
        vm.triggerManualCloudSync()

        assertEquals(CloudSyncPhase.LOCAL_ONLY_GUEST, vm.cloudSyncState.value.phase)

        vm.setDutyThreshold(60)
        assertEquals(60, vm.dutyThresholdDays.value)
        assertTrue(SettingsManager(context).settingsUpdatedAtMillis > 0L)

        vm.logoutAccessRole()
        assertEquals(CloudSyncPhase.LOCAL_ONLY_GUEST, vm.cloudSyncState.value.phase)
        assertFalse(vm.isAdminPasswordSaved.value)
    }

    @Test
    fun `cloud sync localization count formats succeed across all supported languages`() {
        AppLanguage.entries.forEach { lang ->
            val fmt = AppStrings.get("cloud_sync_counts_fmt", lang)
            val formatted = String.format(Locale.getDefault(), fmt, 12, 34, 8)
            assertTrue(formatted.contains("12"))
            assertTrue(formatted.contains("34"))
            assertTrue(formatted.contains("8"))
        }
    }
}
