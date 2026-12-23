package com.example.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import com.example.cloud.CloudSyncPhase
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.RespiteFcmTokenSync
import com.example.cloud.SilentErrorReporter
import com.example.cloud.SyncedAppSettings
import com.example.cloud.UserAccessLogEntry
import com.example.data.AppNotification
import com.example.data.AppThemeMode
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.PersonnelViewMode
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.ui.theme.ThemeEngine
import com.example.util.AppLanguage
import com.example.util.LeaveNotificationHelper
import com.example.worker.DailyAlertScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun PersonnelViewModel.initCloudSyncAndAutoObserversImpl(application: Application) {
    val firestoreDb = runCatching {
        val dbId = application.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }.onFailure { err ->
        if (BuildConfig.DEBUG) {
            android.util.Log.w("PersonnelViewModel", "Firestore unavailable: ${err::class.java.simpleName}")
        }
    }.getOrNull()

    cloudSyncManager = FirestoreCloudSyncManager(
        context = application,
        repository = repository,
        firestore = firestoreDb,
        scope = viewModelScope,
        readLocalSettings = ::buildSyncedSettingsSnapshotImpl,
        applyRemoteSettings = ::applySyncedSettingsFromCloudImpl,
        onLastBackupTimestampSynced = { syncedTs ->
            if (syncedTs > lastDriveBackupTime.value) {
                _lastDriveBackupTime.value = syncedTs
                settingsManager.lastGoogleDriveBackupTime = syncedTs
            }
        },
        onPolicyThresholdSynced = { syncedThreshold ->
            applyCloudPolicyThresholdImpl(syncedThreshold)
        },
        onUserNotificationScheduleSynced = { syncedHour, syncedMinute ->
            applyCloudUserNotificationScheduleImpl(syncedHour, syncedMinute)
        },
        onWorkspaceMembershipInvalidated = { revoked ->
            handleWorkspaceMembershipInvalidated(revoked)
        },
        onBoundPersonnelFromCloudSynced = { personnelId, locked ->
            handleCloudBoundPersonnelSynced(personnelId, locked)
        },
        onAdminAuthorizationInvalidated = { status ->
            handleAdminAuthorizationInvalidated(status)
        }
    )

    viewModelScope.launch {
        cloudSyncManager.claimedByOtherPersonnelIds.collect { claimedIds ->
            _claimedByOtherPersonnelIds.value = claimedIds
            if (claimedIds.isNotEmpty() && _cloudSelectionPersonnel.value.isNotEmpty()) {
                _cloudSelectionPersonnel.value = _cloudSelectionPersonnel.value.filter { it.id !in claimedIds }
            }
        }
    }

    sealCompletedPastPermanenceMonths(dayRefreshTrigger.value)
    DailyAlertScheduler.scheduleDailyCheck(application)

    if (currentAccessRole.value != AppAccessRole.UNSELECTED) {
        refreshCloudSyncSessionForRole(currentAccessRole.value, _signedInUserEmail.value)
    }

    viewModelScope.launch(Dispatchers.IO) {
        activateDueScheduledLeavesIfNeededImpl(dayRefreshTrigger.value)
    }

    permanenceAutoSyncJob = viewModelScope.launch(Dispatchers.IO) {
        combine(
            repository.allPersonnel,
            repository.allLeaves,
            permanenceCustomOrderIds,
            dayRefreshTrigger,
            cloudSyncManager.syncState
                .map { it.phase == CloudSyncPhase.SYNCING }
                .distinctUntilChanged()
        ) { personnelList, leavesList, orderIds, todayStart, _ ->
            PermanenceReactiveSnapshot(personnelList, leavesList, orderIds, todayStart)
        }.collect { snapshot ->
            if (!isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
                autoSyncUnarchivedPermanenceSync(
                    personnelSnapshot = snapshot.personnelList,
                    leavesSnapshot = snapshot.leavesList,
                    orderSnapshot = snapshot.orderIds,
                    todayStart = snapshot.todayStart,
                    forceRegenerateUnarchived = false
                )
            }
        }
    }
}

