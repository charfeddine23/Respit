package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportStatus
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.SilentErrorReporter
import com.example.cloud.SyncedAppSettings
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.AppDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.data.AppNotification
import com.example.data.AppThemeMode
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveAnalyticsCalculator
import com.example.data.LeaveAnalyticsReport
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceMonthSummary
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.data.normalizeRank
import com.example.data.normalizeWilaya
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateState
import com.example.util.LeaveNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

enum class AppAccessRole {
    UNSELECTED,
    USER,
    ADMINISTRATOR
}

enum class UserActivationPhase {
    IDLE,
    CHECKING,
    NEED_KEY,
    PENDING_APPROVAL,
    READY_FOR_PERSONA,
    ERROR
}

data class UserActivationUiState(
    val phase: UserActivationPhase = UserActivationPhase.IDLE,
    val keyCode: String = "",
    val workspaceTitle: String = "",
    val adminUid: String = "",
    val errorKey: String? = null,
    val errorDetail: String? = null
)

enum class UserPostAuthRoute {
    ACTIVATE_KEY,
    PENDING_APPROVAL,
    SELECT_PERSONA,
    ENTER_DASHBOARD
}

enum class AdminActivationPhase {
    IDLE,
    CHECKING,
    NEED_CODE_OR_REQUEST,
    PENDING_APPROVAL,
    BLOCKED_PAUSED,
    BLOCKED_REVOKED,
    ERROR
}

data class AdminActivationUiState(
    val phase: AdminActivationPhase = AdminActivationPhase.IDLE,
    val signedInEmail: String = "",
    val workspaceTitle: String = "",
    val issuedCode: String = "",
    val errorKey: String? = null,
    val errorDetail: String? = null
)

enum class AdminPostAuthRoute {
    ACTIVATION_GATE,
    ENTER_DASHBOARD
}

enum class SortOption(val titleAr: String) {
    RETURN_SOON("الأقرب موعد دخول"),
    OVERDUE_FIRST("المتأخرون أولاً"),
    START_DESC("الأحدث استفادة"),
    NAME_ASC("الاسم (أ - ي)"),
    REG_ASC("رقم التسجيل");

    fun getTitle(lang: AppLanguage): String = when (this) {
        RETURN_SOON -> AppStrings.get("sort_return_soon", lang)
        OVERDUE_FIRST -> AppStrings.get("sort_overdue_first", lang)
        START_DESC -> AppStrings.get("sort_start_desc", lang)
        NAME_ASC -> AppStrings.get("sort_name_asc", lang)
        REG_ASC -> AppStrings.get("sort_reg_asc", lang)
    }
}

data class DashboardStats(
    val total: Int = 0,
    val atHome: Int = 0,
    val returningToday: Int = 0,
    val overdue: Int = 0,
    val onDuty: Int = 0,
    val upcoming: Int = 0,
    val eligible: Int = 0,
    val scheduledUpcoming: Int = 0
)

sealed class UndoAction(val description: String) {
    data class Deleted(val personnel: Personnel) : UndoAction("تراجع عن حذف فرد")
    data class Updated(val previous: Personnel) : UndoAction("تراجع عن تعديل بيانات")
    data class Added(val id: Long) : UndoAction("تراجع عن إضافة فرد")
    data class ReturnedToDuty(val previous: Personnel) : UndoAction("تراجع عن استئناف العمل")
    data class ExtendedLeave(
        val previousPersonnel: Personnel?,
        val previousLeave: LeaveRecord?
    ) : UndoAction("تراجع عن تمديد الإجازة")
    data class DeletedLeave(
        val leave: LeaveRecord,
        val previousPersonnel: Personnel?
    ) : UndoAction("تراجع عن حذف سجل الإجازة")
    data class ConfirmedScheduledLeave(
        val previousPersonnel: Personnel?,
        val previousLeave: LeaveRecord
    ) : UndoAction("تراجع عن تأكيد الإجازة المجدولة")
    data class Imported(
        val previousList: List<Personnel>,
        val previousPermanence: List<PermanenceAssignment> = emptyList(),
        val previousCustomOrderIds: List<Long> = emptyList()
    ) : UndoAction("تراجع عن استيراد البيانات")

