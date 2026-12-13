package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationCodec
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncPhase
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.SyncedAppSettings
import com.example.cloud.UserWorkspaceBinding
import com.example.cloud.WorkspaceActivationCodec
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.AppDatabase
import com.example.data.AppThemeMode
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.example.data.SettingsManager
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
            clearUserWorkspaceBinding()
            isUserPersonaLocked = false
            userSettings.selectedUserPersonnelId = 0L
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
        assertEquals(20, settingsMap["userNotificationHour"])
        assertEquals(0, settingsMap["userNotificationMinute"])
        assertEquals("grid", settingsMap["personnelViewMode"])
        assertEquals("", settingsMap["liquidGlassOpticsJson"])
        assertEquals(24, settingsMap.size)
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
    fun `invalid admin emails are blocked multi-admin valid emails succeed and robolectric stays local only`() {
        val store = ViewModelStore()
        val vm = ViewModelProvider(
            store,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[PersonnelViewModel::class.java]
        try {
            assertFalse(vm.enterAuthenticatedAdministrator(email = "not-an-email", saveLogin = true))
            assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)

            assertTrue(vm.enterAuthenticatedAdministrator(email = "second.admin@example.com", saveLogin = false))
            assertEquals(AppAccessRole.ADMINISTRATOR, vm.currentAccessRole.value)
            vm.logoutAccessRole()
            assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)

            assertTrue(vm.authenticateAdministratorForTest())
            vm.triggerCloudSyncOnAppEntry()
            vm.triggerManualCloudSync()

            assertEquals(CloudSyncPhase.LOCAL_ONLY_GUEST, vm.cloudSyncState.value.phase)

            vm.setDutyThreshold(60)
            assertEquals(60, vm.dutyThresholdDays.value)
            assertTrue(SettingsManager(context).settingsUpdatedAtMillis > 0L)

            vm.logoutAccessRole()
            assertEquals(CloudSyncPhase.LOCAL_ONLY_GUEST, vm.cloudSyncState.value.phase)
            assertFalse(vm.isAdminPasswordSaved.value)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `user mode sync updates admin dutyThresholdDays policy without overwriting language or theme`() {
        val db = AppDatabase.getDatabase(context)
        val repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        val settingsManager = SettingsManager(context).apply {
            activeProfile = com.example.data.SettingsProfile.USER
            language = "fr"
            themeMode = AppThemeMode.DARK
            selectedThemeEngineId = "aurora_borealis_glass"
            dutyThresholdDays = 45
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var syncedPolicyThreshold = -1
        var applyRemoteSettingsCalled = false

        val syncManager = FirestoreCloudSyncManager(
            context = context,
            repository = repository,
            firestore = null,
            scope = scope,
            readLocalSettings = {
                SyncedAppSettings(
                    dutyThresholdDays = settingsManager.dutyThresholdDays,
                    themeMode = settingsManager.themeMode.code,
                    selectedThemeEngineId = settingsManager.selectedThemeEngineId,
                    lastCustomThemeEngineId = settingsManager.lastCustomThemeEngineId,
                    language = settingsManager.language,
                    isDynamicAnimationsEnabled = settingsManager.isDynamicAnimationsEnabled,
                    isLivingLuxuryMode = settingsManager.isLivingLuxuryMode,
                    isBiometricEnabled = settingsManager.isBiometricEnabled,
                    isNoScreenshotEnabled = settingsManager.isNoScreenshotEnabled,
                    isFitToScreenEnabled = settingsManager.isFitToScreenEnabled,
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
            applyRemoteSettings = { applyRemoteSettingsCalled = true },
            onLastBackupTimestampSynced = {},
            onPolicyThresholdSynced = { threshold -> syncedPolicyThreshold = threshold }
        )

        val remoteAdminSettings = SyncedAppSettings(
            dutyThresholdDays = 75,
            themeMode = "light",
            selectedThemeEngineId = "arctic_diamond",
            lastCustomThemeEngineId = "arctic_diamond",
            language = "en",
            isDynamicAnimationsEnabled = true,
            isLivingLuxuryMode = false,
            isBiometricEnabled = true,
            isNoScreenshotEnabled = false,
            isFitToScreenEnabled = false,
            isDriveSyncEnabled = true,
            lastDriveBackupTime = 999L,
            selectedAnalyticsYear = 2027,
            pinnedNotificationIds = emptyList(),
            dismissedNotificationIds = emptyList(),
            recentSearches = emptyList(),
            permanenceCustomOrderIds = emptyList(),
            updatedAtMillis = 5000L
        )

        try {
            runBlocking(Dispatchers.IO) {
                syncManager.applyRemoteStateAuthoritativeToLocal(
                    remotePersonnel = emptyList(),
                    remoteLeaves = emptyList(),
                    remotePermanence = emptyList(),
                    remoteSettings = remoteAdminSettings,
                    allowDeleteMissing = false,
                    isReadOnlyMode = true
                )
            }
            assertFalse(applyRemoteSettingsCalled)
            assertEquals(75, syncedPolicyThreshold)
            assertEquals("fr", settingsManager.language)
            assertEquals("aurora_borealis_glass", settingsManager.selectedThemeEngineId)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `user mode sync retrieves all data except settings such as theme and language`() {
        val db = AppDatabase.getDatabase(context)
        val repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        val settingsManager = SettingsManager(context).apply {
            language = "fr"
            themeMode = AppThemeMode.DARK
            selectedThemeEngineId = "aurora_borealis_glass"
            isDynamicAnimationsEnabled = false
            isLivingLuxuryMode = true
            isFitToScreenEnabled = true
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var applyRemoteSettingsCalled = false

        val syncManager = FirestoreCloudSyncManager(
            context = context,
            repository = repository,
            firestore = null,
            scope = scope,
            readLocalSettings = {
                SyncedAppSettings(
                    dutyThresholdDays = settingsManager.dutyThresholdDays,
                    themeMode = settingsManager.themeMode.code,
                    selectedThemeEngineId = settingsManager.selectedThemeEngineId,
                    lastCustomThemeEngineId = settingsManager.lastCustomThemeEngineId,
                    language = settingsManager.language,
                    isDynamicAnimationsEnabled = settingsManager.isDynamicAnimationsEnabled,
                    isLivingLuxuryMode = settingsManager.isLivingLuxuryMode,
                    isBiometricEnabled = settingsManager.isBiometricEnabled,
                    isNoScreenshotEnabled = settingsManager.isNoScreenshotEnabled,
                    isFitToScreenEnabled = settingsManager.isFitToScreenEnabled,
                    isDriveSyncEnabled = settingsManager.isGoogleDriveSyncEnabled,
                    lastDriveBackupTime = settingsManager.lastGoogleDriveBackupTime,
                    selectedAnalyticsYear = 2026,
                    pinnedNotificationIds = emptyList(),
                    dismissedNotificationIds = emptyList(),
                    recentSearches = emptyList(),
                    permanenceCustomOrderIds = settingsManager.permanenceCustomOrderIds,
                    updatedAtMillis = settingsManager.settingsUpdatedAtMillis
                )
            },
            applyRemoteSettings = { remote ->
                applyRemoteSettingsCalled = true
                settingsManager.language = remote.language
                settingsManager.themeMode = AppThemeMode.fromCode(remote.themeMode)
                settingsManager.selectedThemeEngineId = remote.selectedThemeEngineId
            },
            onLastBackupTimestampSynced = {}
        )

        val remotePerson = Personnel(
            id = 101L,
            fullName = "سامي عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-901",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            isReturnedToDuty = false
        )
        val remoteLeave = LeaveRecord(
            id = 201L,
            personnelId = 101L,
            personnelName = "سامي عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-901",
            leaveType = "عطلة سنوية",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            durationDays = 10L,
            statusText = "جارية"
        )
        val remotePerm = PermanenceAssignment(
            id = 301L,
            yearMonth = "2026-12",
            dayOfMonth = 12,
            dateMillis = 1_797_033_600_000L,
            dayOfWeek = 7,
            isWeekendDay = true,
            weekendGroupId = "2026-12-10",
            personnelId = 101L
        )
        val remoteAdminSettings = SyncedAppSettings(
            dutyThresholdDays = 30,
            themeMode = "light",
            selectedThemeEngineId = "arctic_diamond",
            lastCustomThemeEngineId = "arctic_diamond",
            language = "en",
            isDynamicAnimationsEnabled = true,
            isLivingLuxuryMode = false,
            isBiometricEnabled = true,
            isNoScreenshotEnabled = true,
            isFitToScreenEnabled = false,
            isDriveSyncEnabled = true,
            lastDriveBackupTime = 999L,
            selectedAnalyticsYear = 2027,
            pinnedNotificationIds = listOf("n1"),
            dismissedNotificationIds = listOf("n2"),
            recentSearches = listOf("test"),
            permanenceCustomOrderIds = listOf(101L),
            updatedAtMillis = Long.MAX_VALUE / 2
        )

        try {
            runBlocking(Dispatchers.IO) {
                syncManager.applyRemoteStateAuthoritativeToLocal(
                    remotePersonnel = listOf(remotePerson),
                    remoteLeaves = listOf(remoteLeave),
                    remotePermanence = listOf(remotePerm),
                    remoteSettings = remoteAdminSettings,
                    allowDeleteMissing = true,
                    isReadOnlyMode = true
                )
            }

            val localPersonnel = runBlocking(Dispatchers.IO) { repository.getAllPersonnelIncludingDeletedOnce() }
            val localLeaves = runBlocking(Dispatchers.IO) { repository.getAllLeavesOnce() }
            val localPermanence = runBlocking(Dispatchers.IO) { repository.getAllPermanenceOnce() }

            // All operational data MUST be retrieved in User mode
            assertEquals(1, localPersonnel.size)
            assertEquals("سامي عريف", localPersonnel.first().fullName)
            assertEquals(1, localLeaves.size)
            assertEquals(201L, localLeaves.first().id)
            assertEquals(1, localPermanence.size)
            assertEquals("2026-12", localPermanence.first().yearMonth)

            // Appearance, language, and other local User settings MUST NOT be overwritten
            assertFalse(applyRemoteSettingsCalled)
            assertEquals("fr", settingsManager.language)
            assertEquals(AppThemeMode.DARK, settingsManager.themeMode)
            assertEquals("aurora_borealis_glass", settingsManager.selectedThemeEngineId)
            assertFalse(settingsManager.isDynamicAnimationsEnabled)
            assertTrue(settingsManager.isLivingLuxuryMode)
            assertTrue(settingsManager.isFitToScreenEnabled)
        } finally {
            scope.cancel()
        }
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

    @Test
    fun `cloud sync preserves local per-role personnel pins and never overwrites them from remote`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repository = PersonnelRepository(
            db.personnelDao(),
            db.leaveRecordDao(),
            db.permanenceDao()
        )
        val settingsManager = SettingsManager(context).apply {
            adminSettings.setPersonnelPin(101L, isPinned = true, pinnedAtMillis = 555_000L)
            userSettings.setPersonnelPin(101L, isPinned = false, pinnedAtMillis = 0L)
            userSettings.setPersonnelPin(102L, isPinned = true, pinnedAtMillis = 777_000L)
        }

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
                    selectedThemeEngineId = settingsManager.selectedThemeEngineId,
                    lastCustomThemeEngineId = settingsManager.lastCustomThemeEngineId,
                    language = settingsManager.language,
                    isDynamicAnimationsEnabled = settingsManager.isDynamicAnimationsEnabled,
                    isLivingLuxuryMode = settingsManager.isLivingLuxuryMode,
                    isBiometricEnabled = settingsManager.isBiometricEnabled,
                    isNoScreenshotEnabled = settingsManager.isNoScreenshotEnabled,
                    isFitToScreenEnabled = settingsManager.isFitToScreenEnabled,
                    isDriveSyncEnabled = settingsManager.isGoogleDriveSyncEnabled,
                    lastDriveBackupTime = settingsManager.lastGoogleDriveBackupTime,
                    selectedAnalyticsYear = settingsManager.selectedAnalyticsYear,
                    pinnedNotificationIds = settingsManager.pinnedNotificationIds.toList(),
                    dismissedNotificationIds = settingsManager.dismissedNotificationIds.toList(),
                    recentSearches = settingsManager.recentSearches,
                    permanenceCustomOrderIds = settingsManager.permanenceCustomOrderIds,
                    updatedAtMillis = settingsManager.settingsUpdatedAtMillis
                )
            },
            applyRemoteSettings = {},
            onLastBackupTimestampSynced = {}
        )

        val remotePersonPinned = Personnel(
            id = 101L,
            fullName = "عمر السحابة",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-880",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            isReturnedToDuty = true,
            isPinned = true,
            pinnedAtMillis = 999_999L
        )
        val remotePersonUnpinned = Personnel(
            id = 102L,
            fullName = "خالد السحابة",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-881",
            startDateMillis = 1_700_000_000_000L,
            returnDateMillis = 1_700_864_000_000L,
            isReturnedToDuty = true,
            isPinned = true,
            pinnedAtMillis = 888_888L
        )

        try {
            runBlocking(Dispatchers.IO) {
                syncManager.applyRemoteStateAuthoritativeToLocal(
                    remotePersonnel = listOf(remotePersonPinned, remotePersonUnpinned),
                    remoteLeaves = emptyList(),
                    remotePermanence = emptyList(),
                    remoteSettings = null,
                    allowDeleteMissing = true,
                    isReadOnlyMode = false
                )
            }

            // Room rows must NOT receive remote cloud pins
            val localRows = runBlocking(Dispatchers.IO) { repository.getAllPersonnelIncludingDeletedOnce() }
            assertEquals(2, localRows.size)
            assertFalse(localRows.first { it.id == 101L }.isPinned)
            assertFalse(localRows.first { it.id == 102L }.isPinned)

            // Phone-local per-role pin maps must stay intact
            assertEquals(555_000L, settingsManager.adminSettings.pinnedPersonnelMap[101L])
            assertEquals(0L, settingsManager.userSettings.pinnedPersonnelMap[101L] ?: 0L)
            assertEquals(777_000L, settingsManager.userSettings.pinnedPersonnelMap[102L])
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `workspace activation codec normalizes manual input and QR URI and enforces expiry rules`() {
        repeat(15) {
            val generated = WorkspaceActivationCodec.generateRandomKey()
            assertTrue("Generated key $generated must match XXXX-XXXX", WorkspaceActivationCodec.isValidKeyFormat(generated))
        }

        assertEquals("AB12-CD34", WorkspaceActivationCodec.normalizeActivationKey(" ab12cd34 "))
        assertEquals("X7K9-M2P4", WorkspaceActivationCodec.normalizeActivationKey("respite://activate?key=x7k9-m2p4"))
        assertEquals("X7K9-M2P4", WorkspaceActivationCodec.normalizeActivationKey("https://example.org/join?foo=1&key=X7K9M2P4"))
        assertEquals("respite://activate?key=A7K9-M2P4", WorkspaceActivationCodec.toQrUri("a7k9m2p4"))
        assertEquals(null, WorkspaceActivationCodec.normalizeActivationKey("ABC-12"))
        assertEquals(null, WorkspaceActivationCodec.normalizeActivationKey("1234-5678-9999"))

        val unlimited = WorkspaceActivationConfig(keyCode = "A7K9-M2P4", expiresAtMillis = 0L)
        assertFalse(unlimited.isExpired(nowMillis = 2_000_000_000_000L))

        val futureExpiry = WorkspaceActivationConfig(keyCode = "A7K9-M2P4", expiresAtMillis = 5_000_000L)
        assertFalse(futureExpiry.isExpired(nowMillis = 4_999_999L))
        assertTrue(futureExpiry.isExpired(nowMillis = 5_000_000L))
    }

    @Test
    fun `workspace activation and member mappers include allowedMemberUids and exact rule fields`() {
        val config = WorkspaceActivationConfig(
            keyCode = "A7K9-M2P4",
            adminUid = "admin_1",
            adminEmail = "admin@example.com",
            workspaceTitle = "Unit Alpha",
            paused = false,
            requireApproval = true,
            expiresAtMillis = 9_999_999L,
            maxMembers = 15,
            activeMembersCount = 2,
            keyEpoch = 3,
            minValidEpoch = 2
        )
        val keyMap = FirestoreSyncMapper.activationKeyToMap(config, includeCreatedAt = true)
        assertEquals("A7K9-M2P4", keyMap["keyCode"])
        assertEquals("admin_1", keyMap["adminUid"])
        assertEquals(true, keyMap["requireApproval"])
        assertEquals(15, keyMap["maxMembers"])
        assertEquals(3, keyMap["keyEpoch"])
        assertEquals(2, keyMap["minValidEpoch"])

        val member = WorkspaceMember(
            memberUid = "user_9",
            email = "member@gmail.com",
            displayName = "Ali",
            deviceInfo = "Pixel 8",
            status = WorkspaceMemberStatus.APPROVED,
            boundPersonnelId = 14L,
            joinedKeyCode = "A7K9-M2P4",
            joinedKeyEpoch = 3,
            joinedAtMillis = 100L,
            lastActiveAtMillis = 200L
        )
        val memberMap = FirestoreSyncMapper.workspaceMemberToMap(member, includeCreatedAt = true)
        assertEquals("user_9", memberMap["memberUid"])
        assertEquals("APPROVED", memberMap["status"])
        assertEquals(14L, memberMap["boundPersonnelId"])

        val binding = UserWorkspaceBinding(
            userId = "user_9",
            adminUid = "admin_1",
            keyCode = "A7K9-M2P4",
            joinedKeyEpoch = 3,
            updatedAtMillis = 300L
        )
        val bindingMap = FirestoreSyncMapper.userBindingToMap(binding, includeCreatedAt = true)
        assertEquals("admin_1", bindingMap["adminUid"])
        assertEquals("A7K9-M2P4", bindingMap["keyCode"])

        val person = Personnel(
            id = 1L,
            fullName = "أحمد",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-1",
            startDateMillis = 100L,
            returnDateMillis = 200L
        )
        val scopedMap = FirestoreSyncMapper.personnelToMap(
            p = person,
            updatedAtMillis = 500L,
            includeCreatedAt = false,
            allowedMemberUids = listOf("user_9", "user_10")
        )
        assertEquals(listOf("user_9", "user_10"), scopedMap["allowedMemberUids"])
    }

    @Test
    fun `user persona binding locks selection after initial pick until admin unlocks`() {
        val db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.personnelDao().insert(
                Personnel(id = 11L, fullName = "الأول", rank = "جندي - Djoundi / Soldat", registrationNumber = "DZ-11", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
            db.personnelDao().insert(
                Personnel(id = 12L, fullName = "الثاني", rank = "عريف - Caporal", registrationNumber = "DZ-12", startDateMillis = 0L, returnDateMillis = 0L, isReturnedToDuty = true)
            )
        }
        val store = ViewModelStore()
        val vm = ViewModelProvider(
            store,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[PersonnelViewModel::class.java]
        try {
            vm.setRobolectricTestRole(AppAccessRole.USER)
            assertFalse(vm.isUserPersonaLocked.value)

            // First choice succeeds and locks the persona binding
            vm.updateSelectedUserPersonnel(11L)
            assertEquals(11L, vm.selectedUserPersonnelId.value)
            assertTrue(vm.isUserPersonaLocked.value)

            // Attempt to impersonate/switch to another person while locked is ignored
            vm.updateSelectedUserPersonnel(12L)
            assertEquals(11L, vm.selectedUserPersonnelId.value)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `completeUserPersonaSelection locks persona and keeps synced workspace data populated`() {
        val db = AppDatabase.getDatabase(context)
        val repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        runBlocking(Dispatchers.IO) {
            repository.insertAll(
                listOf(
                    Personnel(
                        id = 21L,
                        fullName = "ياسين بن عمر",
                        rank = "رقيب - Sergent",
                        registrationNumber = "DZ-21",
                        startDateMillis = 1_700_000_000_000L,
                        returnDateMillis = 1_700_864_000_000L,
                        isReturnedToDuty = false
                    ),
                    Personnel(
                        id = 22L,
                        fullName = "مراد قاسمي",
                        rank = "عريف - Caporal",
                        registrationNumber = "DZ-22",
                        startDateMillis = 1_700_000_000_000L,
                        returnDateMillis = 1_700_864_000_000L,
                        isReturnedToDuty = true
                    )
                )
            )
            repository.insertAllLeaves(
                listOf(
                    LeaveRecord(
                        id = 301L,
                        personnelId = 21L,
                        personnelName = "ياسين بن عمر",
                        rank = "رقيب - Sergent",
                        registrationNumber = "DZ-21",
                        leaveType = "عطلة سنوية",
                        startDateMillis = 1_700_000_000_000L,
                        returnDateMillis = 1_700_864_000_000L,
                        durationDays = 11L,
                        statusText = "جارية"
                    )
                )
            )
            repository.upsertPermanenceAll(
                listOf(
                    PermanenceAssignment(
                        id = 0L,
                        yearMonth = "2026-12",
                        dayOfMonth = 18,
                        dateMillis = 1_797_552_000_000L,
                        dayOfWeek = 6,
                        isWeekendDay = true,
                        weekendGroupId = "2026-12-17",
                        personnelId = 22L
                    )
                )
            )
        }
        val store = ViewModelStore()
        val vm = ViewModelProvider(
            store,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[PersonnelViewModel::class.java]
        try {
            vm.prepareUserPersonaSelection(email = "yassine@gmail.com", saveLogin = true)
            vm.completeUserPersonaSelection(21L)

            assertEquals(AppAccessRole.USER, vm.currentAccessRole.value)
            assertEquals(21L, vm.selectedUserPersonnelId.value)
            assertTrue(vm.isUserPersonaLocked.value)

            val loadedPersonnel = runBlocking { repository.getAllPersonnelIncludingDeletedOnce() }
            val loadedLeaves = runBlocking { repository.getAllLeavesOnce() }
            val loadedPermanence = runBlocking { repository.getAllPermanenceOnce() }
            assertEquals(2, loadedPersonnel.size)
            assertEquals(1, loadedLeaves.size)
            assertEquals(1, loadedPermanence.size)
            vm.logoutAccessRole()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        } finally {
            store.clear()
        }
    }

    @Test
    fun `admin 16-char activation codec normalizes codes and QR URIs and rejects invalid formats`() {
        repeat(15) {
            val generated = AdminActivationCodec.generateRandomCode()
            assertTrue(
                "Generated code $generated must match XXXX-XXXX-XXXX-XXXX",
                AdminActivationCodec.isValidCodeFormat(generated)
            )
        }

        assertEquals("39VN-6X79-87UR-3M79", AdminActivationCodec.normalizeActivationCode(" 39vn6x7987ur3m79 "))
        assertEquals(
            "39VN-6X79-87UR-3M79",
            AdminActivationCodec.normalizeActivationCode("respite://admin-activate?code=39vn-6x79-87ur-3m79")
        )
        assertEquals(
            "respite://admin-activate?code=39VN-6X79-87UR-3M79",
            AdminActivationCodec.toQrUri("39vn6x7987ur3m79")
        )
        assertEquals(null, AdminActivationCodec.normalizeActivationCode("AB12-CD34"))
        assertEquals(null, AdminActivationCodec.normalizeActivationCode("39VN-6X79-87UR"))
    }

    @Test
    fun `super admin email detection is fixed and immune to casing or spoofed domains`() {
        assertTrue(FirestoreCloudSyncManager.isSuperAdminEmail("charfeddine23aa@gmail.com"))
        assertTrue(FirestoreCloudSyncManager.isSuperAdminEmail("  Charfeddine23aa@Gmail.com "))
        assertFalse(FirestoreCloudSyncManager.isSuperAdminEmail("charfeddine23aa@gmail.com.evil.org"))
        assertFalse(FirestoreCloudSyncManager.isSuperAdminEmail("other.admin@gmail.com"))
        assertFalse(FirestoreCloudSyncManager.isSuperAdminEmail(null))
        assertFalse(FirestoreCloudSyncManager.isSuperAdminEmail(""))
    }

    @Test
    fun `admin request code and approved admin mappers emit exact Firestore schema fields`() {
        val req = AdminAccessRequest(
            applicantUid = "sub_uid_1",
            email = "sub.admin@gmail.com",
            displayName = "Karim",
            workspaceTitle = "Bureau Nord",
            deviceInfo = "Pixel 8",
            status = AdminAccountStatus.PENDING,
            assignedCode = "",
            requestedAtMillis = 1000L,
            reviewedAtMillis = 0L
        )
        val reqMap = FirestoreSyncMapper.adminAccessRequestToMap(req, includeCreatedAt = true)
        assertEquals("sub_uid_1", reqMap["applicantUid"])
        assertEquals("sub.admin@gmail.com", reqMap["email"])
        assertEquals("PENDING", reqMap["status"])
        assertTrue(reqMap.containsKey("createdAt"))

        val codeEntry = AdminActivationCodeEntry(
            code = "39VN-6X79-87UR-3M79",
            targetEmail = "sub.admin@gmail.com",
            assignedAdminUid = "sub_uid_1",
            workspaceTitle = "Bureau Nord",
            paused = false,
            revoked = false,
            claimedAtMillis = 2000L,
            createdByEmail = FirestoreCloudSyncManager.SUPER_ADMIN_EMAIL
        )
        val codeMap = FirestoreSyncMapper.adminActivationCodeToMap(codeEntry, includeCreatedAt = true)
        assertEquals("39VN-6X79-87UR-3M79", codeMap["code"])
        assertEquals("sub.admin@gmail.com", codeMap["targetEmail"])
        assertEquals(false, codeMap["paused"])
        assertEquals(false, codeMap["revoked"])

        val approved = ApprovedAdminRecord(
            adminUid = "sub_uid_1",
            email = "sub.admin@gmail.com",
            displayName = "Karim",
            workspaceTitle = "Bureau Nord",
            activationCode = "39VN-6X79-87UR-3M79",
            status = AdminAccountStatus.ACTIVE,
            approvedAtMillis = 1500L,
            lastActiveAtMillis = 2000L
        )
        val approvedMap = FirestoreSyncMapper.approvedAdminToMap(approved, includeCreatedAt = false)
        assertEquals("sub_uid_1", approvedMap["adminUid"])
        assertEquals("39VN-6X79-87UR-3M79", approvedMap["activationCode"])
        assertEquals("ACTIVE", approvedMap["status"])
        assertFalse(approvedMap.containsKey("createdAt"))
    }

    @Test
    fun `appearance layout and liquid glass optics serialize and change settings signature cleanly`() {
        val customOptics = com.example.data.LiquidGlassOpticsConfig(
            isFullAppGlassEnabled = true,
            cornerRadiusDp = 24f,
            blurIntensity = 30f
        )
        val encodedJson = SettingsManager.encodeLiquidGlassOpticsJson(customOptics)
        val decoded = SettingsManager.decodeLiquidGlassOpticsJson(encodedJson)
        assertEquals(true, decoded.isFullAppGlassEnabled)
        assertEquals(24f, decoded.cornerRadiusDp)
        assertEquals(30f, decoded.blurIntensity)

        val baseSettings = SyncedAppSettings(
            dutyThresholdDays = 45,
            themeMode = "dark",
            selectedThemeEngineId = "aurora_borealis_glass",
            lastCustomThemeEngineId = "aurora_borealis_glass",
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
            personnelViewMode = com.example.data.PersonnelViewMode.GRID.code,
            liquidGlassOpticsJson = ""
        )
        val updatedSettings = baseSettings.copy(
            personnelViewMode = com.example.data.PersonnelViewMode.GLASS_EXECUTIVE.code,
            liquidGlassOpticsJson = encodedJson
        )
        assertNotEquals(
            FirestoreSyncMapper.settingsSignature(baseSettings),
            FirestoreSyncMapper.settingsSignature(updatedSettings)
        )
        val map = FirestoreSyncMapper.settingsToMap(updatedSettings, 999L, includeCreatedAt = false)
        assertEquals("glass_executive", map["personnelViewMode"])
        assertEquals(encodedJson, map["liquidGlassOpticsJson"])
    }
}