internal fun PersonnelViewModel.refreshCloudSyncSessionForRoleImpl(
    role: AppAccessRole,
    email: String? = null,
    forceRefresh: Boolean = false
) {
    if (!isCloudSyncInitialized) return
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    SilentErrorReporter.updateActiveContext(userRole = role.name)
    if (currentUser != null && currentUser.isEmailVerified) {
        SilentErrorReporter.flushPendingReportsAsync()
    }
    val clearJob = pendingClearCacheJob
    val startBlock: () -> Unit = {
        when (role) {
            AppAccessRole.USER -> {
                val hostUid = settingsManager.userWorkspaceAdminUid.trim()
                if (currentUser != null && hostUid.isNotBlank()) {
                    cloudSyncManager.startOrRefreshSession(
                        uid = currentUser.uid,
                        email = email ?: currentUser.email,
                        isReadOnly = true,
                        hostUid = hostUid,
                        forceRefresh = forceRefresh
                    )
                    RespiteFcmTokenSync.syncCurrentTokenAsync(getApplication(), force = forceRefresh)
                } else {
                    cloudSyncManager.stopSession(reason = "user_role_unauthenticated_or_unbound")
                }
            }
            AppAccessRole.ADMINISTRATOR -> {
                if (currentUser != null) {
                    cloudSyncManager.startOrRefreshSession(
                        uid = currentUser.uid,
                        email = email ?: currentUser.email,
                        isReadOnly = false,
                        hostUid = currentUser.uid,
                        forceRefresh = forceRefresh
                    )
                    RespiteFcmTokenSync.syncCurrentTokenAsync(getApplication(), force = forceRefresh)
                } else {
                    cloudSyncManager.stopSession(reason = "admin_guest_mode")
                }
            }
            AppAccessRole.UNSELECTED -> {
                cloudSyncManager.stopSession(reason = "role_unselected")
            }
        }
    }
    if (role != AppAccessRole.UNSELECTED && clearJob?.isActive == true) {
        viewModelScope.launch {
            clearJob.join()
            if (_currentAccessRole.value == role) {
                startBlock()
            }
        }
    } else {
        startBlock()
    }
}

internal fun PersonnelViewModel.triggerManualCloudSyncImpl() {
    if (isCloudSyncInitialized) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val isUser = _currentAccessRole.value == AppAccessRole.USER
        val hostUid = if (isUser) settingsManager.userWorkspaceAdminUid.trim() else currentUser?.uid.orEmpty()
        if (currentUser != null && currentAccessRole.value != AppAccessRole.UNSELECTED && hostUid.isNotBlank()) {
            cloudSyncManager.startOrRefreshSession(
                uid = currentUser.uid,
                email = _signedInUserEmail.value ?: currentUser.email,
                isReadOnly = isUser,
                hostUid = hostUid,
                forceRefresh = true
            )
        } else {
            cloudSyncManager.triggerSyncNow("manual")
        }
    }
}