    fun getDescription(lang: AppLanguage): String = when (this) {
        is Deleted -> AppStrings.get("undo_deleted", lang)
        is Updated -> AppStrings.get("undo_updated", lang)
        is Added -> AppStrings.get("undo_added", lang)
        is ReturnedToDuty -> AppStrings.get("undo_returned", lang)
        is ExtendedLeave -> AppStrings.get("undo_extended", lang)
        is DeletedLeave -> AppStrings.get("undo_deleted_leave", lang)
        is ConfirmedScheduledLeave -> AppStrings.get("undo_confirmed_leave", lang)
        is Imported -> AppStrings.get("undo_imported", lang)
    }
}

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
    internal val isCloudSyncInitialized: Boolean
        get() = ::cloudSyncManager.isInitialized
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

    internal fun notifyLocalSettingsModified(immediate: Boolean = false) {
        settingsManager.settingsUpdatedAtMillis = System.currentTimeMillis()
        if (_currentAccessRole.value == AppAccessRole.USER ||
            settingsManager.activeProfile == SettingsProfile.USER
        ) {
            return
        }
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.markLocalSettingsChanged(immediate = immediate)
        }
    }

    internal fun notifyLocalDataModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.markLocalDataChanged(immediate = immediate)
        }
    }

    internal fun notifyLocalPermanenceModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.markLocalPermanenceChanged(immediate = immediate)
        }
    }

    internal fun refreshCloudSyncSessionForRole(
        role: AppAccessRole,
        email: String? = null,
        forceRefresh: Boolean = false
    ) {
        if (!::cloudSyncManager.isInitialized) return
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

    fun triggerCloudSyncOnAppEntry() {
        refreshCloudSyncSessionForRole(currentAccessRole.value, _signedInUserEmail.value)
    }

    fun triggerManualCloudSync() {
        if (::cloudSyncManager.isInitialized) {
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

    val searchQuery = MutableStateFlow("")
    val selectedRank = MutableStateFlow("ALL")
    val selectedStatus = MutableStateFlow("ALL")
    val sortOption = MutableStateFlow(SortOption.RETURN_SOON)

    // User preferences & settings state
    private val _currentThemeMode = MutableStateFlow(settingsManager.themeMode)
    val currentThemeMode = _currentThemeMode.asStateFlow()
    private val _selectedThemeEngineId = MutableStateFlow(settingsManager.selectedThemeEngineId)
    val selectedThemeEngineId = _selectedThemeEngineId.asStateFlow()
    private val _lastCustomThemeEngineId = MutableStateFlow(
        settingsManager.lastCustomThemeEngineId.ifBlank { settingsManager.selectedThemeEngineId }
    )
    val lastCustomThemeEngineId = _lastCustomThemeEngineId.asStateFlow()
    val isDarkMode = MutableStateFlow(
        com.example.ui.theme.ThemeEngine.findById(settingsManager.selectedThemeEngineId)?.isDark
            ?: settingsManager.isDarkMode
    )
    private val _dutyThresholdDays = MutableStateFlow(settingsManager.dutyThresholdDays)
    val dutyThresholdDays = _dutyThresholdDays.asStateFlow()
    private val _isBiometricEnabled = MutableStateFlow(settingsManager.isBiometricEnabled)
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()
    private val _isLocked = MutableStateFlow(settingsManager.isBiometricEnabled)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private val _currentLanguage = MutableStateFlow(AppLanguage.fromCode(settingsManager.language))
    val currentLanguage = _currentLanguage.asStateFlow()

    // Dynamic UI Animations state (Master toggle for weak device optimization)
    private val _isDynamicAnimationsEnabled = MutableStateFlow(settingsManager.isDynamicAnimationsEnabled)
    val isDynamicAnimationsEnabled = _isDynamicAnimationsEnabled.asStateFlow()

    fun setDynamicAnimationsEnabled(enabled: Boolean) {
        _isDynamicAnimationsEnabled.value = enabled
        settingsManager.isDynamicAnimationsEnabled = enabled
        notifyLocalSettingsModified()
    }

    // Living & Ultra-Luxury Mode (Breathing UI + Maximum Visual Fidelity)
    private val _isLivingLuxuryMode = MutableStateFlow(settingsManager.isLivingLuxuryMode)
    val isLivingLuxuryMode = _isLivingLuxuryMode.asStateFlow()

    fun setLivingLuxuryMode(enabled: Boolean) {
        _isLivingLuxuryMode.value = enabled
        settingsManager.isLivingLuxuryMode = enabled
        notifyLocalSettingsModified()
    }

    // App entry role access gate: USER (read-only) vs ADMINISTRATOR (full access)
    internal val _isAdminPasswordSaved = MutableStateFlow(settingsManager.isAdminPasswordVerified)
    val isAdminPasswordSaved: StateFlow<Boolean> = _isAdminPasswordSaved.asStateFlow()

    internal val _isUserLoginSaved = MutableStateFlow(settingsManager.isUserLoginSaved)
    val isUserLoginSaved: StateFlow<Boolean> = _isUserLoginSaved.asStateFlow()

    internal val _isAdminLoginSaved = MutableStateFlow(settingsManager.isAdminLoginSaved)
    val isAdminLoginSaved: StateFlow<Boolean> = _isAdminLoginSaved.asStateFlow()

    internal val _signedInUserEmail = MutableStateFlow<String?>(
        runCatching { Firebase.auth.currentUser?.email }.getOrNull()
    )
    val signedInUserEmail: StateFlow<String?> = _signedInUserEmail.asStateFlow()

    val wasUserRoleSaved: Boolean
        get() = settingsManager.savedAccessRole == AppAccessRole.USER.name

    val wasAdminRoleSaved: Boolean
        get() = settingsManager.savedAccessRole == AppAccessRole.ADMINISTRATOR.name

    val isUserCredentialsSaved: Boolean
        get() = settingsManager.isUserCredentialsSaved

    val isAdminCredentialsSaved: Boolean
        get() = settingsManager.isAdminCredentialsSaved

    fun loadSavedUserCredentials(): Pair<String, String>? =
        settingsManager.loadUserLoginCredentials()

    fun loadSavedAdminCredentials(): Pair<String, String>? =
        settingsManager.loadAdminLoginCredentials()

    internal val _currentAccessRole = MutableStateFlow(resolveInitialAccessRole(settingsManager))
    val currentAccessRole: StateFlow<AppAccessRole> = _currentAccessRole.asStateFlow()
    val isReadOnlyUser: Boolean
        get() = _currentAccessRole.value == AppAccessRole.USER

    private val localPersonnelPinsFlow = MutableStateFlow(settingsManager.pinnedPersonnelMap)

    internal val _selectedUserPersonnelId = MutableStateFlow(settingsManager.userSettings.selectedUserPersonnelId)
    val selectedUserPersonnelId: StateFlow<Long> = _selectedUserPersonnelId.asStateFlow()

    internal val _adminOwnPersonnelId = MutableStateFlow(
        if (_currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            val initialEmail = _signedInUserEmail.value
                ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
            settingsManager.getAdminLinkedPersonnelId(initialEmail)
        } else {
            0L
        }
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

    internal fun setClaimedByOtherPersonnelIdsForTest(ids: Set<Long>) {
        if (!isRobolectricRuntime()) return
        _claimedByOtherPersonnelIds.value = ids
        if (ids.isNotEmpty()) {
            _cloudSelectionPersonnel.value = _cloudSelectionPersonnel.value.filter { it.id !in ids }
        }
    }

    private val _userNotificationHour = MutableStateFlow(settingsManager.userNotificationHour)
    val userNotificationHour = _userNotificationHour.asStateFlow()
    private val _userNotificationMinute = MutableStateFlow(settingsManager.userNotificationMinute)
    val userNotificationMinute = _userNotificationMinute.asStateFlow()
    private val _liquidGlassOptics = MutableStateFlow(settingsManager.liquidGlassOpticsConfig)
    val liquidGlassOptics = _liquidGlassOptics.asStateFlow()
    private val _personnelViewMode = MutableStateFlow(settingsManager.personnelViewMode)
    val personnelViewMode = _personnelViewMode.asStateFlow()

    fun setPersonnelViewMode(mode: com.example.data.PersonnelViewMode) {
        _personnelViewMode.value = mode
        settingsManager.personnelViewMode = mode
        notifyLocalSettingsModified()
    }

    private val _userAccessLogsFallback = MutableStateFlow<List<UserAccessLogEntry>>(emptyList())
    val userAccessLogs: StateFlow<List<UserAccessLogEntry>>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.userAccessLogs else _userAccessLogsFallback

    private val _isUserAccessLogsLoadingFallback = MutableStateFlow(false)
    val isUserAccessLogsLoading: StateFlow<Boolean>
        get() = if (::cloudSyncManager.isInitialized) cloudSyncManager.isUserAccessLogsLoading else _isUserAccessLogsLoadingFallback

    internal var sessionAccessLoggedKey: String? = null

    internal var pendingUserEmail: String? = null
    internal var pendingUserPassword: String? = null
    internal var pendingUserSaveLogin: Boolean = false
    internal var pendingAdminSaveLogin: Boolean = true
    internal var pendingLocalPersonaBindUntilMillis: Long = 0L
    private var pendingClearCacheJob: Job? = null

    fun clearUserRevokedNotice() {
        _userRevokedNotice.value = false
    }

    fun clearAdminRevokedNotice() {
        _adminRevokedNoticeKey.value = null
    }

    fun clearSuperAdminActionMessage() {
        _superAdminActionMessage.value = null
    }

    fun clearWorkspaceActionMessage() {
        _workspaceActionMessage.value = null
    }

    internal fun reloadProfileSettings(profile: SettingsProfile) {
        settingsManager.activeProfile = profile
        val store = settingsManager.storeFor(profile)
        val preset = com.example.ui.theme.ThemeEngine.findById(store.selectedThemeEngineId)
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

    fun previewAuthSettingsProfile(profile: SettingsProfile) {
        if (currentAccessRole.value != AppAccessRole.UNSELECTED) return
        if (settingsManager.activeProfile != profile) {
            reloadProfileSettings(profile)
        }
    }

    // -------------------------------------------------------------------------
    // Delegated User/Admin Auth, Workspace Management & Error Report Operations
    // -------------------------------------------------------------------------

    fun selectUserRole(
        email: String? = null,
        passwordForSave: String? = null,
        saveLogin: Boolean = true,
        selectedPersonnelId: Long? = null
    ) = selectUserRoleImpl(email, passwordForSave, saveLogin, selectedPersonnelId)

    fun prepareUserPersonaSelection(
        email: String? = null,
        passwordForSave: String? = null,
        saveLogin: Boolean = true
    ) = prepareUserPersonaSelectionImpl(email, passwordForSave, saveLogin)

    fun cancelPendingUserPersonaSelection() = cancelPendingUserPersonaSelectionImpl()
    fun resetUserActivationToKeyEntry() = resetUserActivationToKeyEntryImpl()
    fun resolveUserWorkspaceAfterGoogleSignIn(
        email: String?,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) = resolveUserWorkspaceAfterGoogleSignInImpl(email, saveLogin, onOutcome)

    fun submitUserGoogleLoginWithPreKey(
        preEnteredKey: String,
        email: String?,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) = submitUserGoogleLoginWithPreKeyImpl(preEnteredKey, email, saveLogin, onOutcome)

    fun submitUserActivationKey(
        rawKey: String,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) = submitUserActivationKeyImpl(rawKey, saveLogin, onOutcome)

    fun leaveCurrentWorkspaceAsUser() = leaveCurrentWorkspaceAsUserImpl()
    internal fun persistUserWorkspaceBinding(
        adminUid: String,
        keyCode: String,
        joinedEpoch: Int,
        lockPersona: Boolean
    ) = persistUserWorkspaceBindingImpl(adminUid, keyCode, joinedEpoch, lockPersona)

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
    fun ensureValidSelectedUserPersonnel(activePersonnel: List<Personnel>) : Boolean = ensureValidSelectedUserPersonnelImpl(activePersonnel)
    fun refreshCloudPersonnelForSelection() = refreshCloudPersonnelForSelectionImpl()
    internal fun finalizeUserPersonaSelection(
        personnelId: Long,
        email: String?,
        triggerCloudRefresh: Boolean
    ) = finalizeUserPersonaSelectionImpl(personnelId, email, triggerCloudRefresh)

    fun completeUserPersonaSelection(personnelId: Long) = completeUserPersonaSelectionImpl(personnelId)
    internal fun finalizeUserPersonaUpdate(personnelId: Long) = finalizeUserPersonaUpdateImpl(personnelId)
    fun updateSelectedUserPersonnel(
        personnelId: Long,
        onResult: ((Boolean) -> Unit)? = null
    ) = updateSelectedUserPersonnelImpl(personnelId, onResult)

    fun updateAdminOwnPersonnel(personnelId: Long) = updateAdminOwnPersonnelImpl(personnelId)
    fun updateSignedInUserEmail(email: String?) = updateSignedInUserEmailImpl(email)
    fun resolveAdminAccessAfterAuth(
        email: String?,
        saveLogin: Boolean,
        passwordForSave: String? = null,
        onOutcome: (AdminPostAuthRoute) -> Unit
    ) = resolveAdminAccessAfterAuthImpl(email, saveLogin, passwordForSave, onOutcome)

    fun submitAdminAccessRequest(workspaceTitle: String) = submitAdminAccessRequestImpl(workspaceTitle)
    fun submitAdminActivationCode(
        rawCode: String,
        saveLogin: Boolean = pendingAdminSaveLogin,
        onOutcome: (AdminPostAuthRoute) -> Unit
    ) = submitAdminActivationCodeImpl(rawCode, saveLogin, onOutcome)

    internal suspend fun handleAdminAuthorizationInvalidated(status: AdminAccountStatus) = handleAdminAuthorizationInvalidatedImpl(status)
    fun approveAdminAccessRequest(applicantUid: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) = approveAdminAccessRequestImpl(applicantUid, onCodeIssued)
    fun issueManualAdminCode(targetEmail: String, workspaceTitle: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) = issueManualAdminCodeImpl(targetEmail, workspaceTitle, onCodeIssued)
    fun deleteOrRejectAdminRequest(applicantUid: String, deleteEntirely: Boolean) = deleteOrRejectAdminRequestImpl(applicantUid, deleteEntirely)
    fun setSubAdminStatus(adminUid: String, activationCode: String, status: AdminAccountStatus) = setSubAdminStatusImpl(adminUid, activationCode, status)
    fun rotateSubAdminCode(
        adminUid: String,
        oldCode: String,
        targetEmail: String,
        workspaceTitle: String,
        onRotated: ((AdminActivationCodeEntry) -> Unit)? = null
    ) = rotateSubAdminCodeImpl(adminUid, oldCode, targetEmail, workspaceTitle, onRotated)

    fun setErrorReportStatus(docId: String, status: ErrorReportStatus) = setErrorReportStatusImpl(docId, status)
    fun setErrorReportGroupStatus(docIds: List<String>, status: ErrorReportStatus) = setErrorReportGroupStatusImpl(docIds, status)
    fun deleteErrorReportGroup(docIds: List<String>) = deleteErrorReportGroupImpl(docIds)
    fun clearResolvedErrorReports() = clearResolvedErrorReportsImpl()

    fun authenticateAdministratorForTest(email: String = AUTHORIZED_ADMIN_EMAIL): Boolean {
        if (!isRobolectricRuntime()) return false
        return enterAuthenticatedAdministrator(email = email, saveLogin = true)
    }

    fun enterAuthenticatedAdministrator(
        email: String? = null,
        passwordForSave: String? = null,
        saveLogin: Boolean = true,
        activationCode: String = settingsManager.savedAdminActivationCode,
        isSuperAdminAccount: Boolean = isSuperAdminEmail(email)
    ): Boolean {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val hasVerifiedFirebaseSession = isRobolectricRuntime() || (
            currentUser != null &&
                currentUser.isEmailVerified &&
                (currentUser.email ?: "").trim().equals(email?.trim().orEmpty(), ignoreCase = true)
            )
        if (!hasVerifiedFirebaseSession || !isAuthorizedAdminEmail(email)) {
            _signedInUserEmail.value = null
            _isSuperAdmin.value = false
            settingsManager.clearAdminActivationState()
            if (settingsManager.savedAccessRole == AppAccessRole.ADMINISTRATOR.name) {
                settingsManager.savedAccessRole = ""
            }
            _isAdminPasswordSaved.value = false
            _isAdminLoginSaved.value = false
            return false
        }
        val normalizedEmail = email?.trim()
        val effectiveSuperAdmin = isSuperAdminAccount || isSuperAdminEmail(normalizedEmail)
        _signedInUserEmail.value = normalizedEmail
        _isSuperAdmin.value = effectiveSuperAdmin
        settingsManager.isSavedSuperAdmin = effectiveSuperAdmin
        if (activationCode.isNotBlank()) {
            settingsManager.savedAdminActivationCode = activationCode
        }
        if (saveLogin) {
            settingsManager.isAdminPasswordVerified = true
            settingsManager.isAdminLoginSaved = true
            settingsManager.savedAccessRole = AppAccessRole.ADMINISTRATOR.name
            _isAdminPasswordSaved.value = true
            if (!normalizedEmail.isNullOrBlank() && passwordForSave != null) {
                settingsManager.saveAdminLoginCredentials(normalizedEmail, passwordForSave)
            }
        } else {
            settingsManager.isAdminPasswordVerified = false
            settingsManager.isAdminLoginSaved = false
            settingsManager.savedAccessRole = ""
            _isAdminPasswordSaved.value = false
            settingsManager.clearAdminLoginCredentials()
        }
        _isAdminLoginSaved.value = saveLogin
        _currentAccessRole.value = AppAccessRole.ADMINISTRATOR
        val linkedForAccount = settingsManager.getAdminLinkedPersonnelId(normalizedEmail)
        settingsManager.adminSettings.selectedUserPersonnelId = linkedForAccount
        _adminOwnPersonnelId.value = linkedForAccount
        reloadProfileSettings(SettingsProfile.ADMIN)
        triggerAutoPermanenceSync()
        refreshCloudSyncSessionForRole(AppAccessRole.ADMINISTRATOR, normalizedEmail)
        return true
    }

    fun switchAccessRole() {
        val wasUser = _currentAccessRole.value == AppAccessRole.USER
        val hadCloudWorkspaceBinding = settingsManager.userWorkspaceAdminUid.isNotBlank() ||
            runCatching { Firebase.auth.currentUser }.getOrNull() != null
        sessionAccessLoggedKey = null
        _signedInUserEmail.value = null
        _isSuperAdmin.value = false
        _adminOwnPersonnelId.value = 0L
        settingsManager.savedAccessRole = ""
        _currentAccessRole.value = AppAccessRole.UNSELECTED
        reloadProfileSettings(SettingsProfile.ADMIN)
        refreshCloudSyncSessionForRole(AppAccessRole.UNSELECTED, null)
        if (wasUser && hadCloudWorkspaceBinding) {
            pendingClearCacheJob?.cancel()
            pendingClearCacheJob = viewModelScope.launch(Dispatchers.IO) {
                repository.clearAllCachedOperationalData()
            }
        }
    }

    fun logoutAccessRole() {
        val wasUser = _currentAccessRole.value == AppAccessRole.USER
        val hadCloudWorkspaceBinding = settingsManager.userWorkspaceAdminUid.isNotBlank() ||
            runCatching { Firebase.auth.currentUser }.getOrNull() != null
        runCatching { Firebase.auth.signOut() }
        sessionAccessLoggedKey = null
        _signedInUserEmail.value = null
        _isSuperAdmin.value = false
        _adminOwnPersonnelId.value = 0L
        settingsManager.clearAdminActivationState()
        settingsManager.isUserLoginSaved = false
        settingsManager.savedAccessRole = ""
        settingsManager.clearUserWorkspaceBinding()
        settingsManager.userSettings.selectedUserPersonnelId = 0L
        _userWorkspaceAdminUid.value = ""
        _userActivationKeyCode.value = ""
        _isUserPersonaLocked.value = false
        _userActivationState.value = UserActivationUiState()
        _adminActivationState.value = AdminActivationUiState()
        _adminRevokedNoticeKey.value = null
        _selectedUserPersonnelId.value = 0L
        _cloudSelectionPersonnel.value = emptyList()
        _cloudSelectionError.value = null
        _claimedByOtherPersonnelIds.value = emptySet()
        pendingUserEmail = null
        pendingUserPassword = null
        pendingUserSaveLogin = false
        pendingLocalPersonaBindUntilMillis = 0L
        _isAdminPasswordSaved.value = false
        _isAdminLoginSaved.value = false
        _isUserLoginSaved.value = false
        _currentAccessRole.value = AppAccessRole.UNSELECTED
        reloadProfileSettings(SettingsProfile.ADMIN)
        refreshCloudSyncSessionForRole(AppAccessRole.UNSELECTED, null)
        if (wasUser && hadCloudWorkspaceBinding) {
            pendingClearCacheJob?.cancel()
            pendingClearCacheJob = viewModelScope.launch(Dispatchers.IO) {
                repository.clearAllCachedOperationalData()
            }
        }
    }

    fun setRobolectricTestRole(role: AppAccessRole) {
        if (!isRobolectricRuntime()) return
        _currentAccessRole.value = role
        if (role == AppAccessRole.ADMINISTRATOR) {
            val activeEmail = _signedInUserEmail.value
                ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
            val linkedId = settingsManager.getAdminLinkedPersonnelId(activeEmail)
            settingsManager.adminSettings.selectedUserPersonnelId = linkedId
            _adminOwnPersonnelId.value = linkedId
        } else {
            _adminOwnPersonnelId.value = 0L
        }
        reloadProfileSettings(
            if (role == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
        )
    }

    // Maximum Security: Block screenshots & screen recording (Isolated per role profile)
    private val _isNoScreenshotEnabled = MutableStateFlow(settingsManager.isNoScreenshotEnabled)
    val isNoScreenshotEnabled: StateFlow<Boolean> = _isNoScreenshotEnabled.asStateFlow()

    fun setNoScreenshotEnabled(enabled: Boolean) {
        _isNoScreenshotEnabled.value = enabled
        settingsManager.isNoScreenshotEnabled = enabled
        notifyLocalSettingsModified()
    }

    // Fit to Screen (hide top phone status bar while keeping element positions fixed)
    private val _isFitToScreenEnabled = MutableStateFlow(settingsManager.isFitToScreenEnabled)
    val isFitToScreenEnabled = _isFitToScreenEnabled.asStateFlow()

    fun setFitToScreenEnabled(enabled: Boolean) {
        _isFitToScreenEnabled.value = enabled
        settingsManager.isFitToScreenEnabled = enabled
        notifyLocalSettingsModified()
    }

    // Google Drive Sync state
    private val _isDriveSyncEnabled = MutableStateFlow(settingsManager.isGoogleDriveSyncEnabled)
    val isDriveSyncEnabled = _isDriveSyncEnabled.asStateFlow()
    private val _lastDriveBackupTime = MutableStateFlow(settingsManager.lastGoogleDriveBackupTime)
    val lastDriveBackupTime = _lastDriveBackupTime.asStateFlow()

    fun setDriveSyncEnabled(enabled: Boolean) {
        if (isReadOnlyUser) return
        _isDriveSyncEnabled.value = enabled
        settingsManager.isGoogleDriveSyncEnabled = enabled
        notifyLocalSettingsModified()
    }

    fun updateLastDriveBackup(time: Long = System.currentTimeMillis()) {
        if (isReadOnlyUser) return
        _lastDriveBackupTime.value = time
        settingsManager.lastGoogleDriveBackupTime = time
    }

    // Recent Searches state
    internal val _recentSearches = MutableStateFlow<List<String>>(settingsManager.recentSearches)
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            settingsManager.addRecentSearch(trimmed)
            _recentSearches.value = settingsManager.recentSearches
            notifyLocalSettingsModified()
        }
    }

    fun removeRecentSearch(query: String) {
        settingsManager.removeRecentSearch(query)
        _recentSearches.value = settingsManager.recentSearches
        notifyLocalSettingsModified()
    }

    fun clearRecentSearches() {
        settingsManager.clearRecentSearches()
        _recentSearches.value = emptyList()
        notifyLocalSettingsModified()
    }

    // Undo action state
    internal val _lastUndoAction = MutableStateFlow<UndoAction?>(null)
    val lastUndoAction: StateFlow<UndoAction?> = _lastUndoAction.asStateFlow()

    // In-App Update state (Strict in-app check, download & system install; no external redirects)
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

    private val _selectedAnalyticsYear = MutableStateFlow(settingsManager.selectedAnalyticsYear)
    val selectedAnalyticsYear = _selectedAnalyticsYear.asStateFlow()

    internal val _selectedPermanenceYearMonth = MutableStateFlow(
        PermanenceScheduler.defaultActiveYearMonth()
    )
    val selectedPermanenceYearMonth = _selectedPermanenceYearMonth.asStateFlow()

    internal val _permanenceCustomOrderIds = MutableStateFlow<List<Long>>(settingsManager.permanenceCustomOrderIds)
    val permanenceCustomOrderIds: StateFlow<List<Long>> = _permanenceCustomOrderIds.asStateFlow()

    internal val dayRefreshTrigger = MutableStateFlow(Personnel.toStartOfDay(System.currentTimeMillis()))
    val todayMillis: StateFlow<Long> = dayRefreshTrigger.asStateFlow()

    internal val permanenceSyncMutex = Mutex()
    internal var lastSyncedPermanenceInputSignature: String? = null
    internal var permanenceAutoSyncJob: Job? = null

    internal fun stopPermanenceAutoSyncForTest() {
        permanenceAutoSyncJob?.cancel()
        permanenceAutoSyncJob = null
    }

    private data class PermanenceReactiveSnapshot(
        val personnelList: List<Personnel>,
        val leavesList: List<LeaveRecord>,
        val orderIds: List<Long>,
        val todayStart: Long
    )

    fun setAnalyticsYear(year: Int) {
        _selectedAnalyticsYear.value = year
        settingsManager.selectedAnalyticsYear = year
        notifyLocalSettingsModified()
    }

    private fun buildSyncedSettingsSnapshot(): SyncedAppSettings {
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

    private suspend fun applySyncedSettingsFromCloud(s: SyncedAppSettings) {
        withContext(Dispatchers.Main.immediate) {
            val adminStore = settingsManager.adminSettings
            val safeThreshold = s.dutyThresholdDays.coerceIn(5, 365)
            adminStore.dutyThresholdDays = safeThreshold

            val engineId = s.selectedThemeEngineId.trim()
            val customLastId = s.lastCustomThemeEngineId.trim()
            if (customLastId.isNotBlank()) {
                adminStore.lastCustomThemeEngineId = customLastId
            }
            val preset = if (engineId.isNotBlank()) com.example.ui.theme.ThemeEngine.findById(engineId) else null
            if (preset != null) {
                adminStore.selectedThemeEngineId = preset.id
                val mode = if (preset.isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
                adminStore.themeMode = mode
            } else {
                adminStore.selectedThemeEngineId = ""
                adminStore.themeMode = AppThemeMode.fromCode(s.themeMode)
            }

            val lang = AppLanguage.fromCode(s.language)
            adminStore.language = lang.code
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
            adminStore.personnelViewMode = com.example.data.PersonnelViewMode.fromCode(s.personnelViewMode)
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

            // Only update active UI settings flows if currently on ADMIN profile (never touch USER profile!)
            if (currentAccessRole.value != AppAccessRole.USER &&
                settingsManager.activeProfile != SettingsProfile.USER
            ) {
                reloadProfileSettings(SettingsProfile.ADMIN)
            }
            com.example.worker.DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
        }
    }

    init {
        val db = AppDatabase.getDatabase(application)
        repository = PersonnelRepository(db.personnelDao(), db.leaveRecordDao(), db.permanenceDao())
        allPersonnel = combine(
            repository.allPersonnel,
            localPersonnelPinsFlow,
            currentAccessRole
        ) { list, pinMap, role ->
            val isUser = role == AppAccessRole.USER
            list.map { p ->
                val overrideTs = pinMap[p.id]
                val effectivePinned: Boolean
                val effectivePinnedAt: Long
                if (isUser) {
                    effectivePinned = (overrideTs ?: 0L) > 0L
                    effectivePinnedAt = if (effectivePinned) (overrideTs ?: 0L) else 0L
                } else {
                    if (overrideTs != null) {
                        effectivePinned = overrideTs > 0L
                        effectivePinnedAt = if (effectivePinned) overrideTs else 0L
                    } else {
                        effectivePinned = p.isPinned
                        effectivePinnedAt = if (p.isPinned) p.pinnedAtMillis else 0L
                    }
                }
                if (p.isPinned == effectivePinned && p.pinnedAtMillis == effectivePinnedAt) {
                    p
                } else {
                    p.copy(isPinned = effectivePinned, pinnedAtMillis = effectivePinnedAt)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        trashedPersonnel = repository.trashedPersonnel
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        trashedCount = repository.trashedCount
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        allLeaves = repository.allLeaves
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        personnelCount = repository.personnelCount
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        leavesCount = repository.leavesCount
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        allPermanenceAssignments = repository.allPermanenceAssignments
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val firestoreDb = runCatching {
            val dbId = application.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.onFailure { err ->
            if (BuildConfig.DEBUG) android.util.Log.w("PersonnelViewModel", "Firestore unavailable: ${err::class.java.simpleName}")
        }.getOrNull()

        cloudSyncManager = FirestoreCloudSyncManager(
            context = application,
            repository = repository,
            firestore = firestoreDb,
            scope = viewModelScope,
            readLocalSettings = ::buildSyncedSettingsSnapshot,
            applyRemoteSettings = ::applySyncedSettingsFromCloud,
            onLastBackupTimestampSynced = { syncedTs ->
                if (syncedTs > lastDriveBackupTime.value) {
                    _lastDriveBackupTime.value = syncedTs
                    settingsManager.lastGoogleDriveBackupTime = syncedTs
                }
            },
            onPolicyThresholdSynced = { syncedThreshold ->
                applyCloudPolicyThreshold(syncedThreshold)
            },
            onUserNotificationScheduleSynced = { syncedHour, syncedMinute ->
                applyCloudUserNotificationSchedule(syncedHour, syncedMinute)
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
        com.example.worker.DailyAlertScheduler.scheduleDailyCheck(application)

        if (currentAccessRole.value != AppAccessRole.UNSELECTED) {
            refreshCloudSyncSessionForRole(currentAccessRole.value, _signedInUserEmail.value)
        }

        viewModelScope.launch(Dispatchers.IO) {
            activateDueScheduledLeavesIfNeeded(dayRefreshTrigger.value)
        }

        permanenceAutoSyncJob = viewModelScope.launch(Dispatchers.IO) {
            combine(
                repository.allPersonnel,
                repository.allLeaves,
                permanenceCustomOrderIds,
                dayRefreshTrigger,
                cloudSyncManager.syncState
                    .map { it.phase == com.example.cloud.CloudSyncPhase.SYNCING }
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

    fun refreshDateSensitiveState(nowMillis: Long = System.currentTimeMillis()) {
        val todayStart = Personnel.toStartOfDay(nowMillis)
        val dayChanged = dayRefreshTrigger.value != todayStart
        if (dayChanged) {
            dayRefreshTrigger.value = todayStart
        }
        viewModelScope.launch(Dispatchers.IO) {
            activateDueScheduledLeavesIfNeeded(todayStart)
        }
        sealCompletedPastPermanenceMonths(todayStart)
    }

    val dutyReferenceMap: StateFlow<Map<Long, DutyReferenceInfo>> = combine(
        allPersonnel,
        allLeaves,
        dayRefreshTrigger
    ) { personnelList, leavesList, _ ->
        val now = System.currentTimeMillis()
        personnelList.associate { p ->
            p.id to p.computeDutyReferenceInfo(leavesList, now)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val lastShortLeaveMap: StateFlow<Map<Long, LastShortLeaveInfo>> = combine(
        allPersonnel,
        allLeaves,
        dayRefreshTrigger
    ) { personnelList, leavesList, dayStart ->
        buildMap {
            personnelList.forEach { p ->
                p.computeLastShortLeaveInfo(leavesList, dayStart)?.let { info ->
                    put(p.id, info)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val upcomingScheduledLeavesMap: StateFlow<Map<Long, List<LeaveRecord>>> = combine(
        allPersonnel,
        allLeaves,
        dayRefreshTrigger
    ) { personnelList, leavesList, _ ->
        val now = System.currentTimeMillis()
        buildMap {
            personnelList.forEach { p ->
                val upcoming = Personnel.findUpcomingScheduledLeaves(p, leavesList, now)
                if (upcoming.isNotEmpty()) {
                    put(p.id, upcoming)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val analyticsReport: StateFlow<LeaveAnalyticsReport> = combine(
        allPersonnel,
        allLeaves,
        selectedAnalyticsYear,
        dutyThresholdDays,
        dayRefreshTrigger
    ) { personnelList, leavesList, year, threshold, _ ->
        LeaveAnalyticsCalculator.computeReport(
            personnelList = personnelList,
            allLeaves = leavesList,
            selectedYear = year,
            dutyThresholdDays = threshold
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        LeaveAnalyticsCalculator.computeReport(
            personnelList = emptyList(),
            allLeaves = emptyList(),
            selectedYear = Calendar.getInstance().get(Calendar.YEAR),
            dutyThresholdDays = SettingsManager.DEFAULT_DUTY_THRESHOLD
        )
    )

    private data class FilterParams(
        val query: String,
        val rank: String,
        val status: String,
        val sort: SortOption,
        val threshold: Int,
        val lang: AppLanguage
    )

    private val filterParams = combine(
        searchQuery,
        selectedRank,
        selectedStatus,
        combine(sortOption, dutyThresholdDays, currentLanguage) { s, t, l -> Triple(s, t, l) }
    ) { query, rankFilter, statusFilter, (sort, threshold, lang) ->
        FilterParams(query, rankFilter, statusFilter, sort, threshold, lang)
    }

    val filteredPersonnel: StateFlow<List<Personnel>> = combine(
        allPersonnel,
        allLeaves,
        filterParams,
        dayRefreshTrigger
    ) { personnelList, leavesList, params, dayStart ->
        var list = personnelList

        // Search query
        val q = params.query.trim().lowercase(Locale.getDefault())
        if (q.isNotEmpty()) {
            list = list.filter {
                it.fullName.lowercase(Locale.getDefault()).contains(q) ||
                        it.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                        it.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                        it.rank.lowercase(Locale.getDefault()).contains(q) ||
                        formatRank(it.rank, params.lang).lowercase(Locale.getDefault()).contains(q) ||
                        it.wilaya.lowercase(Locale.getDefault()).contains(q) ||
                        formatWilaya(it.wilaya, params.lang, includeCode = true).lowercase(Locale.getDefault()).contains(q)
            }
        }

        // Rank filter
        if (params.rank != "ALL") {
            list = list.filter { it.rank == params.rank }
        }

        // Status filter
        if (params.status != "ALL") {
            if (params.status == "ELIGIBLE") {
                list = list.filter {
                    it.effectiveStatus(leavesList, dayStart) == LeaveStatus.ON_DUTY &&
                        it.isEligibleForLeave(params.threshold, leavesList, dayStart)
                }
            } else if (params.status == "SCHEDULED_FUTURE") {
                list = list.filter { p ->
                    p.status == LeaveStatus.UPCOMING ||
                        Personnel.findUpcomingScheduledLeaves(p, leavesList, dayStart).isNotEmpty()
                }
            } else {
                list = list.filter { it.effectiveStatus(leavesList, dayStart).name == params.status }
            }
        }

        // Sorting: Pinned personnel always rise to the top (most recently pinned first)
        sortPersonnelPinnedFirst(list, params.sort, params.lang)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<DashboardStats> = combine(
        allPersonnel,
        allLeaves,
        dutyThresholdDays,
        dayRefreshTrigger
    ) { list, leavesList, threshold, dayStart ->
        val total = list.size
        var atHome = 0
        var returningToday = 0
        var overdue = 0
        var onDuty = 0
        var upcoming = 0
        var eligible = 0
        var scheduledUpcoming = 0

        list.forEach { p ->
            val effective = p.effectiveStatus(leavesList, dayStart)
            if (p.status == LeaveStatus.UPCOMING ||
                Personnel.findUpcomingScheduledLeaves(p, leavesList, dayStart).isNotEmpty()
            ) {
                scheduledUpcoming++
            }
            when (effective) {
                LeaveStatus.AT_HOME -> atHome++
                LeaveStatus.RETURNING_TODAY -> returningToday++
                LeaveStatus.OVERDUE -> overdue++
                LeaveStatus.ON_DUTY -> {
                    onDuty++
                    if (p.isEligibleForLeave(threshold, leavesList, dayStart)) {
                        eligible++
                    }
                }
                LeaveStatus.UPCOMING -> upcoming++
            }
        }

        DashboardStats(
            total = total,
            atHome = atHome,
            returningToday = returningToday,
            overdue = overdue,
            onDuty = onDuty,
            upcoming = upcoming,
            eligible = eligible,
            scheduledUpcoming = scheduledUpcoming
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val uniqueRanks: StateFlow<List<String>> = allPersonnel.map { list ->
        list.map { it.rank }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleTheme() {
        val currentlyDark = when (currentThemeMode.value) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.AUTO -> isDarkMode.value
        }
        val nextMode = if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK
        setThemeMode(nextMode)
    }

    /**
     * Cycles the top-bar theme button across 3 distinct modes without overlap:
     * Light Mode -> Dark Mode (default Obsidian Liquid Glass) -> Last Activated Custom Theme -> Light Mode.
     * Auto Mode returns cleanly to Light Mode.
     */
    fun cycleTopBarThemeMode() {
        val currentPresetId = selectedThemeEngineId.value
        when {
            currentPresetId.isNotBlank() -> {
                setThemeMode(AppThemeMode.LIGHT)
            }
            currentThemeMode.value == AppThemeMode.AUTO -> {
                setThemeMode(AppThemeMode.LIGHT)
            }
            currentThemeMode.value == AppThemeMode.LIGHT -> {
                setThemeMode(AppThemeMode.DARK)
            }
            else -> {
                val targetId = lastCustomThemeEngineId.value
                    .takeIf { it.isNotBlank() && com.example.ui.theme.ThemeEngine.findById(it) != null }
                    ?: "aurora_borealis_glass"
                setThemeEngine(targetId)
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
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

    fun setThemeEngine(presetId: String) {
        val preset = com.example.ui.theme.ThemeEngine.findById(presetId)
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

    fun setLanguage(lang: AppLanguage) {
        _currentLanguage.value = lang
        settingsManager.language = lang.code
        notifyLocalSettingsModified()
    }

    fun checkUpcomingNotifications(): Int {
        val role = currentAccessRole.value
        val activeList = allPersonnel.value
        if (role == AppAccessRole.USER) {
            // USER role receives mandatory scheduled alerts only at the Admin-configured evening hour (default 20:00)
            // and never on app entry, resume, or persona switch.
            val targetId = _selectedUserPersonnelId.value
            if (targetId > 0L) {
                LeaveNotificationHelper.cancelNotificationsExceptPersonnel(
                    context = getApplication(),
                    keepPersonnelId = targetId,
                    allKnownPersonnelIds = activeList.map { it.id }
                )
            }
            com.example.worker.DailyAlertScheduler.scheduleDailyCheck(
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

    fun markNotificationViewed(notification: AppNotification) {
        val key = notification.occurrenceKey.ifBlank { notification.id }
        markNotificationKeyViewed(key)
    }

    fun markNotificationKeyViewed(key: String) {
        if (key.isBlank()) return
        val profile = if (_currentAccessRole.value == AppAccessRole.USER) {
            SettingsProfile.USER
        } else {
            SettingsProfile.ADMIN
        }
        settingsManager.storeFor(profile).markNotificationViewed(key)
    }

    fun setFullAppGlassEnabled(enabled: Boolean) {
        updateLiquidGlassOptics { it.copy(isFullAppGlassEnabled = enabled) }
    }

    fun updateLiquidGlassOptics(transform: (LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig) {
        val updated = transform(liquidGlassOptics.value).clamped()
        _liquidGlassOptics.value = updated
        settingsManager.liquidGlassOpticsConfig = updated
        notifyLocalSettingsModified()
    }

    fun resetLiquidGlassOptics() {
        val currentEnabled = liquidGlassOptics.value.isFullAppGlassEnabled
        val defaults = LiquidGlassOpticsConfig.Default.copy(isFullAppGlassEnabled = currentEnabled)
        _liquidGlassOptics.value = defaults
        settingsManager.liquidGlassOpticsConfig = defaults
        notifyLocalSettingsModified()
    }

    fun recordUserAccessSessionIfNeeded() {
        if (currentAccessRole.value != AppAccessRole.USER) return
        val pid = _selectedUserPersonnelId.value
        if (pid <= 0L) return
        val sessionKey = "USER:$pid"
        if (sessionAccessLoggedKey == sessionKey) return
        sessionAccessLoggedKey = sessionKey
        recordUserAccessEvent(eventType = "APP_LOGIN", personnelId = pid)
    }

    internal fun recordUserAccessEvent(eventType: String, personnelId: Long) {
        if (!::cloudSyncManager.isInitialized) return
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

    fun refreshUserAccessLogs() {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncManager.refreshUserAccessLogs()
        }
    }

    fun clearUserAccessLogs() {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncManager.clearAllUserAccessLogs()
        }
    }

    internal val _pinnedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.pinnedNotificationIds)
    val pinnedNotificationIds: StateFlow<Set<String>> = _pinnedNotificationIds.asStateFlow()
    internal val _dismissedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.dismissedNotificationIds)
    val dismissedNotificationIds: StateFlow<Set<String>> = _dismissedNotificationIds.asStateFlow()

    val selectedUserPersonnel: StateFlow<Personnel?> = combine(
        allPersonnel,
        selectedUserPersonnelId
    ) { list, id ->
        if (id > 0L) list.firstOrNull { it.id == id } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val adminOwnPersonnel: StateFlow<Personnel?> = combine(
        allPersonnel,
        adminOwnPersonnelId
    ) { list, id ->
        if (id > 0L) list.firstOrNull { it.id == id && !it.isDeleted } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val notifications: StateFlow<List<AppNotification>> = combine(
        allPersonnel,
        allLeaves,
        allPermanenceAssignments,
        combine(pinnedNotificationIds, dismissedNotificationIds, currentAccessRole, selectedUserPersonnelId) { pinned, dismissed, role, userPid ->
            Tuple4NotifScope(pinned, dismissed, role, userPid)
        },
        combine(dutyThresholdDays, currentLanguage, dayRefreshTrigger) { t, l, _ -> t to l }
    ) { list, leavesList, permAssignments, scope, (threshold, lang) ->
        NotificationCenterBuilder.buildNotifications(
            allPersonnel = list,
            allLeaves = leavesList,
            permanenceAssignments = permAssignments,
            pinnedIds = scope.pinned,
            dismissedIds = scope.dismissed,
            role = scope.role,
            selectedUserPersonnelId = scope.selectedUserPid,
            dutyThresholdDays = threshold,
            lang = lang
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun togglePinNotification(id: String) {
        val current = settingsManager.pinnedNotificationIds.toMutableSet()
        if (current.contains(id)) {
            current.remove(id)
        } else {
            current.add(id)
        }
        settingsManager.pinnedNotificationIds = current
        _pinnedNotificationIds.value = current
        notifyLocalSettingsModified()
    }

    fun dismissNotification(id: String) {
        notifications.value.firstOrNull { it.id == id }?.let { markNotificationViewed(it) }
        val dismissed = settingsManager.dismissedNotificationIds.toMutableSet()
        dismissed.add(id)
        settingsManager.dismissedNotificationIds = dismissed
        _dismissedNotificationIds.value = dismissed

        val pinned = settingsManager.pinnedNotificationIds.toMutableSet()
        if (pinned.contains(id)) {
            pinned.remove(id)
            settingsManager.pinnedNotificationIds = pinned
            _pinnedNotificationIds.value = pinned
        }
        notifyLocalSettingsModified()
    }

    fun clearAllNotifications() {
        val currentNotifs = notifications.value
        val occurrenceKeys = currentNotifs.map { it.occurrenceKey.ifBlank { it.id } }
        val profile = if (_currentAccessRole.value == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
        settingsManager.storeFor(profile).markNotificationsViewed(occurrenceKeys)

        val allIds = currentNotifs.map { it.id }.toSet()
        val dismissed = settingsManager.dismissedNotificationIds.toMutableSet()
        dismissed.addAll(allIds)
        settingsManager.dismissedNotificationIds = dismissed
        _dismissedNotificationIds.value = dismissed

        val pinned = settingsManager.pinnedNotificationIds.toMutableSet()
        pinned.removeAll(allIds)
        settingsManager.pinnedNotificationIds = pinned
        _pinnedNotificationIds.value = pinned
        notifyLocalSettingsModified()
    }

    fun restoreDismissedNotifications() {
        settingsManager.dismissedNotificationIds = emptySet()
        _dismissedNotificationIds.value = emptySet()
        notifyLocalSettingsModified()
    }

    private suspend fun applyCloudPolicyThreshold(days: Int) {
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

    private suspend fun applyCloudUserNotificationSchedule(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        withContext(Dispatchers.Main.immediate) {
            settingsManager.adminSettings.userNotificationHour = safeHour
            settingsManager.adminSettings.userNotificationMinute = safeMinute
            settingsManager.userSettings.userNotificationHour = safeHour
            settingsManager.userSettings.userNotificationMinute = safeMinute
            _userNotificationHour.value = safeHour
            _userNotificationMinute.value = safeMinute
            com.example.worker.DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
        }
    }

    fun setUserNotificationSchedule(hour: Int, minute: Int) {
        if (isReadOnlyUser) return
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        settingsManager.adminSettings.userNotificationHour = safeHour
        settingsManager.adminSettings.userNotificationMinute = safeMinute
        settingsManager.userSettings.userNotificationHour = safeHour
        settingsManager.userSettings.userNotificationMinute = safeMinute
        _userNotificationHour.value = safeHour
        _userNotificationMinute.value = safeMinute
        com.example.worker.DailyAlertScheduler.scheduleDailyCheck(getApplication(), safeHour, safeMinute)
        notifyLocalSettingsModified()
    }

    fun setDutyThreshold(days: Int) {
        if (isReadOnlyUser) return
        val safeDays = days.coerceIn(5, 365)
        _dutyThresholdDays.value = safeDays
        settingsManager.dutyThresholdDays = safeDays
        notifyLocalSettingsModified()
    }

    fun setBiometricLock(enabled: Boolean) {
        settingsManager.isBiometricEnabled = enabled
        _isBiometricEnabled.value = enabled
        if (!enabled) {
            _isLocked.value = false
        }
        notifyLocalSettingsModified()
    }

    fun unlockWithBiometric(): Boolean {
        _isLocked.value = false
        return true
    }

    fun lockApp() {
        if (isBiometricEnabled.value) {
            _isLocked.value = true
        }
    }

    fun undo() {
        if (isReadOnlyUser) return
        val action = lastUndoAction.value ?: return
        viewModelScope.launch {
            when (action) {
                is UndoAction.Deleted -> {
                    cloudSyncManager.clearPendingPersonnelDeletion(action.personnel.id)
                    val existing = repository.getPersonnelById(action.personnel.id)
                    if (existing != null) {
                        repository.restoreFromTrash(action.personnel.id)
                    } else {
                        repository.insert(action.personnel.copy(isDeleted = false, deletedAtMillis = 0L))
                    }
                }
                is UndoAction.Updated -> {
                    repository.update(action.previous)
                }
                is UndoAction.Added -> {
                    val p = repository.getPersonnelById(action.id)
                    if (p != null) {
                        cloudSyncManager.markPersonnelDeletedLocally(p.id)
                        repository.delete(p)
                    }
                }
                is UndoAction.ReturnedToDuty -> {
                    repository.update(action.previous)
                }
                is UndoAction.ExtendedLeave -> {
                    if (action.previousPersonnel != null) {
                        repository.update(action.previousPersonnel)
                    }
                    if (action.previousLeave != null) {
                        repository.updateLeave(action.previousLeave)
                    }
                }
                is UndoAction.DeletedLeave -> {
                    cloudSyncManager.clearPendingLeaveDeletion(action.leave.id)
                    repository.insertLeave(action.leave)
                    if (action.previousPersonnel != null) {
                        repository.update(action.previousPersonnel)
                    }
                }
                is UndoAction.ConfirmedScheduledLeave -> {
                    if (action.previousPersonnel != null) {
                        repository.update(action.previousPersonnel)
                    }
                    repository.updateLeave(action.previousLeave)
                }
                is UndoAction.Imported -> {
                    val todayStart = dayRefreshTrigger.value
                    withContext(Dispatchers.IO) {
                        permanenceSyncMutex.withLock {
                            val currentPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
                            val currentPermanenceKeys = repository.getAllPermanenceOnce()
                                .map { FirestoreSyncMapper.permanenceDocId(it) }
                            val restoredPersonnelIds = action.previousList.map { it.id }.toSet()
                            val restoredPermanenceKeys = action.previousPermanence
                                .map { FirestoreSyncMapper.permanenceDocId(it) }
                                .toSet()
                            cloudSyncManager.markPersonnelDeletedLocally(currentPersonnelIds.filter { it !in restoredPersonnelIds })
                            cloudSyncManager.clearPendingPersonnelDeletions(restoredPersonnelIds)
                            cloudSyncManager.markPermanenceDeletedLocally(currentPermanenceKeys.filter { it !in restoredPermanenceKeys })
                            cloudSyncManager.clearPendingPermanenceDeletions(restoredPermanenceKeys)
                            repository.restorePersonnelAndPermanenceSnapshot(
                                personnelList = action.previousList,
                                permanenceList = action.previousPermanence
                            )
                            val activeRestored = action.previousList.filter { !it.isDeleted }
                            val restoredLeaves = repository.getAllLeavesOnce()
                            if (action.previousPermanence.isNotEmpty()) {
                                lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                                    personnelSnapshot = activeRestored,
                                    leavesSnapshot = restoredLeaves,
                                    orderSnapshot = action.previousCustomOrderIds,
                                    todayStart = todayStart
                                )
                            } else {
                                lastSyncedPermanenceInputSignature = null
                            }
                        }
                    }
                    settingsManager.permanenceCustomOrderIds = action.previousCustomOrderIds
                    _permanenceCustomOrderIds.value = action.previousCustomOrderIds
                }
            }
            _lastUndoAction.value = null
            notifyLocalDataModified()
        }
    }

    fun savePersonnel(
        id: Long = 0,
        fullName: String,
        fullNameLatin: String = "",
        rank: String,
        registrationNumber: String,
        startDateMillis: Long,
        returnDateMillis: Long,
        isReturnedToDuty: Boolean,
        leaveType: String,
        wilaya: String,
        notes: String
    ) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val previous = if (id != 0L) repository.getPersonnelById(id) else null
            if (previous != null) {
                _lastUndoAction.value = UndoAction.Updated(previous)
            }

            val preservedAddedAt = previous?.addedAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
            val entity = Personnel(
                id = id,
                fullName = fullName,
                fullNameLatin = fullNameLatin,
                rank = normalizeRank(rank),
                registrationNumber = registrationNumber,
                startDateMillis = startDateMillis,
                returnDateMillis = returnDateMillis,
                isReturnedToDuty = isReturnedToDuty,
                leaveType = leaveType,
                wilaya = normalizeWilaya(wilaya),
                notes = notes,
                addedAtMillis = preservedAddedAt,
                isPinned = previous?.isPinned ?: false,
                pinnedAtMillis = previous?.pinnedAtMillis ?: 0L,
                isDeleted = previous?.isDeleted ?: false,
                deletedAtMillis = previous?.deletedAtMillis ?: 0L
            )
            val hasValidLeaveDates = entity.startDateMillis > 0L && entity.returnDateMillis > 0L
            if (id == 0L) {
                val newId = repository.insert(entity)
                val insertedEntity = entity.copy(id = newId)
                _lastUndoAction.value = UndoAction.Added(newId)
                if (hasValidLeaveDates) {
                    if (!insertedEntity.isReturnedToDuty) {
                        autoRecordLeaveIfNeeded(insertedEntity)
                    } else {
                        markLeaveRecordCompleted(insertedEntity)
                    }
                    LeaveNotificationHelper.notifyLeaveApproved(
                        getApplication(),
                        insertedEntity,
                        currentLanguage.value.code
                    )
                }
            } else {
                repository.update(entity)
                syncLeaveRecordForEditedPersonnel(previous, entity)
                if (hasValidLeaveDates) {
                    LeaveNotificationHelper.notifyLeaveApproved(
                        getApplication(),
                        entity,
                        currentLanguage.value.code
                    )
                }
            }
            notifyLocalDataModified()
        }
    }

    fun confirmReturnToDuty(id: Long) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val previous = repository.getPersonnelById(id)
            if (previous != null) {
                _lastUndoAction.value = UndoAction.ReturnedToDuty(previous)
            }
            repository.confirmReturnToDuty(id)
            if (previous != null) {
                markLeaveRecordCompleted(previous.copy(isReturnedToDuty = true))
            }
            notifyLocalDataModified()
        }
    }

    fun grantNewLeaveWithType(
        personnelId: Long,
        leaveType: String,
        startDateMillis: Long,
        returnDateMillis: Long
    ) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val previous = repository.getPersonnelById(personnelId) ?: return@launch
            val normalizedStart = Personnel.toStartOfDay(startDateMillis)
            val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(returnDateMillis))
            val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
            val isFutureScheduled = normalizedStart > todayStart
            val lang = currentLanguage.value

            if (com.example.data.isShortLeaveType(leaveType)) {
                val isCompleted = normalizedReturn < todayStart
                val preview = previous.copy(
                    leaveType = leaveType,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    isReturnedToDuty = isCompleted
                )
                val completedLabel = when (lang) {
                    AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
                    AppLanguage.FRENCH -> "Terminé (Repris le service)"
                    AppLanguage.ENGLISH -> "Completed (Returned to duty)"
                    AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
                }
                val statusLabel = when {
                    isCompleted -> completedLabel
                    isFutureScheduled -> AppStrings.get("badge_upcoming", lang)
                    else -> preview.status.getCompactBadgeLabel(lang)
                }
                val record = LeaveRecord(
                    personnelId = previous.id,
                    personnelName = previous.fullName.ifBlank { previous.fullNameLatin },
                    personnelNameLatin = previous.fullNameLatin,
                    rank = previous.rank,
                    registrationNumber = previous.registrationNumber,
                    leaveType = leaveType,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                    statusText = statusLabel,
                    destinationWilaya = previous.wilaya,
                    notes = previous.notes
                )
                repository.insertLeave(record)
                notifyLocalDataModified()
                return@launch
            }

            if (isFutureScheduled) {
                // Future scheduled leave: store LeaveRecord cleanly while preserving the member's
                // active duty / ongoing leave state until the scheduled departure date arrives.
                val scheduledRecord = LeaveRecord(
                    personnelId = previous.id,
                    personnelName = previous.fullName.ifBlank { previous.fullNameLatin },
                    personnelNameLatin = previous.fullNameLatin,
                    rank = previous.rank,
                    registrationNumber = previous.registrationNumber,
                    leaveType = leaveType,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                    statusText = AppStrings.get("badge_upcoming", lang),
                    destinationWilaya = previous.wilaya,
                    notes = previous.notes
                )
                repository.insertLeave(scheduledRecord)
                notifyLocalDataModified()
                return@launch
            }

            _lastUndoAction.value = UndoAction.Updated(previous)
            val updated = previous.copy(
                leaveType = leaveType,
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                isReturnedToDuty = false
            )
            repository.update(updated)

            val record = LeaveRecord(
                personnelId = updated.id,
                personnelName = updated.fullName.ifBlank { updated.fullNameLatin },
                personnelNameLatin = updated.fullNameLatin,
                rank = updated.rank,
                registrationNumber = updated.registrationNumber,
                leaveType = leaveType,
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                durationDays = updated.totalLeaveDays,
                statusText = updated.status.getCompactBadgeLabel(lang),
                destinationWilaya = updated.wilaya,
                notes = updated.notes
            )
            repository.insertLeave(record)
            notifyLocalDataModified()

            LeaveNotificationHelper.notifyLeaveApproved(
                getApplication(),
                updated,
                lang.code
            )
        }
    }

    private suspend fun activateDueScheduledLeavesIfNeeded(todayMillisSnapshot: Long) {
        if (isReadOnlyUser || _currentAccessRole.value == AppAccessRole.USER) return
        val anyActivated = repository.activateDueScheduledLeaves(
            lang = currentLanguage.value,
            todayMillisSnapshot = todayMillisSnapshot
        )
        if (anyActivated) {
            notifyLocalDataModified()
        }
    }

    /**
     * Marks a scheduled future leave as confirmed right now and starts the official leave
     * countdown immediately while preserving the originally scheduled duration.
     */
    fun confirmScheduledLeaveAndStartOfficialCount(record: LeaveRecord) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val targetPerson = (if (record.personnelId > 0L) {
                repository.getPersonnelById(record.personnelId)
            } else null) ?: if (record.registrationNumber.isNotBlank()) {
                repository.allPersonnel.first().firstOrNull {
                    !it.isDeleted && it.registrationNumber.trim().equals(record.registrationNumber.trim(), ignoreCase = true)
                }
            } else {
                null
            } ?: return@launch

            val lang = currentLanguage.value
            val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
            val origStart = Personnel.toStartOfDay(record.startDateMillis)
            val origReturn = maxOf(origStart, Personnel.toStartOfDay(record.returnDateMillis))
            val spanDays = Personnel.signedDaysBetween(origStart, origReturn).coerceAtLeast(0L)
            val officialStart = if (origStart > todayStart) todayStart else origStart
            val officialReturn = if (origStart > todayStart) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = officialStart
                    add(Calendar.DAY_OF_YEAR, spanDays.toInt())
                }
                Personnel.toStartOfDay(cal.timeInMillis)
            } else {
                origReturn
            }
            val officialDuration = Personnel.inclusiveLeaveDays(officialStart, officialReturn)

            if (com.example.data.isShortLeaveType(record.leaveType)) {
                _lastUndoAction.value = UndoAction.ConfirmedScheduledLeave(
                    previousPersonnel = null,
                    previousLeave = record
                )
                val preview = targetPerson.copy(
                    leaveType = record.leaveType,
                    startDateMillis = officialStart,
                    returnDateMillis = officialReturn,
                    isReturnedToDuty = false
                )
                val updatedRecord = record.copy(
                    personnelId = targetPerson.id,
                    personnelName = targetPerson.fullName.ifBlank { targetPerson.fullNameLatin },
                    personnelNameLatin = targetPerson.fullNameLatin,
                    rank = targetPerson.rank,
                    registrationNumber = targetPerson.registrationNumber,
                    startDateMillis = officialStart,
                    returnDateMillis = officialReturn,
                    durationDays = officialDuration,
                    statusText = preview.status.getCompactBadgeLabel(lang),
                    destinationWilaya = targetPerson.wilaya
                )
                repository.updateLeave(updatedRecord)
                notifyLocalDataModified()
                return@launch
            }

            _lastUndoAction.value = UndoAction.ConfirmedScheduledLeave(
                previousPersonnel = targetPerson,
                previousLeave = record
            )
            val updatedPerson = targetPerson.copy(
                leaveType = record.leaveType,
                startDateMillis = officialStart,
                returnDateMillis = officialReturn,
                isReturnedToDuty = false
            )
            repository.update(updatedPerson)

            val updatedRecord = record.copy(
                personnelId = updatedPerson.id,
                personnelName = updatedPerson.fullName.ifBlank { updatedPerson.fullNameLatin },
                personnelNameLatin = updatedPerson.fullNameLatin,
                rank = updatedPerson.rank,
                registrationNumber = updatedPerson.registrationNumber,
                startDateMillis = officialStart,
                returnDateMillis = officialReturn,
                durationDays = officialDuration,
                statusText = updatedPerson.status.getCompactBadgeLabel(lang),
                destinationWilaya = updatedPerson.wilaya
            )
            repository.updateLeave(updatedRecord)
            notifyLocalDataModified()

            LeaveNotificationHelper.notifyLeaveApproved(
                getApplication(),
                updatedPerson,
                lang.code
            )
        }
    }

    fun extendPersonnelLeave(
        personnelId: Long,
        newReturnDateMillis: Long,
        reasonNote: String = ""
    ) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val previous = repository.getPersonnelById(personnelId) ?: return@launch
            val lang = currentLanguage.value
            val normalizedStart = if (previous.startDateMillis > 0L) {
                Personnel.toStartOfDay(previous.startDateMillis)
            } else {
                Personnel.toStartOfDay(System.currentTimeMillis())
            }
            val currentReturn = if (previous.returnDateMillis > 0L) {
                Personnel.toStartOfDay(previous.returnDateMillis)
            } else {
                normalizedStart
            }
            val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(newReturnDateMillis))
            val addedDays = Personnel.signedDaysBetween(currentReturn, normalizedReturn).coerceAtLeast(0L)
            val updatedNotes = formatExtendedNotes(previous.notes, reasonNote, addedDays, lang)

            val matchingLeave = if (previous.startDateMillis > 0L && previous.returnDateMillis > 0L) {
                repository.findMatchingLeave(
                    previous.id,
                    previous.registrationNumber,
                    previous.startDateMillis,
                    previous.returnDateMillis
                )
            } else null

            _lastUndoAction.value = UndoAction.ExtendedLeave(
                previousPersonnel = previous,
                previousLeave = matchingLeave
            )

            val updatedPersonnel = previous.copy(
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                isReturnedToDuty = false,
                notes = updatedNotes
            )
            repository.update(updatedPersonnel)

            if (matchingLeave != null) {
                repository.updateLeave(
                    matchingLeave.copy(
                        personnelId = updatedPersonnel.id,
                        personnelName = updatedPersonnel.fullName.ifBlank { updatedPersonnel.fullNameLatin },
                        personnelNameLatin = updatedPersonnel.fullNameLatin,
                        rank = updatedPersonnel.rank,
                        registrationNumber = updatedPersonnel.registrationNumber,
                        startDateMillis = normalizedStart,
                        returnDateMillis = normalizedReturn,
                        durationDays = updatedPersonnel.totalLeaveDays,
                        statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                        destinationWilaya = updatedPersonnel.wilaya,
                        notes = updatedNotes
                    )
                )
            } else {
                repository.insertLeave(
                    LeaveRecord(
                        personnelId = updatedPersonnel.id,
                        personnelName = updatedPersonnel.fullName.ifBlank { updatedPersonnel.fullNameLatin },
                        personnelNameLatin = updatedPersonnel.fullNameLatin,
                        rank = updatedPersonnel.rank,
                        registrationNumber = updatedPersonnel.registrationNumber,
                        leaveType = updatedPersonnel.leaveType,
                        startDateMillis = normalizedStart,
                        returnDateMillis = normalizedReturn,
                        durationDays = updatedPersonnel.totalLeaveDays,
                        statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                        destinationWilaya = updatedPersonnel.wilaya,
                        notes = updatedNotes
                    )
                )
            }

            notifyLocalDataModified()

            LeaveNotificationHelper.notifyLeaveApproved(
                getApplication(),
                updatedPersonnel,
                lang.code
            )
        }
    }

    fun extendLeaveRecord(
        record: LeaveRecord,
        newReturnDateMillis: Long,
        reasonNote: String = ""
    ) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val lang = currentLanguage.value
            val normalizedStart = Personnel.toStartOfDay(record.startDateMillis)
            val currentReturn = Personnel.toStartOfDay(record.returnDateMillis)
            val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(newReturnDateMillis))
            val addedDays = Personnel.signedDaysBetween(currentReturn, normalizedReturn).coerceAtLeast(0L)
            val updatedNotes = formatExtendedNotes(record.notes, reasonNote, addedDays, lang)

            val linkedPersonnel = if (record.personnelId > 0L) {
                repository.getPersonnelById(record.personnelId)
            } else null

            if (linkedPersonnel != null &&
                !com.example.data.isShortLeaveType(record.leaveType) &&
                Personnel.toStartOfDay(linkedPersonnel.startDateMillis) == normalizedStart &&
                Personnel.toStartOfDay(linkedPersonnel.returnDateMillis) == currentReturn
            ) {
                val updatedPersonnel = linkedPersonnel.copy(
                    returnDateMillis = normalizedReturn,
                    isReturnedToDuty = false,
                    notes = updatedNotes
                )
                _lastUndoAction.value = UndoAction.ExtendedLeave(
                    previousPersonnel = linkedPersonnel,
                    previousLeave = record
                )
                repository.update(updatedPersonnel)
                repository.updateLeave(
                    record.copy(
                        returnDateMillis = normalizedReturn,
                        durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                        statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                        notes = updatedNotes
                    )
                )
                LeaveNotificationHelper.notifyLeaveApproved(
                    getApplication(),
                    updatedPersonnel,
                    lang.code
                )
            } else {
                val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
                val isCompletedShort = com.example.data.isShortLeaveType(record.leaveType) && normalizedReturn < todayStart
                val completedLabel = when (lang) {
                    AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
                    AppLanguage.FRENCH -> "Terminé (Repris le service)"
                    AppLanguage.ENGLISH -> "Completed (Returned to duty)"
                    AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
                }
                val previewStatus = if (isCompletedShort) {
                    completedLabel
                } else {
                    Personnel(
                        fullName = record.personnelName,
                        fullNameLatin = record.personnelNameLatin,
                        rank = record.rank,
                        registrationNumber = record.registrationNumber,
                        leaveType = record.leaveType,
                        startDateMillis = normalizedStart,
                        returnDateMillis = normalizedReturn,
                        isReturnedToDuty = false
                    ).status.getCompactBadgeLabel(lang)
                }

                _lastUndoAction.value = UndoAction.ExtendedLeave(
                    previousPersonnel = null,
                    previousLeave = record
                )
                repository.updateLeave(
                    record.copy(
                        returnDateMillis = normalizedReturn,
                        durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                        statusText = previewStatus,
                        notes = updatedNotes
                    )
                )
            }
            notifyLocalDataModified()
        }
    }

    private fun formatExtendedNotes(
        existingNotes: String,
        reasonNote: String,
        addedDays: Long,
        lang: AppLanguage
    ): String {
        val cleanReason = reasonNote.trim()
        if (cleanReason.isBlank()) return existingNotes
        val extPrefix = when (lang) {
            AppLanguage.TAMAZIGHT -> "Asiɣzef +$addedDays u"
            AppLanguage.FRENCH -> "Prolong. +$addedDays j"
            AppLanguage.ENGLISH -> "Ext. +$addedDays d"
            AppLanguage.ARABIC -> "تمديد +$addedDays يوم"
        }
        val tagText = "$extPrefix: $cleanReason"
        return if (existingNotes.isBlank()) tagText else "$existingNotes • $tagText"
    }

    fun deleteLeaveRecord(leave: LeaveRecord) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val allBefore = repository.getAllPersonnelIncludingDeletedOnce()
            val linkedPersonnel = allBefore.firstOrNull { p ->
                (leave.personnelId > 0L && p.id == leave.personnelId) ||
                    (leave.registrationNumber.isNotBlank() &&
                        p.registrationNumber.trim().equals(leave.registrationNumber.trim(), ignoreCase = true))
            }

            repository.deleteLeaveById(leave.id)
            cloudSyncManager.markLeaveDeletedLocally(leave.id)

            var previousPersonnelSnapshot: Personnel? = null
            if (linkedPersonnel != null &&
                !com.example.data.isShortLeaveType(leave.leaveType) &&
                linkedPersonnel.startDateMillis > 0L &&
                linkedPersonnel.returnDateMillis > 0L &&
                Personnel.toStartOfDay(linkedPersonnel.startDateMillis) == Personnel.toStartOfDay(leave.startDateMillis) &&
                Personnel.toStartOfDay(linkedPersonnel.returnDateMillis) == Personnel.toStartOfDay(leave.returnDateMillis)
            ) {
                previousPersonnelSnapshot = linkedPersonnel
                val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
                val remainingLeaves = repository.getAllLeavesOnce()
                val nextLatest = Personnel.findLeavesForPersonnel(linkedPersonnel, remainingLeaves)
                    .filterNot { com.example.data.isShortLeaveType(it.leaveType) }
                    .filter { Personnel.toStartOfDay(it.startDateMillis) <= todayStart }
                    .maxWithOrNull(
                        compareBy<LeaveRecord> { it.returnDateMillis }.thenBy { it.createdAtMillis }
                    )
                val updatedPersonnel = if (nextLatest != null) {
                    linkedPersonnel.copy(
                        leaveType = nextLatest.leaveType,
                        startDateMillis = nextLatest.startDateMillis,
                        returnDateMillis = nextLatest.returnDateMillis,
                        isReturnedToDuty = Personnel.toStartOfDay(nextLatest.returnDateMillis) <= todayStart
                    )
                } else {
                    linkedPersonnel.copy(
                        startDateMillis = 0L,
                        returnDateMillis = 0L,
                        isReturnedToDuty = true
                    )
                }
                repository.update(updatedPersonnel)
            }

            _lastUndoAction.value = UndoAction.DeletedLeave(
                leave = leave,
                previousPersonnel = previousPersonnelSnapshot
            )
            notifyLocalDataModified()
        }
    }

    fun deletePersonnel(personnel: Personnel) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            _lastUndoAction.value = UndoAction.Deleted(personnel)
            repository.moveToTrash(personnel.id, now)
            notifyLocalDataModified()
        }
    }

    fun restorePersonnelFromTrash(personnel: Personnel) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            repository.restoreFromTrash(personnel.id)
            notifyLocalDataModified()
        }
    }

    fun restoreAllFromTrash() {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            repository.restoreAllFromTrash()
            notifyLocalDataModified()
        }
    }

    fun deletePersonnelPermanently(personnel: Personnel) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            cloudSyncManager.markPersonnelDeletedLocally(personnel.id)
            repository.delete(personnel)
            notifyLocalDataModified()
        }
    }

    fun emptyTrash() {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            val trashedIds = repository.getAllPersonnelIncludingDeletedOnce()
                .filter { it.isDeleted }
                .map { it.id }
            cloudSyncManager.markPersonnelDeletedLocally(trashedIds)
            repository.emptyTrash()
            notifyLocalDataModified()
        }
    }

    private data class Tuple4NotifScope(
        val pinned: Set<String>,
        val dismissed: Set<String>,
        val role: AppAccessRole,
        val selectedUserPid: Long
    )

    fun togglePinPersonnel(personnel: Personnel) {
        if (personnel.id <= 0L) return
        val isUser = isReadOnlyUser || settingsManager.activeProfile == SettingsProfile.USER
        val currentPinned = allPersonnel.value.firstOrNull { it.id == personnel.id }?.isPinned
            ?: if (isUser) {
                (settingsManager.userSettings.pinnedPersonnelMap[personnel.id] ?: 0L) > 0L
            } else {
                val overrideTs = settingsManager.adminSettings.pinnedPersonnelMap[personnel.id]
                if (overrideTs != null) overrideTs > 0L else personnel.isPinned
            }
        val nextPinned = !currentPinned
        val pinnedAt = if (nextPinned) System.currentTimeMillis() else 0L

        val targetStore = if (isUser) settingsManager.userSettings else settingsManager.adminSettings
        targetStore.setPersonnelPin(personnel.id, nextPinned, pinnedAt)
        localPersonnelPinsFlow.value = targetStore.pinnedPersonnelMap

        // Strictly phone-local: NEVER sync pin changes to Firestore Cloud Sync.
        // For Administrator only, mirror locally into Room DAO so local SQLite state stays aligned.
        if (!isUser) {
            viewModelScope.launch {
                repository.setPinned(personnel.id, nextPinned, pinnedAt)
            }
        }
    }

    companion object {
        const val AUTHORIZED_ADMIN_EMAIL = FirestoreCloudSyncManager.SUPER_ADMIN_EMAIL
        private val ADMIN_EMAIL_FORMAT_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        fun sortPersonnelPinnedFirst(
            list: List<Personnel>,
            sort: SortOption,
            lang: AppLanguage = AppLanguage.ARABIC
        ): List<Personnel> {
            val pinFirstComparator = compareByDescending<Personnel> { it.isPinned }
                .thenByDescending { if (it.isPinned) it.pinnedAtMillis else 0L }

            val secondaryComparator: Comparator<Personnel> = when (sort) {
                SortOption.RETURN_SOON -> compareBy<Personnel> {
                    when (it.status) {
                        LeaveStatus.RETURNING_TODAY -> 0
                        LeaveStatus.AT_HOME -> 1
                        LeaveStatus.OVERDUE -> 2
                        LeaveStatus.UPCOMING -> 3
                        LeaveStatus.ON_DUTY -> 4
                    }
                }.thenBy { it.returnDateMillis }

                SortOption.OVERDUE_FIRST -> compareBy<Personnel> {
                    when (it.status) {
                        LeaveStatus.OVERDUE -> 0
                        LeaveStatus.RETURNING_TODAY -> 1
                        LeaveStatus.AT_HOME -> 2
                        LeaveStatus.UPCOMING -> 3
                        LeaveStatus.ON_DUTY -> 4
                    }
                }.thenByDescending { it.daysOverdue }

                SortOption.START_DESC -> compareByDescending { it.startDateMillis }
                SortOption.NAME_ASC -> compareBy { it.getLocalizedName(lang) }
                SortOption.REG_ASC -> compareBy { it.registrationNumber }
            }

            return list.sortedWith(pinFirstComparator.thenComparing(secondaryComparator))
        }

        internal fun formatCsvCell(value: String): String {
            val normalized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
            val firstChar = normalized.firstOrNull()
            val firstNonWhitespace = normalized.trimStart(' ', '\t').firstOrNull()
            val needsNeutralize = (firstChar != null && firstChar in charArrayOf('=', '+', '-', '@', '\t', '\r')) ||
                (firstNonWhitespace != null && firstNonWhitespace in charArrayOf('=', '+', '-', '@'))
            val safeValue = if (needsNeutralize) "'$normalized" else normalized
            return "\"${safeValue.replace("\"", "\"\"")}\""
        }
    }


    // -------------------------------------------------------------------------
    // Delegated Backup, Export/Import & In-App Update Operations
    // -------------------------------------------------------------------------

    fun exportPdf(context: Context) = exportPdfImpl(context)

    fun resetToSampleData() = resetToSampleDataImpl()

    fun generateCsvContent(): String = generateCsvContentImpl()

    fun generateJsonContent(): String = generateJsonContentImpl()

    fun importPersonnelFromJson(
        jsonString: String,
        replaceAll: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ): Pair<Boolean, String> = importPersonnelFromJsonImpl(jsonString, replaceAll, onComplete)

    fun deletePersonnelFromRoom(personnel: Personnel) = deletePersonnelFromRoomImpl(personnel)

    fun clearAllRoomData() = clearAllRoomDataImpl()

    fun openUpdateDialog() = openUpdateDialogImpl()

    fun checkForAppUpdate(manual: Boolean = true) = checkForAppUpdateImpl(manual)

    fun startAppUpdateDownload() = startAppUpdateDownloadImpl()

    fun cancelAppUpdateDownload() = cancelAppUpdateDownloadImpl()

    fun installDownloadedApk() = installDownloadedApkImpl()

    fun refreshInstallPermissionState() = refreshInstallPermissionStateImpl()

    fun dismissUpdateDialog() = dismissUpdateDialogImpl()

    // =========================================================================
    // Permanence du bureau — Monthly Duty Scheduling & Fairness Engine
    // =========================================================================

    val permanenceMonthSummary: StateFlow<PermanenceMonthSummary> = combine(
        combine(
            selectedPermanenceYearMonth,
            allPermanenceAssignments,
            permanenceCustomOrderIds
        ) { yearMonth, allAssignments, customOrder ->
            Triple(yearMonth, allAssignments, customOrder)
        },
        allPersonnel,
        allLeaves,
        dayRefreshTrigger
    ) { (yearMonth, allAssignments, customOrder), personnelList, leavesList, todayStart ->
        val monthAssignments = allAssignments.filter { it.yearMonth == yearMonth }
        PermanenceScheduler.evaluateMonth(
            yearMonth = yearMonth,
            monthAssignments = monthAssignments,
            allPersonnel = personnelList,
            allLeaves = leavesList,
            historicalAssignments = allAssignments,
            todayMillis = todayStart,
            customOrderIds = customOrder
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PermanenceScheduler.evaluateMonth(
            yearMonth = selectedPermanenceYearMonth.value,
            monthAssignments = emptyList(),
            allPersonnel = emptyList(),
            allLeaves = emptyList(),
            historicalAssignments = emptyList(),
            customOrderIds = permanenceCustomOrderIds.value
        )
    )

    internal val _isPermanenceRefreshing = MutableStateFlow(false)
    val isPermanenceRefreshing: StateFlow<Boolean> = _isPermanenceRefreshing.asStateFlow()


    // -------------------------------------------------------------------------
    // Delegated Permanence Scheduling Operations
    // -------------------------------------------------------------------------

    fun selectPermanenceMonth(yearMonth: String) = selectPermanenceMonthImpl(yearMonth)

    fun shiftPermanenceMonth(deltaMonths: Int) = shiftPermanenceMonthImpl(deltaMonths)

    fun resetPermanenceToCurrentMonth() = resetPermanenceToCurrentMonthImpl()

    fun isPermanenceMonthSealedOrBeforeStart(
        yearMonth: String = selectedPermanenceYearMonth.value,
        todayStart: Long = dayRefreshTrigger.value
    ): Boolean = isPermanenceMonthSealedOrBeforeStartImpl(yearMonth, todayStart)

    fun sealCompletedPastPermanenceMonths(
        todayMillisSnapshot: Long = dayRefreshTrigger.value,
        onComplete: (() -> Unit)? = null
    ) = sealCompletedPastPermanenceMonthsImpl(todayMillisSnapshot, onComplete)

    fun updatePermanenceCustomOrder(
        orderedIds: List<Long>,
        regenerateCurrentMonth: Boolean = true,
        preserveLocked: Boolean = true,
        onComplete: ((Boolean) -> Unit)? = null
    ) = updatePermanenceCustomOrderImpl(orderedIds, regenerateCurrentMonth, preserveLocked, onComplete)

    fun ensurePermanenceMonthGenerated(yearMonth: String = selectedPermanenceYearMonth.value) =
        ensurePermanenceMonthGeneratedImpl(yearMonth)

    fun pullToRefreshPermanenceByOrder(onComplete: (Boolean) -> Unit = {}) =
        pullToRefreshPermanenceByOrderImpl(onComplete)

    fun regeneratePermanenceMonth(
        preserveLocked: Boolean = true,
        onComplete: ((Boolean) -> Unit)? = null
    ) = regeneratePermanenceMonthImpl(preserveLocked, onComplete)

    fun assignPermanenceDayOrWeekend(
        dayOfMonth: Int,
        newPersonnelId: Long,
        lockAfterAssign: Boolean = true
    ) = assignPermanenceDayOrWeekendImpl(dayOfMonth, newPersonnelId, lockAfterAssign)

    fun swapPermanenceWeekdays(
        dayA: Int,
        dayB: Int,
        onResult: ((Boolean, String) -> Unit)? = null
    ) = swapPermanenceWeekdaysImpl(dayA, dayB, onResult)

    fun togglePermanenceLock(dayOfMonth: Int) = togglePermanenceLockImpl(dayOfMonth)

    fun exportPermanencePdf(context: Context) = exportPermanencePdfImpl(context)
}
