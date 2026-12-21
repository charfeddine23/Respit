package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportStatus
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.data.AppDatabase
import com.example.data.AppNotification
import com.example.data.AppThemeMode
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveAnalyticsCalculator
import com.example.data.LeaveAnalyticsReport
import com.example.data.LeaveRecord
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceMonthSummary
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.example.data.PersonnelViewMode
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.ui.theme.ThemeEngine
import com.example.util.AppLanguage
import com.example.util.AppUpdateState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.Calendar

class PersonnelViewModel(application: Application) : AndroidViewModel(application) {
    internal val repository: PersonnelRepository
    internal fun isRobolectricRuntime(): Boolean =
        BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    fun isSuperAdminEmail(email: String?): Boolean =
        FirestoreCloudSyncManager.isSuperAdminEmail(email)

    fun isAuthorizedAdminEmail(email: String?): Boolean {
        val trimmed = email?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 200) return false
        return ADMIN_EMAIL_FORMAT_REGEX.matches(trimmed)
    }

    private fun resolveInitialAccessRole(settings: SettingsManager): AppAccessRole {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val isVerifiedUser = currentFirebaseUser != null && currentFirebaseUser.isEmailVerified
        val email = currentFirebaseUser?.email
        val hasAdminCreds = isSuperAdminEmail(email) || settings.savedAdminActivationCode.isNotBlank()
        return if (settings.isAdminPasswordVerified &&
            settings.isAdminLoginSaved &&
            settings.savedAccessRole == AppAccessRole.ADMINISTRATOR.name &&
            (isRobolectricRuntime() || (isVerifiedUser && hasAdminCreds && isAuthorizedAdminEmail(email)))
        ) {
            AppAccessRole.ADMINISTRATOR
        } else if (settings.isUserLoginSaved &&
            settings.savedAccessRole == AppAccessRole.USER.name &&
            settings.userSettings.selectedUserPersonnelId > 0L &&
            settings.userWorkspaceAdminUid.isNotBlank() &&
            (isRobolectricRuntime() || isVerifiedUser)
        ) {
            AppAccessRole.USER
        } else {
            AppAccessRole.UNSELECTED
        }
    }

    internal val settingsManager: SettingsManager = SettingsManager(application).apply {
        val initialRole = resolveInitialAccessRole(this)
        activeProfile = if (initialRole == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
    }
    internal lateinit var cloudSyncManager: FirestoreCloudSyncManager
    internal val isCloudSyncInitialized: Boolean get() = ::cloudSyncManager.isInitialized

    private val _cloudSyncStateFallback = MutableStateFlow(CloudSyncStatusSnapshot())
    val cloudSyncState: StateFlow<CloudSyncStatusSnapshot>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.syncState else _cloudSyncStateFallback

    private val _workspaceConfigFallback = MutableStateFlow<WorkspaceActivationConfig?>(null)
    val workspaceConfig: StateFlow<WorkspaceActivationConfig?>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.workspaceConfig else _workspaceConfigFallback

    private val _workspaceMembersFallback = MutableStateFlow<List<WorkspaceMember>>(emptyList())
    val workspaceMembers: StateFlow<List<WorkspaceMember>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.workspaceMembers else _workspaceMembersFallback

    private val _adminAccessRequestsFallback = MutableStateFlow<List<AdminAccessRequest>>(emptyList())
    val adminAccessRequests: StateFlow<List<AdminAccessRequest>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.adminAccessRequests else _adminAccessRequestsFallback

    private val _adminActivationCodesFallback = MutableStateFlow<List<AdminActivationCodeEntry>>(emptyList())
    val adminActivationCodes: StateFlow<List<AdminActivationCodeEntry>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.adminActivationCodes else _adminActivationCodesFallback

    private val _approvedAdminsFallback = MutableStateFlow<List<ApprovedAdminRecord>>(emptyList())
    val approvedAdmins: StateFlow<List<ApprovedAdminRecord>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.approvedAdmins else _approvedAdminsFallback

    private val _isSuperAdminConsoleLoadingFallback = MutableStateFlow(false)
    val isSuperAdminConsoleLoading: StateFlow<Boolean>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.isSuperAdminConsoleLoading else _isSuperAdminConsoleLoadingFallback

    private val _errorReportsFallback = MutableStateFlow<List<ErrorReportEntry>>(emptyList())
    val errorReports: StateFlow<List<ErrorReportEntry>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.errorReports else _errorReportsFallback

    private val _userAccessLogsFallback = MutableStateFlow<List<UserAccessLogEntry>>(emptyList())
    val userAccessLogs: StateFlow<List<UserAccessLogEntry>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.userAccessLogs else _userAccessLogsFallback

    private val _isUserAccessLogsLoadingFallback = MutableStateFlow(false)
    val isUserAccessLogsLoading: StateFlow<Boolean>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.isUserAccessLogsLoading else _isUserAccessLogsLoadingFallback

    internal fun notifyLocalSettingsModified(immediate: Boolean = false) {
        settingsManager.settingsUpdatedAtMillis = System.currentTimeMillis()
        if (_currentAccessRole.value == AppAccessRole.USER || settingsManager.activeProfile == SettingsProfile.USER) return
        if (::cloudSyncManager.isInitialized) cloudSyncManager.markLocalSettingsChanged(immediate = immediate)
    }

    internal fun notifyLocalDataModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) cloudSyncManager.markLocalDataChanged(immediate = immediate)
    }

    internal fun notifyLocalPermanenceModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) cloudSyncManager.markLocalPermanenceChanged(immediate = immediate)
    }

    internal fun refreshCloudSyncSessionForRole(
        role: AppAccessRole,
        email: String? = null,
        forceRefresh: Boolean = false
    ) = refreshCloudSyncSessionForRoleImpl(role, email, forceRefresh)

    fun triggerCloudSyncOnAppEntry() = refreshCloudSyncSessionForRole(currentAccessRole.value, _signedInUserEmail.value)
    fun triggerManualCloudSync() = triggerManualCloudSyncImpl()

    val searchQuery = MutableStateFlow("")
    val selectedRank = MutableStateFlow("ALL")
    val selectedStatus = MutableStateFlow("ALL")
    val sortOption = MutableStateFlow(SortOption.RETURN_SOON)

    internal val _currentThemeMode = MutableStateFlow(settingsManager.themeMode)
    val currentThemeMode = _currentThemeMode.asStateFlow()
    internal val _selectedThemeEngineId = MutableStateFlow(settingsManager.selectedThemeEngineId)
    val selectedThemeEngineId = _selectedThemeEngineId.asStateFlow()
    internal val _lastCustomThemeEngineId = MutableStateFlow(
        settingsManager.lastCustomThemeEngineId.ifBlank { settingsManager.selectedThemeEngineId }
    )
    val lastCustomThemeEngineId = _lastCustomThemeEngineId.asStateFlow()
    val isDarkMode = MutableStateFlow(
        ThemeEngine.findById(settingsManager.selectedThemeEngineId)?.isDark ?: settingsManager.isDarkMode
    )
    internal val _dutyThresholdDays = MutableStateFlow(settingsManager.dutyThresholdDays)
    val dutyThresholdDays = _dutyThresholdDays.asStateFlow()
    internal val _isBiometricEnabled = MutableStateFlow(settingsManager.isBiometricEnabled)
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()
    internal val _isLocked = MutableStateFlow(settingsManager.isBiometricEnabled)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    internal val _currentLanguage = MutableStateFlow(AppLanguage.fromCode(settingsManager.language))
    val currentLanguage = _currentLanguage.asStateFlow()
    internal val _isDynamicAnimationsEnabled = MutableStateFlow(settingsManager.isDynamicAnimationsEnabled)
    val isDynamicAnimationsEnabled = _isDynamicAnimationsEnabled.asStateFlow()
    internal val _isLivingLuxuryMode = MutableStateFlow(settingsManager.isLivingLuxuryMode)
    val isLivingLuxuryMode = _isLivingLuxuryMode.asStateFlow()
    internal val _isNoScreenshotEnabled = MutableStateFlow(settingsManager.isNoScreenshotEnabled)
    val isNoScreenshotEnabled: StateFlow<Boolean> = _isNoScreenshotEnabled.asStateFlow()
    internal val _isFitToScreenEnabled = MutableStateFlow(settingsManager.isFitToScreenEnabled)
    val isFitToScreenEnabled = _isFitToScreenEnabled.asStateFlow()
    internal val _isDriveSyncEnabled = MutableStateFlow(settingsManager.isGoogleDriveSyncEnabled)
    val isDriveSyncEnabled = _isDriveSyncEnabled.asStateFlow()
    internal val _lastDriveBackupTime = MutableStateFlow(settingsManager.lastGoogleDriveBackupTime)
    val lastDriveBackupTime = _lastDriveBackupTime.asStateFlow()
    internal val _recentSearches = MutableStateFlow<List<String>>(settingsManager.recentSearches)
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()
    internal val _userNotificationHour = MutableStateFlow(settingsManager.userNotificationHour)
    val userNotificationHour = _userNotificationHour.asStateFlow()
    internal val _userNotificationMinute = MutableStateFlow(settingsManager.userNotificationMinute)
    val userNotificationMinute = _userNotificationMinute.asStateFlow()
    internal val _liquidGlassOptics = MutableStateFlow(settingsManager.liquidGlassOpticsConfig)
    val liquidGlassOptics = _liquidGlassOptics.asStateFlow()
    internal val _personnelViewMode = MutableStateFlow(settingsManager.personnelViewMode)
    val personnelViewMode = _personnelViewMode.asStateFlow()
    internal val _pinnedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.pinnedNotificationIds)
    val pinnedNotificationIds: StateFlow<Set<String>> = _pinnedNotificationIds.asStateFlow()
    internal val _dismissedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.dismissedNotificationIds)
    val dismissedNotificationIds: StateFlow<Set<String>> = _dismissedNotificationIds.asStateFlow()

    // App entry role access gate & workspace state
    internal val _isAdminPasswordSaved = MutableStateFlow(settingsManager.isAdminPasswordVerified)
    val isAdminPasswordSaved: StateFlow<Boolean> = _isAdminPasswordSaved.asStateFlow()
    internal val _isUserLoginSaved = MutableStateFlow(settingsManager.isUserLoginSaved)
    val isUserLoginSaved: StateFlow<Boolean> = _isUserLoginSaved.asStateFlow()
    internal val _isAdminLoginSaved = MutableStateFlow(settingsManager.isAdminLoginSaved)
    val isAdminLoginSaved: StateFlow<Boolean> = _isAdminLoginSaved.asStateFlow()
    internal val _signedInUserEmail = MutableStateFlow<String?>(runCatching { Firebase.auth.currentUser?.email }.getOrNull())
    val signedInUserEmail: StateFlow<String?> = _signedInUserEmail.asStateFlow()
    internal val _currentAccessRole = MutableStateFlow(resolveInitialAccessRole(settingsManager))
    val currentAccessRole: StateFlow<AppAccessRole> = _currentAccessRole.asStateFlow()
    val isReadOnlyUser: Boolean get() = _currentAccessRole.value == AppAccessRole.USER
    val wasUserRoleSaved: Boolean get() = settingsManager.savedAccessRole == AppAccessRole.USER.name
    val wasAdminRoleSaved: Boolean get() = settingsManager.savedAccessRole == AppAccessRole.ADMINISTRATOR.name
    val isUserCredentialsSaved: Boolean get() = settingsManager.isUserCredentialsSaved
    val isAdminCredentialsSaved: Boolean get() = settingsManager.isAdminCredentialsSaved

    internal val localPersonnelPinsFlow = MutableStateFlow(settingsManager.pinnedPersonnelMap)
    internal val _selectedUserPersonnelId = MutableStateFlow(settingsManager.userSettings.selectedUserPersonnelId)
    val selectedUserPersonnelId: StateFlow<Long> = _selectedUserPersonnelId.asStateFlow()
    internal val _adminOwnPersonnelId = MutableStateFlow(
        if (_currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            val initialEmail = _signedInUserEmail.value ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
            settingsManager.getAdminLinkedPersonnelId(initialEmail)
        } else 0L
    )
    val adminOwnPersonnelId: StateFlow<Long> = _adminOwnPersonnelId.asStateFlow()
    internal val _userWorkspaceAdminUid = MutableStateFlow(settingsManager.userWorkspaceAdminUid)
    val userWorkspaceAdminUid: StateFlow<String> = _userWorkspaceAdminUid.asStateFlow()
    internal val _userActivationKeyCode = MutableStateFlow(settingsManager.userActivationKeyCode)
    val userActivationKeyCode: StateFlow<String> = _userActivationKeyCode.asStateFlow()
    internal val _isUserPersonaLocked = MutableStateFlow(settingsManager.isUserPersonaLocked)
    val isUserPersonaLocked: StateFlow<Boolean> = _isUserPersonaLocked.asStateFlow()
    internal val _userActivationState = MutableStateFlow(UserActivationUiState())
    val userActivationState: StateFlow<UserActivationUiState> = _userActivationState.asStateFlow()
    internal val _userRevokedNotice = MutableStateFlow(false)
    val userRevokedNotice: StateFlow<Boolean> = _userRevokedNotice.asStateFlow()
    internal val _adminActivationState = MutableStateFlow(AdminActivationUiState())
    val adminActivationState: StateFlow<AdminActivationUiState> = _adminActivationState.asStateFlow()
    internal val _adminRevokedNoticeKey = MutableStateFlow<String?>(null)
    val adminRevokedNoticeKey: StateFlow<String?> = _adminRevokedNoticeKey.asStateFlow()
    internal val _isSuperAdminActionLoading = MutableStateFlow(false)
    val isSuperAdminActionLoading: StateFlow<Boolean> = _isSuperAdminActionLoading.asStateFlow()
    internal val _superAdminActionMessage = MutableStateFlow<String?>(null)
    val superAdminActionMessage: StateFlow<String?> = _superAdminActionMessage.asStateFlow()
    internal val _isSuperAdmin = MutableStateFlow(
        (isRobolectricRuntime() && settingsManager.isSavedSuperAdmin) ||
            runCatching {
                val u = Firebase.auth.currentUser
                u != null && u.isEmailVerified && isSuperAdminEmail(u.email)
            }.getOrDefault(false)
    )
    val isSuperAdmin: StateFlow<Boolean> = _isSuperAdmin.asStateFlow()
    internal val _isWorkspaceActionLoading = MutableStateFlow(false)
    val isWorkspaceActionLoading: StateFlow<Boolean> = _isWorkspaceActionLoading.asStateFlow()
    internal val _workspaceActionMessage = MutableStateFlow<String?>(null)
    val workspaceActionMessage: StateFlow<String?> = _workspaceActionMessage.asStateFlow()
    internal val _cloudSelectionPersonnel = MutableStateFlow<List<Personnel>>(emptyList())
    val cloudSelectionPersonnel: StateFlow<List<Personnel>> = _cloudSelectionPersonnel.asStateFlow()
    internal val _isCloudSelectionLoading = MutableStateFlow(false)
    val isCloudSelectionLoading: StateFlow<Boolean> = _isCloudSelectionLoading.asStateFlow()
    internal val _cloudSelectionError = MutableStateFlow<String?>(null)
    val cloudSelectionError: StateFlow<String?> = _cloudSelectionError.asStateFlow()
    internal val _claimedByOtherPersonnelIds = MutableStateFlow<Set<Long>>(emptySet())
    val claimedByOtherPersonnelIds: StateFlow<Set<Long>> = _claimedByOtherPersonnelIds.asStateFlow()

    internal var sessionAccessLoggedKey: String? = null
    internal var pendingUserEmail: String? = null
    internal var pendingUserPassword: String? = null
    internal var pendingUserSaveLogin: Boolean = false
    internal var pendingAdminSaveLogin: Boolean = true
    internal var pendingLocalPersonaBindUntilMillis: Long = 0L
    internal var pendingClearCacheJob: Job? = null

    internal val _lastUndoAction = MutableStateFlow<UndoAction?>(null)
    val lastUndoAction: StateFlow<UndoAction?> = _lastUndoAction.asStateFlow()
    internal val _appUpdateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()
    internal val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()
    internal var updateCheckJob: Job? = null
    internal var updateDownloadJob: Job? = null
    internal var lastAvailableUpdate: AppUpdateState.UpdateAvailable? = null
    internal var lastAutoCheckTimestampMs: Long = 0L

    val allPersonnel: StateFlow<List<Personnel>>
    val trashedPersonnel: StateFlow<List<Personnel>>
    val trashedCount: StateFlow<Int>
    val allLeaves: StateFlow<List<LeaveRecord>>
    val personnelCount: StateFlow<Int>
    val leavesCount: StateFlow<Int>
    val allPermanenceAssignments: StateFlow<List<PermanenceAssignment>>

    internal val _selectedAnalyticsYear = MutableStateFlow(settingsManager.selectedAnalyticsYear)
    val selectedAnalyticsYear = _selectedAnalyticsYear.asStateFlow()
    internal val _selectedPermanenceYearMonth = MutableStateFlow(PermanenceScheduler.defaultActiveYearMonth())
    val selectedPermanenceYearMonth = _selectedPermanenceYearMonth.asStateFlow()
    internal val _permanenceCustomOrderIds = MutableStateFlow<List<Long>>(settingsManager.permanenceCustomOrderIds)
    val permanenceCustomOrderIds: StateFlow<List<Long>> = _permanenceCustomOrderIds.asStateFlow()
    internal val dayRefreshTrigger = MutableStateFlow(Personnel.toStartOfDay(System.currentTimeMillis()))
    val todayMillis: StateFlow<Long> = dayRefreshTrigger.asStateFlow()
    internal val _isPermanenceRefreshing = MutableStateFlow(false)
    val isPermanenceRefreshing: StateFlow<Boolean> = _isPermanenceRefreshing.asStateFlow()

    internal val permanenceSyncMutex = Mutex()
    internal var lastSyncedPermanenceInputSignature: String? = null
    internal var permanenceAutoSyncJob: Job? = null

    init {
        val db = AppDatabase.getDatabase(application)
        repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        allPersonnel = combine(repository.allPersonnel, localPersonnelPinsFlow, currentAccessRole, ::applyLocalPinOverrides)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        trashedPersonnel = repository.trashedPersonnel.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        trashedCount = repository.trashedCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        allLeaves = repository.allLeaves.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        personnelCount = repository.personnelCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        leavesCount = repository.leavesCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        allPermanenceAssignments = repository.allPermanenceAssignments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        initCloudSyncAndAutoObserversImpl(application)
    }

    // Derived StateFlows
    val dutyReferenceMap: StateFlow<Map<Long, DutyReferenceInfo>> = combine(allPersonnel, allLeaves, dayRefreshTrigger) { p, l, _ ->
        computeDutyReferenceMap(p, l)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val lastShortLeaveMap: StateFlow<Map<Long, LastShortLeaveInfo>> = combine(allPersonnel, allLeaves, dayRefreshTrigger, ::computeLastShortLeaveMap)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val upcomingScheduledLeavesMap: StateFlow<Map<Long, List<LeaveRecord>>> = combine(allPersonnel, allLeaves, dayRefreshTrigger) { p, l, _ ->
        computeUpcomingScheduledLeavesMap(p, l)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val analyticsReport: StateFlow<LeaveAnalyticsReport> = combine(
        allPersonnel, allLeaves, selectedAnalyticsYear, dutyThresholdDays, dayRefreshTrigger
    ) { p, l, year, threshold, _ ->
        LeaveAnalyticsCalculator.computeReport(p, l, year, threshold)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        LeaveAnalyticsCalculator.computeReport(emptyList(), emptyList(), Calendar.getInstance().get(Calendar.YEAR), SettingsManager.DEFAULT_DUTY_THRESHOLD)
    )

    private val filterParams = combine(
        searchQuery, selectedRank, selectedStatus,
        combine(sortOption, dutyThresholdDays, currentLanguage) { s, t, l -> Triple(s, t, l) }
    ) { query, rankFilter, statusFilter, (sort, threshold, lang) ->
        FilterParams(query, rankFilter, statusFilter, sort, threshold, lang)
    }

    val filteredPersonnel: StateFlow<List<Personnel>> = combine(allPersonnel, allLeaves, filterParams, dayRefreshTrigger, ::computeFilteredPersonnel)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<DashboardStats> = combine(allPersonnel, allLeaves, dutyThresholdDays, dayRefreshTrigger, ::computeDashboardStats)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val uniqueRanks: StateFlow<List<String>> = allPersonnel.map { list -> list.map { it.rank }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedUserPersonnel: StateFlow<Personnel?> = combine(allPersonnel, selectedUserPersonnelId) { list, id ->
        if (id > 0L) list.firstOrNull { it.id == id } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val adminOwnPersonnel: StateFlow<Personnel?> = combine(allPersonnel, adminOwnPersonnelId) { list, id ->
        if (id > 0L) list.firstOrNull { it.id == id && !it.isDeleted } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val notifications: StateFlow<List<AppNotification>> = combine(
        allPersonnel, allLeaves, allPermanenceAssignments,
        combine(pinnedNotificationIds, dismissedNotificationIds, currentAccessRole, selectedUserPersonnelId) { p, d, r, u ->
            Tuple4NotifScope(p, d, r, u)
        },
        combine(dutyThresholdDays, currentLanguage, dayRefreshTrigger) { t, l, _ -> t to l }
    ) { list, leavesList, permAssignments, scope, (threshold, lang) ->
        NotificationCenterBuilder.buildNotifications(list, leavesList, permAssignments, scope.pinned, scope.dismissed, scope.role, scope.selectedUserPid, threshold, lang)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val permanenceMonthSummary: StateFlow<PermanenceMonthSummary> = combine(
        combine(selectedPermanenceYearMonth, allPermanenceAssignments, permanenceCustomOrderIds) { ym, a, o -> Triple(ym, a, o) },
        allPersonnel, allLeaves, dayRefreshTrigger
    ) { (ym, allAssignments, customOrder), personnelList, leavesList, todayStart ->
        PermanenceScheduler.evaluateMonth(ym, allAssignments.filter { it.yearMonth == ym }, personnelList, leavesList, allAssignments, todayStart, customOrder)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        PermanenceScheduler.evaluateMonth(selectedPermanenceYearMonth.value, emptyList(), emptyList(), emptyList(), emptyList(), customOrderIds = permanenceCustomOrderIds.value)
    )

    // Simple preferences & message actions
    fun loadSavedUserCredentials(): Pair<String, String>? = settingsManager.loadUserLoginCredentials()
    fun loadSavedAdminCredentials(): Pair<String, String>? = settingsManager.loadAdminLoginCredentials()
    fun clearUserRevokedNotice() { _userRevokedNotice.value = false }
    fun clearAdminRevokedNotice() { _adminRevokedNoticeKey.value = null }
    fun clearSuperAdminActionMessage() { _superAdminActionMessage.value = null }
    fun clearWorkspaceActionMessage() { _workspaceActionMessage.value = null }
    fun setPersonnelViewMode(mode: PersonnelViewMode) { _personnelViewMode.value = mode; settingsManager.personnelViewMode = mode; notifyLocalSettingsModified() }
    fun setDynamicAnimationsEnabled(enabled: Boolean) { _isDynamicAnimationsEnabled.value = enabled; settingsManager.isDynamicAnimationsEnabled = enabled; notifyLocalSettingsModified() }
    fun setLivingLuxuryMode(enabled: Boolean) { _isLivingLuxuryMode.value = enabled; settingsManager.isLivingLuxuryMode = enabled; notifyLocalSettingsModified() }
    fun setNoScreenshotEnabled(enabled: Boolean) { _isNoScreenshotEnabled.value = enabled; settingsManager.isNoScreenshotEnabled = enabled; notifyLocalSettingsModified() }
    fun setFitToScreenEnabled(enabled: Boolean) { _isFitToScreenEnabled.value = enabled; settingsManager.isFitToScreenEnabled = enabled; notifyLocalSettingsModified() }
    fun setDriveSyncEnabled(enabled: Boolean) { if (!isReadOnlyUser) { _isDriveSyncEnabled.value = enabled; settingsManager.isGoogleDriveSyncEnabled = enabled; notifyLocalSettingsModified() } }
    fun updateLastDriveBackup(time: Long = System.currentTimeMillis()) { if (!isReadOnlyUser) { _lastDriveBackupTime.value = time; settingsManager.lastGoogleDriveBackupTime = time } }
    fun addRecentSearch(query: String) { val t = query.trim(); if (t.length >= 2) { settingsManager.addRecentSearch(t); _recentSearches.value = settingsManager.recentSearches; notifyLocalSettingsModified() } }
    fun removeRecentSearch(query: String) { settingsManager.removeRecentSearch(query); _recentSearches.value = settingsManager.recentSearches; notifyLocalSettingsModified() }
    fun clearRecentSearches() { settingsManager.clearRecentSearches(); _recentSearches.value = emptyList(); notifyLocalSettingsModified() }
    fun setAnalyticsYear(year: Int) { _selectedAnalyticsYear.value = year; settingsManager.selectedAnalyticsYear = year; notifyLocalSettingsModified() }
    fun setLanguage(lang: AppLanguage) { _currentLanguage.value = lang; settingsManager.language = lang.code; notifyLocalSettingsModified() }
    fun setFullAppGlassEnabled(enabled: Boolean) = updateLiquidGlassOptics { it.copy(isFullAppGlassEnabled = enabled) }
    fun setDutyThreshold(days: Int) { if (!isReadOnlyUser) { val s = days.coerceIn(5, 365); _dutyThresholdDays.value = s; settingsManager.dutyThresholdDays = s; notifyLocalSettingsModified() } }
    fun setBiometricLock(enabled: Boolean) { settingsManager.isBiometricEnabled = enabled; _isBiometricEnabled.value = enabled; if (!enabled) _isLocked.value = false; notifyLocalSettingsModified() }
    fun unlockWithBiometric(): Boolean { _isLocked.value = false; return true }
    fun lockApp() { if (isBiometricEnabled.value) _isLocked.value = true }
    fun refreshUserAccessLogs() { if (!isReadOnlyUser && isCloudSyncInitialized) viewModelScope.launch(Dispatchers.IO) { cloudSyncManager.refreshUserAccessLogs() } }
    fun clearUserAccessLogs() { if (!isReadOnlyUser && isCloudSyncInitialized) viewModelScope.launch(Dispatchers.IO) { cloudSyncManager.clearAllUserAccessLogs() } }
    fun previewAuthSettingsProfile(profile: SettingsProfile) { if (currentAccessRole.value == AppAccessRole.UNSELECTED && settingsManager.activeProfile != profile) reloadProfileSettings(profile) }
    fun refreshDateSensitiveState(nowMillis: Long = System.currentTimeMillis()) {
        val todayStart = Personnel.toStartOfDay(nowMillis)
        if (dayRefreshTrigger.value != todayStart) dayRefreshTrigger.value = todayStart
        viewModelScope.launch(Dispatchers.IO) { activateDueScheduledLeavesIfNeededImpl(todayStart) }
        sealCompletedPastPermanenceMonths(todayStart)
    }

    internal fun stopPermanenceAutoSyncForTest() { permanenceAutoSyncJob?.cancel(); permanenceAutoSyncJob = null }
    internal fun setClaimedByOtherPersonnelIdsForTest(ids: Set<Long>) {
        if (!isRobolectricRuntime()) return
        _claimedByOtherPersonnelIds.value = ids
        if (ids.isNotEmpty()) _cloudSelectionPersonnel.value = _cloudSelectionPersonnel.value.filter { it.id !in ids }
    }

    // Delegated Auth, Workspace & Error Report Operations
    fun selectUserRole(email: String? = null, passwordForSave: String? = null, saveLogin: Boolean = true, selectedPersonnelId: Long? = null) = selectUserRoleImpl(email, passwordForSave, saveLogin, selectedPersonnelId)
    fun prepareUserPersonaSelection(email: String? = null, passwordForSave: String? = null, saveLogin: Boolean = true) = prepareUserPersonaSelectionImpl(email, passwordForSave, saveLogin)
    fun cancelPendingUserPersonaSelection() = cancelPendingUserPersonaSelectionImpl()
    fun resetUserActivationToKeyEntry() = resetUserActivationToKeyEntryImpl()
    fun resolveUserWorkspaceAfterGoogleSignIn(email: String?, saveLogin: Boolean, onOutcome: (UserPostAuthRoute) -> Unit) = resolveUserWorkspaceAfterGoogleSignInImpl(email, saveLogin, onOutcome)
    fun submitUserGoogleLoginWithPreKey(preEnteredKey: String, email: String?, saveLogin: Boolean, onOutcome: (UserPostAuthRoute) -> Unit) = submitUserGoogleLoginWithPreKeyImpl(preEnteredKey, email, saveLogin, onOutcome)
    fun submitUserActivationKey(rawKey: String, saveLogin: Boolean, onOutcome: (UserPostAuthRoute) -> Unit) = submitUserActivationKeyImpl(rawKey, saveLogin, onOutcome)
    fun leaveCurrentWorkspaceAsUser() = leaveCurrentWorkspaceAsUserImpl()
    internal fun persistUserWorkspaceBinding(adminUid: String, keyCode: String, joinedEpoch: Int, lockPersona: Boolean) = persistUserWorkspaceBindingImpl(adminUid, keyCode, joinedEpoch, lockPersona)
    internal suspend fun clearLocalUserBindingAndCache() = clearLocalUserBindingAndCacheImpl()
    internal suspend fun handleWorkspaceMembershipInvalidated(revoked: Boolean) = handleWorkspaceMembershipInvalidatedImpl(revoked)
    internal suspend fun handleCloudBoundPersonnelSynced(personnelId: Long, locked: Boolean) = handleCloudBoundPersonnelSyncedImpl(personnelId, locked)
    fun ensureWorkspaceInitializedNow() = ensureWorkspaceInitializedNowImpl()
    fun toggleWorkspaceKeyPaused() = toggleWorkspaceKeyPausedImpl()
    fun toggleWorkspaceRequireApproval() = toggleWorkspaceRequireApprovalImpl()
    fun setWorkspaceKeyExpiryHours(hoursFromNowOrZero: Long) = setWorkspaceKeyExpiryHoursImpl(hoursFromNowOrZero)
    fun setWorkspaceMaxMembers(maxCap: Int) = setWorkspaceMaxMembersImpl(maxCap)
    fun rotateWorkspaceActivationKey(revokeExistingSessions: Boolean) = rotateWorkspaceActivationKeyImpl(revokeExistingSessions)
    fun approveWorkspaceMember(memberUid: String) = approveWorkspaceMemberImpl(memberUid)
    fun revokeWorkspaceMember(memberUid: String) = revokeWorkspaceMemberImpl(memberUid)
    fun removeWorkspaceMember(memberUid: String) = removeWorkspaceMemberImpl(memberUid)
    fun assignWorkspaceMemberPersonnel(memberUid: String, personnelId: Long) = assignWorkspaceMemberPersonnelImpl(memberUid, personnelId)
    fun ensureValidSelectedUserPersonnel(activePersonnel: List<Personnel>): Boolean = ensureValidSelectedUserPersonnelImpl(activePersonnel)
    fun refreshCloudPersonnelForSelection() = refreshCloudPersonnelForSelectionImpl()
    internal fun finalizeUserPersonaSelection(personnelId: Long, email: String?, triggerCloudRefresh: Boolean) = finalizeUserPersonaSelectionImpl(personnelId, email, triggerCloudRefresh)
    fun completeUserPersonaSelection(personnelId: Long) = completeUserPersonaSelectionImpl(personnelId)
    internal fun finalizeUserPersonaUpdate(personnelId: Long) = finalizeUserPersonaUpdateImpl(personnelId)
    fun updateSelectedUserPersonnel(personnelId: Long, onResult: ((Boolean) -> Unit)? = null) = updateSelectedUserPersonnelImpl(personnelId, onResult)
    fun updateAdminOwnPersonnel(personnelId: Long) = updateAdminOwnPersonnelImpl(personnelId)
    fun updateSignedInUserEmail(email: String?) = updateSignedInUserEmailImpl(email)
    fun resolveAdminAccessAfterAuth(email: String?, saveLogin: Boolean, passwordForSave: String? = null, onOutcome: (AdminPostAuthRoute) -> Unit) = resolveAdminAccessAfterAuthImpl(email, saveLogin, passwordForSave, onOutcome)
    fun submitAdminAccessRequest(workspaceTitle: String) = submitAdminAccessRequestImpl(workspaceTitle)
    fun submitAdminActivationCode(rawCode: String, saveLogin: Boolean = pendingAdminSaveLogin, onOutcome: (AdminPostAuthRoute) -> Unit) = submitAdminActivationCodeImpl(rawCode, saveLogin, onOutcome)
    internal suspend fun handleAdminAuthorizationInvalidated(status: AdminAccountStatus) = handleAdminAuthorizationInvalidatedImpl(status)
    fun approveAdminAccessRequest(applicantUid: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) = approveAdminAccessRequestImpl(applicantUid, onCodeIssued)
    fun issueManualAdminCode(targetEmail: String, workspaceTitle: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) = issueManualAdminCodeImpl(targetEmail, workspaceTitle, onCodeIssued)
    fun deleteOrRejectAdminRequest(applicantUid: String, deleteEntirely: Boolean) = deleteOrRejectAdminRequestImpl(applicantUid, deleteEntirely)
    fun setSubAdminStatus(adminUid: String, activationCode: String, status: AdminAccountStatus) = setSubAdminStatusImpl(adminUid, activationCode, status)
    fun rotateSubAdminCode(adminUid: String, oldCode: String, targetEmail: String, workspaceTitle: String, onRotated: ((AdminActivationCodeEntry) -> Unit)? = null) = rotateSubAdminCodeImpl(adminUid, oldCode, targetEmail, workspaceTitle, onRotated)
    fun setErrorReportStatus(docId: String, status: ErrorReportStatus) = setErrorReportStatusImpl(docId, status)
    fun setErrorReportGroupStatus(docIds: List<String>, status: ErrorReportStatus) = setErrorReportGroupStatusImpl(docIds, status)
    fun deleteErrorReportGroup(docIds: List<String>) = deleteErrorReportGroupImpl(docIds)
    fun clearResolvedErrorReports() = clearResolvedErrorReportsImpl()

    // Delegated Role Transitions, Settings & Notifications
    internal fun reloadProfileSettings(profile: SettingsProfile) = reloadProfileSettingsImpl(profile)
    fun authenticateAdministratorForTest(email: String = AUTHORIZED_ADMIN_EMAIL): Boolean = if (isRobolectricRuntime()) enterAuthenticatedAdministrator(email = email, saveLogin = true) else false
    fun enterAuthenticatedAdministrator(email: String? = null, passwordForSave: String? = null, saveLogin: Boolean = true, activationCode: String = settingsManager.savedAdminActivationCode, isSuperAdminAccount: Boolean = isSuperAdminEmail(email)): Boolean = enterAuthenticatedAdministratorImpl(email, passwordForSave, saveLogin, activationCode, isSuperAdminAccount)
    fun switchAccessRole() = switchAccessRoleImpl()
    fun logoutAccessRole() = logoutAccessRoleImpl()
    fun setRobolectricTestRole(role: AppAccessRole) = setRobolectricTestRoleImpl(role)
    fun toggleTheme() = toggleThemeImpl()
    fun cycleTopBarThemeMode() = cycleTopBarThemeModeImpl()
    fun setThemeMode(mode: AppThemeMode) = setThemeModeImpl(mode)
    fun setThemeEngine(presetId: String) = setThemeEngineImpl(presetId)
    fun checkUpcomingNotifications(): Int = checkUpcomingNotificationsImpl()
    fun markNotificationViewed(notification: AppNotification) = markNotificationKeyViewedImpl(notification.occurrenceKey.ifBlank { notification.id })
    fun markNotificationKeyViewed(key: String) = markNotificationKeyViewedImpl(key)
    fun updateLiquidGlassOptics(transform: (LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig) = updateLiquidGlassOpticsImpl(transform)
    fun resetLiquidGlassOptics() = resetLiquidGlassOpticsImpl()
    fun recordUserAccessSessionIfNeeded() = recordUserAccessSessionIfNeededImpl()
    internal fun recordUserAccessEvent(eventType: String, personnelId: Long) = recordUserAccessEventImpl(eventType, personnelId)
    fun togglePinNotification(id: String) = togglePinNotificationImpl(id)
    fun dismissNotification(id: String) = dismissNotificationImpl(id)
    fun clearAllNotifications() = clearAllNotificationsImpl()
    fun restoreDismissedNotifications() = restoreDismissedNotificationsImpl()
    fun setUserNotificationSchedule(hour: Int, minute: Int) = setUserNotificationScheduleImpl(hour, minute)

    // Delegated Leave, Personnel, Undo & Trash Operations
    fun undo() = undoImpl()
    fun savePersonnel(id: Long = 0, fullName: String, fullNameLatin: String = "", rank: String, registrationNumber: String, startDateMillis: Long, returnDateMillis: Long, isReturnedToDuty: Boolean, leaveType: String, wilaya: String, notes: String) = savePersonnelImpl(id, fullName, fullNameLatin, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes)
    fun confirmReturnToDuty(id: Long) = confirmReturnToDutyImpl(id)
    fun grantNewLeaveWithType(personnelId: Long, leaveType: String, startDateMillis: Long, returnDateMillis: Long) = grantNewLeaveWithTypeImpl(personnelId, leaveType, startDateMillis, returnDateMillis)
    fun confirmScheduledLeaveAndStartOfficialCount(record: LeaveRecord) = confirmScheduledLeaveAndStartOfficialCountImpl(record)
    fun extendPersonnelLeave(personnelId: Long, newReturnDateMillis: Long, reasonNote: String = "") = extendPersonnelLeaveImpl(personnelId, newReturnDateMillis, reasonNote)
    fun extendLeaveRecord(record: LeaveRecord, newReturnDateMillis: Long, reasonNote: String = "") = extendLeaveRecordImpl(record, newReturnDateMillis, reasonNote)
    fun deleteLeaveRecord(leave: LeaveRecord) = deleteLeaveRecordImpl(leave)
    fun deletePersonnel(personnel: Personnel) = deletePersonnelImpl(personnel)
    fun restorePersonnelFromTrash(personnel: Personnel) = restorePersonnelFromTrashImpl(personnel)
    fun restoreAllFromTrash() = restoreAllFromTrashImpl()
    fun deletePersonnelPermanently(personnel: Personnel) = deletePersonnelPermanentlyImpl(personnel)
    fun emptyTrash() = emptyTrashImpl()
    fun togglePinPersonnel(personnel: Personnel) = togglePinPersonnelImpl(personnel)

    // Delegated Backup, Export/Import & In-App Updates
    fun exportPdf(context: Context) = exportPdfImpl(context)
    fun resetToSampleData() = resetToSampleDataImpl()
    fun generateCsvContent(): String = generateCsvContentImpl()
    fun generateJsonContent(): String = generateJsonContentImpl()
    fun importPersonnelFromJson(jsonString: String, replaceAll: Boolean = false, onComplete: ((Boolean, String) -> Unit)? = null): Pair<Boolean, String> = importPersonnelFromJsonImpl(jsonString, replaceAll, onComplete)
    fun deletePersonnelFromRoom(personnel: Personnel) = deletePersonnelFromRoomImpl(personnel)
    fun clearAllRoomData() = clearAllRoomDataImpl()
    fun openUpdateDialog() = openUpdateDialogImpl()
    fun checkForAppUpdate(manual: Boolean = true) = checkForAppUpdateImpl(manual)
    fun startAppUpdateDownload() = startAppUpdateDownloadImpl()
    fun cancelAppUpdateDownload() = cancelAppUpdateDownloadImpl()
    fun installDownloadedApk() = installDownloadedApkImpl()
    fun refreshInstallPermissionState() = refreshInstallPermissionStateImpl()
    fun dismissUpdateDialog() = dismissUpdateDialogImpl()

    // Delegated Permanence Scheduling Operations
    fun selectPermanenceMonth(yearMonth: String) = selectPermanenceMonthImpl(yearMonth)
    fun shiftPermanenceMonth(deltaMonths: Int) = shiftPermanenceMonthImpl(deltaMonths)
    fun resetPermanenceToCurrentMonth() = resetPermanenceToCurrentMonthImpl()
    fun isPermanenceMonthSealedOrBeforeStart(yearMonth: String = selectedPermanenceYearMonth.value, todayStart: Long = dayRefreshTrigger.value): Boolean = isPermanenceMonthSealedOrBeforeStartImpl(yearMonth, todayStart)
    fun sealCompletedPastPermanenceMonths(todayMillisSnapshot: Long = dayRefreshTrigger.value, onComplete: (() -> Unit)? = null) = sealCompletedPastPermanenceMonthsImpl(todayMillisSnapshot, onComplete)
    fun updatePermanenceCustomOrder(orderedIds: List<Long>, regenerateCurrentMonth: Boolean = true, preserveLocked: Boolean = true, onComplete: ((Boolean) -> Unit)? = null) = updatePermanenceCustomOrderImpl(orderedIds, regenerateCurrentMonth, preserveLocked, onComplete)
    fun ensurePermanenceMonthGenerated(yearMonth: String = selectedPermanenceYearMonth.value) = ensurePermanenceMonthGeneratedImpl(yearMonth)
    fun pullToRefreshPermanenceByOrder(onComplete: (Boolean) -> Unit = {}) = pullToRefreshPermanenceByOrderImpl(onComplete)
    fun regeneratePermanenceMonth(preserveLocked: Boolean = true, onComplete: ((Boolean) -> Unit)? = null) = regeneratePermanenceMonthImpl(preserveLocked, onComplete)
    fun assignPermanenceDayOrWeekend(dayOfMonth: Int, newPersonnelId: Long, lockAfterAssign: Boolean = true) = assignPermanenceDayOrWeekendImpl(dayOfMonth, newPersonnelId, lockAfterAssign)
    fun swapPermanenceWeekdays(dayA: Int, dayB: Int, onResult: ((Boolean, String) -> Unit)? = null) = swapPermanenceWeekdaysImpl(dayA, dayB, onResult)
    fun togglePermanenceLock(dayOfMonth: Int) = togglePermanenceLockImpl(dayOfMonth)
    fun exportPermanencePdf(context: Context) = exportPermanencePdfImpl(context)

    companion object {
        const val AUTHORIZED_ADMIN_EMAIL = FirestoreCloudSyncManager.SUPER_ADMIN_EMAIL
        private val ADMIN_EMAIL_FORMAT_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        fun sortPersonnelPinnedFirst(list: List<Personnel>, sort: SortOption, lang: AppLanguage = AppLanguage.ARABIC): List<Personnel> =
            sortPersonnelPinnedFirstImpl(list, sort, lang)
        internal fun formatCsvCell(value: String): String = formatCsvCellImpl(value)
    }
}