internal fun PersonnelViewModel.reloadProfileSettingsImpl(profile: SettingsProfile) {
    settingsManager.activeProfile = profile
    val store = settingsManager.storeFor(profile)
    val preset = ThemeEngine.findById(store.selectedThemeEngineId)
    val mode = if (preset != null) {
        if (preset.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    } else {
        store.themeMode
    }
    _currentThemeMode.value = mode
    _selectedThemeEngineId.value = preset?.id ?: ""
    _lastCustomThemeEngineId.value = store.lastCustomThemeEngineId.ifBlank { preset?.id ?: "" }
    isDarkMode.value = preset?.isDark ?: store.isDarkMode
    val effectiveThreshold = if (profile == SettingsProfile.USER) {
        settingsManager.adminSettings.dutyThresholdDays.coerceIn(5, 365).also {
            store.dutyThresholdDays = it
        }
    } else {
        store.dutyThresholdDays.coerceIn(5, 365)
    }
    _dutyThresholdDays.value = effectiveThreshold
    val bioEnabled = store.isBiometricEnabled
    _isBiometricEnabled.value = bioEnabled
    if (!bioEnabled) {
        _isLocked.value = false
    }
    _currentLanguage.value = AppLanguage.fromCode(store.language)
    _isDynamicAnimationsEnabled.value = store.isDynamicAnimationsEnabled
    _isLivingLuxuryMode.value = store.isLivingLuxuryMode
    _isNoScreenshotEnabled.value = store.isNoScreenshotEnabled
    _isFitToScreenEnabled.value = store.isFitToScreenEnabled
    _pinnedNotificationIds.value = store.pinnedNotificationIds
    _dismissedNotificationIds.value = store.dismissedNotificationIds
    _recentSearches.value = store.recentSearches
    _selectedAnalyticsYear.value = store.selectedAnalyticsYear
    localPersonnelPinsFlow.value = store.pinnedPersonnelMap
    _userNotificationHour.value = store.userNotificationHour
    _userNotificationMinute.value = store.userNotificationMinute
    _liquidGlassOptics.value = store.liquidGlassOpticsConfig
    _personnelViewMode.value = store.personnelViewMode
}

internal fun PersonnelViewModel.buildSyncedSettingsSnapshotImpl(): SyncedAppSettings {
    val adminStore = settingsManager.adminSettings
    return SyncedAppSettings(
        dutyThresholdDays = adminStore.dutyThresholdDays.coerceIn(5, 365),
        themeMode = adminStore.themeMode.code,
        selectedThemeEngineId = adminStore.selectedThemeEngineId,
        lastCustomThemeEngineId = adminStore.lastCustomThemeEngineId.ifBlank { adminStore.selectedThemeEngineId },
        language = adminStore.language,
        isDynamicAnimationsEnabled = adminStore.isDynamicAnimationsEnabled,
        isLivingLuxuryMode = adminStore.isLivingLuxuryMode,
        isBiometricEnabled = adminStore.isBiometricEnabled,
        isNoScreenshotEnabled = adminStore.isNoScreenshotEnabled,
        isFitToScreenEnabled = adminStore.isFitToScreenEnabled,
        isDriveSyncEnabled = isDriveSyncEnabled.value,
        lastDriveBackupTime = lastDriveBackupTime.value,
        selectedAnalyticsYear = adminStore.selectedAnalyticsYear,
        pinnedNotificationIds = adminStore.pinnedNotificationIds.toList().sorted(),
        dismissedNotificationIds = adminStore.dismissedNotificationIds.toList().sorted(),
        recentSearches = adminStore.recentSearches,
        permanenceCustomOrderIds = permanenceCustomOrderIds.value,
        userNotificationHour = adminStore.userNotificationHour.coerceIn(0, 23),
        userNotificationMinute = adminStore.userNotificationMinute.coerceIn(0, 59),
        personnelViewMode = adminStore.personnelViewMode.code,
        liquidGlassOpticsJson = SettingsManager.encodeLiquidGlassOpticsJson(adminStore.liquidGlassOpticsConfig),
        updatedAtMillis = adminStore.settingsUpdatedAtMillis
    )
}

internal suspend fun PersonnelViewModel.applySyncedSettingsFromCloudImpl(s: SyncedAppSettings) {
    withContext(Dispatchers.Main.immediate) {
        val adminStore = settingsManager.adminSettings
        adminStore.dutyThresholdDays = s.dutyThresholdDays.coerceIn(5, 365)

        val engineId = s.selectedThemeEngineId.trim()
        val customLastId = s.lastCustomThemeEngineId.trim()
        if (customLastId.isNotBlank()) {
            adminStore.lastCustomThemeEngineId = customLastId
        }
        val preset = if (engineId.isNotBlank()) ThemeEngine.findById(engineId) else null
        if (preset != null) {
            adminStore.selectedThemeEngineId = preset.id
            adminStore.themeMode = if (preset.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        } else {
            adminStore.selectedThemeEngineId = ""
            adminStore.themeMode = AppThemeMode.fromCode(s.themeMode)
        }

        adminStore.language = AppLanguage.fromCode(s.language).code
        adminStore.isDynamicAnimationsEnabled = s.isDynamicAnimationsEnabled
        adminStore.isLivingLuxuryMode = s.isLivingLuxuryMode
        adminStore.isBiometricEnabled = s.isBiometricEnabled
        adminStore.isNoScreenshotEnabled = s.isNoScreenshotEnabled
        adminStore.isFitToScreenEnabled = s.isFitToScreenEnabled
        adminStore.selectedAnalyticsYear = s.selectedAnalyticsYear
        adminStore.pinnedNotificationIds = s.pinnedNotificationIds.toSet()
        adminStore.dismissedNotificationIds = s.dismissedNotificationIds.toSet()
        adminStore.recentSearches = s.recentSearches
        val safeHour = s.userNotificationHour.coerceIn(0, 23)
        val safeMinute = s.userNotificationMinute.coerceIn(0, 59)
        adminStore.userNotificationHour = safeHour
        adminStore.userNotificationMinute = safeMinute
        settingsManager.userSettings.userNotificationHour = safeHour
        settingsManager.userSettings.userNotificationMinute = safeMinute
        adminStore.personnelViewMode = PersonnelViewMode.fromCode(s.personnelViewMode)
        if (s.liquidGlassOpticsJson.isNotBlank()) {
            adminStore.liquidGlassOpticsConfig = SettingsManager.decodeLiquidGlassOpticsJson(s.liquidGlassOpticsJson)
        }
        adminStore.settingsUpdatedAtMillis = s.updatedAtMillis

        settingsManager.isGoogleDriveSyncEnabled = s.isDriveSyncEnabled
        _isDriveSyncEnabled.value = s.isDriveSyncEnabled
        if (s.lastDriveBackupTime > lastDriveBackupTime.value) {
            _lastDriveBackupTime.value = s.lastDriveBackupTime
            settingsManager.lastGoogleDriveBackupTime = s.lastDriveBackupTime
        }
        _permanenceCustomOrderIds.value = s.permanenceCustomOrderIds
        settingsManager.permanenceCustomOrderIds = s.permanenceCustomOrderIds

        if (currentAccessRole.value != AppAccessRole.USER &&
            settingsManager.activeProfile != SettingsProfile.USER
        ) {
            reloadProfileSettings(SettingsProfile.ADMIN)
        }
        DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
    }
}

internal suspend fun PersonnelViewModel.applyCloudPolicyThresholdImpl(days: Int) {
    val safeDays = days.coerceIn(5, 365)
    withContext(Dispatchers.Main.immediate) {
        settingsManager.adminSettings.dutyThresholdDays = safeDays
        settingsManager.userSettings.dutyThresholdDays = safeDays
        if (_currentAccessRole.value == AppAccessRole.USER ||
            settingsManager.activeProfile == SettingsProfile.USER
        ) {
            _dutyThresholdDays.value = safeDays
        }
    }
}

internal suspend fun PersonnelViewModel.applyCloudUserNotificationScheduleImpl(hour: Int, minute: Int) {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    withContext(Dispatchers.Main.immediate) {
        settingsManager.adminSettings.userNotificationHour = safeHour
        settingsManager.adminSettings.userNotificationMinute = safeMinute
        settingsManager.userSettings.userNotificationHour = safeHour
        settingsManager.userSettings.userNotificationMinute = safeMinute
        _userNotificationHour.value = safeHour
        _userNotificationMinute.value = safeMinute
        DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
    }
}

internal fun PersonnelViewModel.toggleThemeImpl() {
    val currentlyDark = when (currentThemeMode.value) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.AUTO -> isDarkMode.value
    }
    setThemeMode(if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
}

/**
 * Cycles the top-bar theme button across 3 distinct modes without overlap:
 * Light Mode -> Dark Mode (default Obsidian Liquid Glass) -> Last Activated Custom Theme -> Light Mode.
 * Auto Mode returns cleanly to Light Mode.
 */
internal fun PersonnelViewModel.cycleTopBarThemeModeImpl() {
    val currentPresetId = selectedThemeEngineId.value
    when {
        currentPresetId.isNotBlank() -> setThemeMode(AppThemeMode.LIGHT)
        currentThemeMode.value == AppThemeMode.AUTO -> setThemeMode(AppThemeMode.LIGHT)
        currentThemeMode.value == AppThemeMode.LIGHT -> setThemeMode(AppThemeMode.DARK)
        else -> {
            val targetId = lastCustomThemeEngineId.value
                .takeIf { it.isNotBlank() && ThemeEngine.findById(it) != null }
                ?: "aurora_borealis_glass"
            setThemeEngine(targetId)
        }
    }
}

internal fun PersonnelViewModel.setThemeModeImpl(mode: AppThemeMode) {
    _selectedThemeEngineId.value = ""
    settingsManager.selectedThemeEngineId = ""
    _currentThemeMode.value = mode
    settingsManager.themeMode = mode
    when (mode) {
        AppThemeMode.DARK -> isDarkMode.value = true
        AppThemeMode.LIGHT -> isDarkMode.value = false
        AppThemeMode.AUTO -> { /* resolved from system dark mode in MainActivity */ }
    }
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.setThemeEngineImpl(presetId: String) {
    val preset = ThemeEngine.findById(presetId)
    if (preset == null) {
        _selectedThemeEngineId.value = ""
        settingsManager.selectedThemeEngineId = ""
        notifyLocalSettingsModified()
        return
    }
    _selectedThemeEngineId.value = preset.id
    settingsManager.selectedThemeEngineId = preset.id
    _lastCustomThemeEngineId.value = preset.id
    settingsManager.lastCustomThemeEngineId = preset.id
    val mode = if (preset.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    _currentThemeMode.value = mode
    settingsManager.themeMode = mode
    isDarkMode.value = preset.isDark
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.checkUpcomingNotificationsImpl(): Int {
    val role = currentAccessRole.value
    val activeList = allPersonnel.value
    if (role == AppAccessRole.USER) {
        val targetId = _selectedUserPersonnelId.value
        if (targetId > 0L) {
            LeaveNotificationHelper.cancelNotificationsExceptPersonnel(
                context = getApplication(),
                keepPersonnelId = targetId,
                allKnownPersonnelIds = activeList.map { it.id }
            )
        }
        DailyAlertScheduler.scheduleDailyCheck(
            context = getApplication(),
            overrideHour = userNotificationHour.value,
            overrideMinute = userNotificationMinute.value
        )
        return 0
    }
    if (role != AppAccessRole.ADMINISTRATOR) return 0

    val store = settingsManager.adminSettings
    return LeaveNotificationHelper.checkDailyAlerts(
        context = getApplication(),
        personnelList = activeList,
        permanenceAssignments = allPermanenceAssignments.value,
        scopedPersonnelId = null,
        allKnownIds = activeList.map { it.id },
        lang = currentLanguage.value.code,
        alreadyDispatchedKeys = store.dispatchedNotificationKeys,
        viewedKeys = store.viewedNotificationKeys,
        onDispatchedKeys = { dispatched -> store.markNotificationsDispatched(dispatched) },
        leaveRecords = allLeaves.value
    )
}

internal fun PersonnelViewModel.markNotificationKeyViewedImpl(key: String) {
    if (key.isBlank()) return
    val profile = if (_currentAccessRole.value == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
    settingsManager.storeFor(profile).markNotificationViewed(key)
}

internal fun PersonnelViewModel.updateLiquidGlassOpticsImpl(
    transform: (LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig
) {
    val updated = transform(liquidGlassOptics.value).clamped()
    _liquidGlassOptics.value = updated
    settingsManager.liquidGlassOpticsConfig = updated
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.resetLiquidGlassOpticsImpl() {
    val currentEnabled = liquidGlassOptics.value.isFullAppGlassEnabled
    val defaults = LiquidGlassOpticsConfig.Default.copy(isFullAppGlassEnabled = currentEnabled)
    _liquidGlassOptics.value = defaults
    settingsManager.liquidGlassOpticsConfig = defaults
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.recordUserAccessSessionIfNeededImpl() {
    if (currentAccessRole.value != AppAccessRole.USER) return
    val pid = _selectedUserPersonnelId.value
    if (pid <= 0L) return
    val sessionKey = "USER:$pid"
    if (sessionAccessLoggedKey == sessionKey) return
    sessionAccessLoggedKey = sessionKey
    recordUserAccessEvent(eventType = "APP_LOGIN", personnelId = pid)
}

internal fun PersonnelViewModel.recordUserAccessEventImpl(eventType: String, personnelId: Long) {
    if (!isCloudSyncInitialized) return
    val person = allPersonnel.value.firstOrNull { it.id == personnelId }
        ?: _cloudSelectionPersonnel.value.firstOrNull { it.id == personnelId }
    val email = _signedInUserEmail.value
        ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        ?: ""
    val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)
    val entry = UserAccessLogEntry(
        personnelId = personnelId.coerceAtLeast(0L),
        personnelName = person?.fullName.orEmpty(),
        personnelNameLatin = person?.fullNameLatin.orEmpty(),
        rank = person?.rank.orEmpty(),
        eventType = eventType,
        email = email,
        deviceInfo = deviceInfo,
        timestampMillis = System.currentTimeMillis()
    )
    viewModelScope.launch(Dispatchers.IO) {
        cloudSyncManager.logUserAccess(entry)
    }
}

internal fun PersonnelViewModel.togglePinNotificationImpl(id: String) {
    val current = settingsManager.pinnedNotificationIds.toMutableSet()
    if (!current.add(id)) current.remove(id)
    settingsManager.pinnedNotificationIds = current
    _pinnedNotificationIds.value = current
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.dismissNotificationImpl(id: String) {
    notifications.value.firstOrNull { it.id == id }?.let { markNotificationViewed(it) }
    val dismissed = settingsManager.dismissedNotificationIds.toMutableSet().apply { add(id) }
    settingsManager.dismissedNotificationIds = dismissed
    _dismissedNotificationIds.value = dismissed

    val pinned = settingsManager.pinnedNotificationIds.toMutableSet()
    if (pinned.remove(id)) {
        settingsManager.pinnedNotificationIds = pinned
        _pinnedNotificationIds.value = pinned
    }
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.clearAllNotificationsImpl() {
    val currentNotifs: List<AppNotification> = notifications.value
    val occurrenceKeys = currentNotifs.map { it.occurrenceKey.ifBlank { it.id } }
    val profile = if (_currentAccessRole.value == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
    settingsManager.storeFor(profile).markNotificationsViewed(occurrenceKeys)

    val allIds = currentNotifs.map { it.id }.toSet()
    val dismissed = settingsManager.dismissedNotificationIds.toMutableSet().apply { addAll(allIds) }
    settingsManager.dismissedNotificationIds = dismissed
    _dismissedNotificationIds.value = dismissed

    val pinned = settingsManager.pinnedNotificationIds.toMutableSet().apply { removeAll(allIds) }
    settingsManager.pinnedNotificationIds = pinned
    _pinnedNotificationIds.value = pinned
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.restoreDismissedNotificationsImpl() {
    settingsManager.dismissedNotificationIds = emptySet()
    _dismissedNotificationIds.value = emptySet()
    notifyLocalSettingsModified()
}

internal fun PersonnelViewModel.setUserNotificationScheduleImpl(hour: Int, minute: Int) {
    if (isReadOnlyUser) return
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    settingsManager.adminSettings.userNotificationHour = safeHour
    settingsManager.adminSettings.userNotificationMinute = safeMinute
    settingsManager.userSettings.userNotificationHour = safeHour
    settingsManager.userSettings.userNotificationMinute = safeMinute
    _userNotificationHour.value = safeHour
    _userNotificationMinute.value = safeMinute
    DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
    notifyLocalSettingsModified()
}
