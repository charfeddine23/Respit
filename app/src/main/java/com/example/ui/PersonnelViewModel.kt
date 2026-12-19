package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import com.example.cloud.ActivationJoinResult
import com.example.cloud.ActivationKeyJoinError
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccessResolution
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationError
import com.example.cloud.AdminCodeRedeemResult
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportStatus
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.PersonnelAlreadyClaimedException
import com.example.cloud.SilentErrorReporter
import com.example.cloud.SyncedAppSettings
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationCodec
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.AppDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.data.AppNotification
import com.example.data.AppThemeMode
import com.example.data.DutyReferenceInfo
import com.example.data.FullBackupCodec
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
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateState
import com.example.util.InstallLaunchResult
import com.example.util.LeaveNotificationHelper
import com.example.util.PdfExporter
import kotlinx.coroutines.CancellationException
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
    private val repository: PersonnelRepository
    private fun isRobolectricRuntime(): Boolean =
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

    private val settingsManager: SettingsManager = SettingsManager(application).apply {
        val initialRole = resolveInitialAccessRole(this)
        activeProfile = if (initialRole == AppAccessRole.USER) SettingsProfile.USER else SettingsProfile.ADMIN
    }
    private lateinit var cloudSyncManager: FirestoreCloudSyncManager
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

    private fun notifyLocalSettingsModified(immediate: Boolean = false) {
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

    private fun notifyLocalDataModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.markLocalDataChanged(immediate = immediate)
        }
    }

    private fun notifyLocalPermanenceModified(immediate: Boolean = false) {
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.markLocalPermanenceChanged(immediate = immediate)
        }
    }

    private fun refreshCloudSyncSessionForRole(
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
    private val _isAdminPasswordSaved = MutableStateFlow(settingsManager.isAdminPasswordVerified)
    val isAdminPasswordSaved: StateFlow<Boolean> = _isAdminPasswordSaved.asStateFlow()

    private val _isUserLoginSaved = MutableStateFlow(settingsManager.isUserLoginSaved)
    val isUserLoginSaved: StateFlow<Boolean> = _isUserLoginSaved.asStateFlow()

    private val _isAdminLoginSaved = MutableStateFlow(settingsManager.isAdminLoginSaved)
    val isAdminLoginSaved: StateFlow<Boolean> = _isAdminLoginSaved.asStateFlow()

    private val _signedInUserEmail = MutableStateFlow<String?>(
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

    private val _currentAccessRole = MutableStateFlow(resolveInitialAccessRole(settingsManager))
    val currentAccessRole: StateFlow<AppAccessRole> = _currentAccessRole.asStateFlow()
    val isReadOnlyUser: Boolean
        get() = _currentAccessRole.value == AppAccessRole.USER

    private val localPersonnelPinsFlow = MutableStateFlow(settingsManager.pinnedPersonnelMap)

    private val _selectedUserPersonnelId = MutableStateFlow(settingsManager.userSettings.selectedUserPersonnelId)
    val selectedUserPersonnelId: StateFlow<Long> = _selectedUserPersonnelId.asStateFlow()

    private val _adminOwnPersonnelId = MutableStateFlow(
        if (_currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            val initialEmail = _signedInUserEmail.value
                ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
            settingsManager.getAdminLinkedPersonnelId(initialEmail)
        } else {
            0L
        }
    )
    val adminOwnPersonnelId: StateFlow<Long> = _adminOwnPersonnelId.asStateFlow()

    private val _userWorkspaceAdminUid = MutableStateFlow(settingsManager.userWorkspaceAdminUid)
    val userWorkspaceAdminUid: StateFlow<String> = _userWorkspaceAdminUid.asStateFlow()

    private val _userActivationKeyCode = MutableStateFlow(settingsManager.userActivationKeyCode)
    val userActivationKeyCode: StateFlow<String> = _userActivationKeyCode.asStateFlow()

    private val _isUserPersonaLocked = MutableStateFlow(settingsManager.isUserPersonaLocked)
    val isUserPersonaLocked: StateFlow<Boolean> = _isUserPersonaLocked.asStateFlow()

    private val _userActivationState = MutableStateFlow(UserActivationUiState())
    val userActivationState: StateFlow<UserActivationUiState> = _userActivationState.asStateFlow()

    private val _userRevokedNotice = MutableStateFlow(false)
    val userRevokedNotice: StateFlow<Boolean> = _userRevokedNotice.asStateFlow()

    private val _adminActivationState = MutableStateFlow(AdminActivationUiState())
    val adminActivationState: StateFlow<AdminActivationUiState> = _adminActivationState.asStateFlow()

    private val _adminRevokedNoticeKey = MutableStateFlow<String?>(null)
    val adminRevokedNoticeKey: StateFlow<String?> = _adminRevokedNoticeKey.asStateFlow()

    private val _isSuperAdminActionLoading = MutableStateFlow(false)
    val isSuperAdminActionLoading: StateFlow<Boolean> = _isSuperAdminActionLoading.asStateFlow()

    private val _superAdminActionMessage = MutableStateFlow<String?>(null)
    val superAdminActionMessage: StateFlow<String?> = _superAdminActionMessage.asStateFlow()

    private val _isSuperAdmin = MutableStateFlow(
        (isRobolectricRuntime() && settingsManager.isSavedSuperAdmin) ||
            runCatching {
                val u = Firebase.auth.currentUser
                u != null && u.isEmailVerified && isSuperAdminEmail(u.email)
            }.getOrDefault(false)
    )
    val isSuperAdmin: StateFlow<Boolean> = _isSuperAdmin.asStateFlow()

    private val _isWorkspaceActionLoading = MutableStateFlow(false)
    val isWorkspaceActionLoading: StateFlow<Boolean> = _isWorkspaceActionLoading.asStateFlow()

    private val _workspaceActionMessage = MutableStateFlow<String?>(null)
    val workspaceActionMessage: StateFlow<String?> = _workspaceActionMessage.asStateFlow()

    private val _cloudSelectionPersonnel = MutableStateFlow<List<Personnel>>(emptyList())
    val cloudSelectionPersonnel: StateFlow<List<Personnel>> = _cloudSelectionPersonnel.asStateFlow()

    private val _isCloudSelectionLoading = MutableStateFlow(false)
    val isCloudSelectionLoading: StateFlow<Boolean> = _isCloudSelectionLoading.asStateFlow()

    private val _cloudSelectionError = MutableStateFlow<String?>(null)
    val cloudSelectionError: StateFlow<String?> = _cloudSelectionError.asStateFlow()

    private val _claimedByOtherPersonnelIds = MutableStateFlow<Set<Long>>(emptySet())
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

    private var sessionAccessLoggedKey: String? = null

    private var pendingUserEmail: String? = null
    private var pendingUserPassword: String? = null
    private var pendingUserSaveLogin: Boolean = false
    private var pendingAdminSaveLogin: Boolean = true
    private var pendingLocalPersonaBindUntilMillis: Long = 0L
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

    private fun reloadProfileSettings(profile: SettingsProfile) {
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

    fun selectUserRole(
        email: String? = null,
        passwordForSave: String? = null,
        saveLogin: Boolean = true,
        selectedPersonnelId: Long? = null
    ) {
        _signedInUserEmail.value = email
        if (saveLogin) {
            settingsManager.isUserLoginSaved = true
            settingsManager.savedAccessRole = AppAccessRole.USER.name
            if (!email.isNullOrBlank() && passwordForSave != null) {
                settingsManager.saveUserLoginCredentials(email, passwordForSave)
            }
        } else {
            settingsManager.isUserLoginSaved = false
            settingsManager.savedAccessRole = ""
            settingsManager.clearUserLoginCredentials()
        }
        if (selectedPersonnelId != null && selectedPersonnelId > 0L) {
            settingsManager.userSettings.selectedUserPersonnelId = selectedPersonnelId
            _selectedUserPersonnelId.value = selectedPersonnelId
        }
        _isUserLoginSaved.value = saveLogin
        _currentAccessRole.value = AppAccessRole.USER
        reloadProfileSettings(SettingsProfile.USER)
        refreshCloudSyncSessionForRole(AppAccessRole.USER, email, forceRefresh = true)
    }

    fun prepareUserPersonaSelection(
        email: String? = null,
        passwordForSave: String? = null,
        saveLogin: Boolean = true
    ) {
        pendingUserEmail = email
        pendingUserPassword = passwordForSave
        pendingUserSaveLogin = saveLogin
        _signedInUserEmail.value = email
        if (!saveLogin) {
            settingsManager.isUserLoginSaved = false
            if (settingsManager.savedAccessRole == AppAccessRole.USER.name) {
                settingsManager.savedAccessRole = ""
            }
            settingsManager.clearUserLoginCredentials()
            _isUserLoginSaved.value = false
        }
        settingsManager.activeProfile = SettingsProfile.USER
        reloadProfileSettings(SettingsProfile.USER)
        refreshCloudPersonnelForSelection()
    }

    fun cancelPendingUserPersonaSelection() {
        pendingUserEmail = null
        pendingUserPassword = null
        pendingUserSaveLogin = false
        _signedInUserEmail.value = null
        _cloudSelectionPersonnel.value = emptyList()
        _cloudSelectionError.value = null
        _claimedByOtherPersonnelIds.value = emptySet()
        settingsManager.isUserLoginSaved = false
        if (settingsManager.savedAccessRole == AppAccessRole.USER.name) {
            settingsManager.savedAccessRole = ""
        }
        settingsManager.userSettings.selectedUserPersonnelId = 0L
        _selectedUserPersonnelId.value = 0L
        _isUserLoginSaved.value = false
        if (::cloudSyncManager.isInitialized) {
            cloudSyncManager.stopSession(reason = "user_persona_cancelled")
        }
        reloadProfileSettings(SettingsProfile.USER)
    }

    fun resetUserActivationToKeyEntry() {
        _userActivationState.value = UserActivationUiState(phase = UserActivationPhase.NEED_KEY)
    }

    fun resolveUserWorkspaceAfterGoogleSignIn(
        email: String?,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) {
        pendingUserEmail = email
        pendingUserPassword = null
        pendingUserSaveLogin = saveLogin
        _signedInUserEmail.value = email
        _userRevokedNotice.value = false
        settingsManager.isUserLoginSaved = saveLogin
        _isUserLoginSaved.value = saveLogin

        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (authUser == null || !::cloudSyncManager.isInitialized) {
            _userActivationState.value = UserActivationUiState(phase = UserActivationPhase.NEED_KEY)
            onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
            return
        }

        _userActivationState.value = UserActivationUiState(phase = UserActivationPhase.CHECKING)
        viewModelScope.launch {
            val resolution = cloudSyncManager.resolveExistingUserWorkspaceStatus(authUser.uid)
            val binding = resolution?.binding
            val member = resolution?.member
            val config = resolution?.config

            if (binding == null || member == null || config == null) {
                clearLocalUserBindingAndCache()
                _userActivationState.value = UserActivationUiState(phase = UserActivationPhase.NEED_KEY)
                onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
                return@launch
            }

            if (member.status == WorkspaceMemberStatus.REVOKED ||
                member.joinedKeyEpoch < config.minValidEpoch
            ) {
                clearLocalUserBindingAndCache()
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.ERROR,
                    errorKey = "activation_error_revoked"
                )
                onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
                return@launch
            }

            persistUserWorkspaceBinding(
                adminUid = binding.adminUid,
                keyCode = binding.keyCode,
                joinedEpoch = binding.joinedKeyEpoch,
                lockPersona = member.boundPersonnelId > 0L
            )

            if (member.status == WorkspaceMemberStatus.PENDING) {
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.PENDING_APPROVAL,
                    keyCode = binding.keyCode,
                    workspaceTitle = config.workspaceTitle,
                    adminUid = binding.adminUid
                )
                onOutcome(UserPostAuthRoute.PENDING_APPROVAL)
                return@launch
            }

            // Approved member
            if (member.boundPersonnelId > 0L) {
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.READY_FOR_PERSONA,
                    keyCode = binding.keyCode,
                    workspaceTitle = config.workspaceTitle,
                    adminUid = binding.adminUid
                )
                selectUserRole(
                    email = email,
                    saveLogin = saveLogin,
                    selectedPersonnelId = member.boundPersonnelId
                )
                sessionAccessLoggedKey = "USER:${member.boundPersonnelId}"
                recordUserAccessEvent(eventType = "APP_LOGIN", personnelId = member.boundPersonnelId)
                onOutcome(UserPostAuthRoute.ENTER_DASHBOARD)
            } else {
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.READY_FOR_PERSONA,
                    keyCode = binding.keyCode,
                    workspaceTitle = config.workspaceTitle,
                    adminUid = binding.adminUid
                )
                prepareUserPersonaSelection(
                    email = email,
                    saveLogin = saveLogin
                )
                onOutcome(UserPostAuthRoute.SELECT_PERSONA)
            }
        }
    }

    fun submitUserGoogleLoginWithPreKey(
        preEnteredKey: String,
        email: String?,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) {
        pendingUserEmail = email
        pendingUserPassword = null
        pendingUserSaveLogin = saveLogin
        _signedInUserEmail.value = email
        _userRevokedNotice.value = false
        settingsManager.isUserLoginSaved = saveLogin
        _isUserLoginSaved.value = saveLogin

        val normalizedPreKey = WorkspaceActivationCodec.normalizeActivationKey(preEnteredKey)
        if (normalizedPreKey == null) {
            _userActivationState.value = UserActivationUiState(
                phase = UserActivationPhase.ERROR,
                errorKey = "activation_error_invalid_format"
            )
            onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
            return
        }

        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val resolvedEmail = email ?: currentUser?.email.orEmpty()
        val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: resolvedEmail.substringBefore('@')
        val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)
        if (currentUser == null || !::cloudSyncManager.isInitialized) {
            _userActivationState.value = UserActivationUiState(
                phase = UserActivationPhase.NEED_KEY,
                keyCode = normalizedPreKey
            )
            onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
            return
        }

        _userActivationState.value = UserActivationUiState(
            phase = UserActivationPhase.CHECKING,
            keyCode = normalizedPreKey
        )

        viewModelScope.launch {
            val result = cloudSyncManager.joinWorkspaceByKey(
                rawKey = normalizedPreKey,
                email = resolvedEmail,
                displayName = displayName,
                deviceInfo = deviceInfo
            )
            when (result) {
                is ActivationJoinResult.Approved -> {
                    val locked = result.member.boundPersonnelId > 0L
                    persistUserWorkspaceBinding(
                        adminUid = result.config.adminUid,
                        keyCode = result.config.keyCode,
                        joinedEpoch = result.member.joinedKeyEpoch,
                        lockPersona = locked
                    )
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.READY_FOR_PERSONA,
                        keyCode = result.config.keyCode,
                        workspaceTitle = result.config.workspaceTitle,
                        adminUid = result.config.adminUid
                    )
                    if (locked) {
                        selectUserRole(
                            email = resolvedEmail,
                            saveLogin = saveLogin,
                            selectedPersonnelId = result.member.boundPersonnelId
                        )
                        sessionAccessLoggedKey = "USER:${result.member.boundPersonnelId}"
                        recordUserAccessEvent(eventType = "APP_LOGIN", personnelId = result.member.boundPersonnelId)
                        onOutcome(UserPostAuthRoute.ENTER_DASHBOARD)
                    } else {
                        prepareUserPersonaSelection(
                            email = resolvedEmail,
                            saveLogin = saveLogin
                        )
                        onOutcome(UserPostAuthRoute.SELECT_PERSONA)
                    }
                }
                is ActivationJoinResult.PendingApproval -> {
                    persistUserWorkspaceBinding(
                        adminUid = result.config.adminUid,
                        keyCode = result.config.keyCode,
                        joinedEpoch = result.member.joinedKeyEpoch,
                        lockPersona = result.member.boundPersonnelId > 0L
                    )
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.PENDING_APPROVAL,
                        keyCode = result.config.keyCode,
                        workspaceTitle = result.config.workspaceTitle,
                        adminUid = result.config.adminUid
                    )
                    onOutcome(UserPostAuthRoute.PENDING_APPROVAL)
                }
                is ActivationJoinResult.Failed -> {
                    val errKey = when (result.error) {
                        ActivationKeyJoinError.INVALID_FORMAT -> "activation_error_invalid_format"
                        ActivationKeyJoinError.NOT_FOUND -> "activation_error_not_found"
                        ActivationKeyJoinError.PAUSED -> "activation_error_paused"
                        ActivationKeyJoinError.EXPIRED -> "activation_error_expired"
                        ActivationKeyJoinError.MAX_MEMBERS_REACHED -> "activation_error_max_members"
                        ActivationKeyJoinError.REVOKED -> "activation_error_revoked"
                        ActivationKeyJoinError.NETWORK_ERROR -> "auth_network_error"
                        ActivationKeyJoinError.UNKNOWN -> "activation_error_unknown"
                    }
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.ERROR,
                        keyCode = normalizedPreKey,
                        errorKey = errKey,
                        errorDetail = result.details
                    )
                    onOutcome(UserPostAuthRoute.ACTIVATE_KEY)
                }
            }
        }
    }

    fun submitUserActivationKey(
        rawKey: String,
        saveLogin: Boolean,
        onOutcome: (UserPostAuthRoute) -> Unit
    ) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val email = pendingUserEmail ?: _signedInUserEmail.value ?: currentUser?.email.orEmpty()
        val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
        val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)

        if (currentUser == null || !::cloudSyncManager.isInitialized) {
            _userActivationState.value = UserActivationUiState(
                phase = UserActivationPhase.ERROR,
                errorKey = "activation_error_unknown"
            )
            return
        }

        _userActivationState.value = UserActivationUiState(
            phase = UserActivationPhase.CHECKING,
            keyCode = WorkspaceActivationCodec.normalizeActivationKey(rawKey) ?: rawKey.trim()
        )

        viewModelScope.launch {
            val result = cloudSyncManager.joinWorkspaceByKey(
                rawKey = rawKey,
                email = email,
                displayName = displayName,
                deviceInfo = deviceInfo
            )
            when (result) {
                is ActivationJoinResult.Approved -> {
                    val locked = result.member.boundPersonnelId > 0L
                    persistUserWorkspaceBinding(
                        adminUid = result.config.adminUid,
                        keyCode = result.config.keyCode,
                        joinedEpoch = result.member.joinedKeyEpoch,
                        lockPersona = locked
                    )
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.READY_FOR_PERSONA,
                        keyCode = result.config.keyCode,
                        workspaceTitle = result.config.workspaceTitle,
                        adminUid = result.config.adminUid
                    )
                    if (locked) {
                        selectUserRole(
                            email = email,
                            saveLogin = saveLogin,
                            selectedPersonnelId = result.member.boundPersonnelId
                        )
                        sessionAccessLoggedKey = "USER:${result.member.boundPersonnelId}"
                        recordUserAccessEvent(eventType = "APP_LOGIN", personnelId = result.member.boundPersonnelId)
                        onOutcome(UserPostAuthRoute.ENTER_DASHBOARD)
                    } else {
                        prepareUserPersonaSelection(
                            email = email,
                            saveLogin = saveLogin
                        )
                        onOutcome(UserPostAuthRoute.SELECT_PERSONA)
                    }
                }
                is ActivationJoinResult.PendingApproval -> {
                    persistUserWorkspaceBinding(
                        adminUid = result.config.adminUid,
                        keyCode = result.config.keyCode,
                        joinedEpoch = result.member.joinedKeyEpoch,
                        lockPersona = result.member.boundPersonnelId > 0L
                    )
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.PENDING_APPROVAL,
                        keyCode = result.config.keyCode,
                        workspaceTitle = result.config.workspaceTitle,
                        adminUid = result.config.adminUid
                    )
                    onOutcome(UserPostAuthRoute.PENDING_APPROVAL)
                }
                is ActivationJoinResult.Failed -> {
                    val errKey = when (result.error) {
                        ActivationKeyJoinError.INVALID_FORMAT -> "activation_error_invalid_format"
                        ActivationKeyJoinError.NOT_FOUND -> "activation_error_not_found"
                        ActivationKeyJoinError.PAUSED -> "activation_error_paused"
                        ActivationKeyJoinError.EXPIRED -> "activation_error_expired"
                        ActivationKeyJoinError.MAX_MEMBERS_REACHED -> "activation_error_max_members"
                        ActivationKeyJoinError.REVOKED -> "activation_error_revoked"
                        ActivationKeyJoinError.NETWORK_ERROR -> "auth_network_error"
                        ActivationKeyJoinError.UNKNOWN -> "activation_error_unknown"
                    }
                    _userActivationState.value = UserActivationUiState(
                        phase = UserActivationPhase.ERROR,
                        keyCode = WorkspaceActivationCodec.normalizeActivationKey(rawKey) ?: rawKey.trim(),
                        errorKey = errKey,
                        errorDetail = result.details
                    )
                }
            }
        }
    }

    fun leaveCurrentWorkspaceAsUser() {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        viewModelScope.launch {
            if (uid != null && ::cloudSyncManager.isInitialized) {
                cloudSyncManager.leaveWorkspaceAsUser(uid)
            }
            withContext(Dispatchers.IO) {
                repository.clearAllCachedOperationalData()
            }
            clearLocalUserBindingAndCache()
            logoutAccessRole()
        }
    }

    private fun persistUserWorkspaceBinding(
        adminUid: String,
        keyCode: String,
        joinedEpoch: Int,
        lockPersona: Boolean
    ) {
        settingsManager.userWorkspaceAdminUid = adminUid
        settingsManager.userActivationKeyCode = keyCode
        settingsManager.userJoinedKeyEpoch = joinedEpoch
        settingsManager.isUserPersonaLocked = lockPersona
        _userWorkspaceAdminUid.value = adminUid
        _userActivationKeyCode.value = keyCode
        _isUserPersonaLocked.value = lockPersona
    }

    private suspend fun clearLocalUserBindingAndCache() {
        withContext(Dispatchers.IO) {
            repository.clearAllCachedOperationalData()
        }
        settingsManager.clearUserWorkspaceBinding()
        settingsManager.userSettings.selectedUserPersonnelId = 0L
        _userWorkspaceAdminUid.value = ""
        _userActivationKeyCode.value = ""
        _isUserPersonaLocked.value = false
        _selectedUserPersonnelId.value = 0L
        _cloudSelectionPersonnel.value = emptyList()
        _claimedByOtherPersonnelIds.value = emptySet()
    }

    private suspend fun handleWorkspaceMembershipInvalidated(revoked: Boolean) {
        if (currentAccessRole.value != AppAccessRole.USER) return
        repository.clearAllCachedOperationalData()
        if (revoked) {
            settingsManager.clearUserWorkspaceBinding()
            settingsManager.userSettings.selectedUserPersonnelId = 0L
            settingsManager.isUserLoginSaved = false
            settingsManager.savedAccessRole = ""
            withContext(Dispatchers.Main.immediate) {
                _userWorkspaceAdminUid.value = ""
                _userActivationKeyCode.value = ""
                _isUserPersonaLocked.value = false
                _selectedUserPersonnelId.value = 0L
                _cloudSelectionPersonnel.value = emptyList()
                _claimedByOtherPersonnelIds.value = emptySet()
                _isUserLoginSaved.value = false
                _userRevokedNotice.value = true
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.ERROR,
                    errorKey = "activation_error_revoked"
                )
                sessionAccessLoggedKey = null
                _currentAccessRole.value = AppAccessRole.UNSELECTED
                reloadProfileSettings(SettingsProfile.ADMIN)
                cloudSyncManager.stopSession(reason = "membership_revoked")
            }
        } else {
            withContext(Dispatchers.Main.immediate) {
                _userActivationState.value = UserActivationUiState(
                    phase = UserActivationPhase.PENDING_APPROVAL,
                    keyCode = _userActivationKeyCode.value,
                    adminUid = _userWorkspaceAdminUid.value
                )
                sessionAccessLoggedKey = null
                _currentAccessRole.value = AppAccessRole.UNSELECTED
                cloudSyncManager.stopSession(reason = "membership_pending")
            }
        }
    }

    private suspend fun handleCloudBoundPersonnelSynced(personnelId: Long, locked: Boolean) {
        if (currentAccessRole.value != AppAccessRole.USER) return
        val bindWindowActive = System.currentTimeMillis() < pendingLocalPersonaBindUntilMillis
        if (personnelId <= 0L && bindWindowActive && _selectedUserPersonnelId.value > 0L) {
            return
        }
        withContext(Dispatchers.Main.immediate) {
            if (personnelId > 0L) {
                pendingLocalPersonaBindUntilMillis = 0L
            }
            settingsManager.isUserPersonaLocked = locked
            _isUserPersonaLocked.value = locked
            if (personnelId > 0L && _selectedUserPersonnelId.value != personnelId) {
                settingsManager.userSettings.selectedUserPersonnelId = personnelId
                _selectedUserPersonnelId.value = personnelId
                LeaveNotificationHelper.cancelNotificationsExceptPersonnel(
                    context = getApplication(),
                    keepPersonnelId = personnelId,
                    allKnownPersonnelIds = allPersonnel.value.map { it.id }
                )
            } else if (personnelId <= 0L && !locked && _selectedUserPersonnelId.value > 0L) {
                settingsManager.userSettings.selectedUserPersonnelId = 0L
                _selectedUserPersonnelId.value = 0L
                refreshCloudPersonnelForSelection()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Admin Workspace Activation Key & Member Controls
    // -------------------------------------------------------------------------

    fun ensureWorkspaceInitializedNow() {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            cloudSyncManager.ensureAdminWorkspaceReady()
        }
    }

    fun toggleWorkspaceKeyPaused() {
        val current = workspaceConfig.value ?: return
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.updateWorkspaceActivationSettings(paused = !current.paused)
                .onSuccess { updated ->
                    _workspaceActionMessage.value = AppStrings.get(
                        if (updated.paused) "workspace_key_paused_toast" else "workspace_key_resumed_toast",
                        currentLanguage.value
                    )
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun toggleWorkspaceRequireApproval() {
        val current = workspaceConfig.value ?: return
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.updateWorkspaceActivationSettings(requireApproval = !current.requireApproval)
                .onSuccess { updated ->
                    _workspaceActionMessage.value = AppStrings.get(
                        if (updated.requireApproval) "workspace_mode_manual_toast" else "workspace_mode_auto_toast",
                        currentLanguage.value
                    )
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun setWorkspaceKeyExpiryHours(hoursFromNowOrZero: Long) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        val expiresAt = if (hoursFromNowOrZero <= 0L) 0L
        else System.currentTimeMillis() + hoursFromNowOrZero * 3_600_000L
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.updateWorkspaceActivationSettings(expiresAtMillis = expiresAt)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get("workspace_settings_updated_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun setWorkspaceMaxMembers(maxCap: Int) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.updateWorkspaceActivationSettings(maxMembers = maxCap.coerceIn(0, 500))
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get("workspace_settings_updated_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun rotateWorkspaceActivationKey(revokeExistingSessions: Boolean) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.rotateActivationKey(revokeExistingSessions)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get(
                        if (revokeExistingSessions) "workspace_rotated_revoked_toast" else "workspace_rotated_kept_toast",
                        currentLanguage.value
                    )
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun approveWorkspaceMember(memberUid: String) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.approveWorkspaceMember(memberUid)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get("workspace_member_approved_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun revokeWorkspaceMember(memberUid: String) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.revokeWorkspaceMember(memberUid)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get("workspace_member_revoked_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun removeWorkspaceMember(memberUid: String) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.removeWorkspaceMember(memberUid)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get("workspace_member_removed_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun assignWorkspaceMemberPersonnel(memberUid: String, personnelId: Long) {
        if (isReadOnlyUser || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isWorkspaceActionLoading.value = true
            cloudSyncManager.assignMemberPersonnel(memberUid, personnelId)
                .onSuccess {
                    _workspaceActionMessage.value = AppStrings.get(
                        if (personnelId > 0L) "workspace_member_bound_toast" else "workspace_member_unbound_toast",
                        currentLanguage.value
                    )
                }
                .onFailure { err ->
                    _workspaceActionMessage.value = err.localizedMessage
                }
            _isWorkspaceActionLoading.value = false
        }
    }

    fun ensureValidSelectedUserPersonnel(activePersonnel: List<Personnel>): Boolean {
        if (currentAccessRole.value != AppAccessRole.USER) return true
        val selectedId = _selectedUserPersonnelId.value
        if (selectedId <= 0L) return false
        if (!_isUserPersonaLocked.value && selectedId in _claimedByOtherPersonnelIds.value) {
            settingsManager.userSettings.selectedUserPersonnelId = 0L
            _selectedUserPersonnelId.value = 0L
            return false
        }
        if (activePersonnel.isEmpty()) return true
        val stillExists = activePersonnel.any { !it.isDeleted && it.id == selectedId }
        if (!stillExists) {
            settingsManager.userSettings.selectedUserPersonnelId = 0L
            _selectedUserPersonnelId.value = 0L
            return false
        }
        return true
    }

    fun refreshCloudPersonnelForSelection() {
        viewModelScope.launch {
            _isCloudSelectionLoading.value = true
            _cloudSelectionError.value = null
            val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            val hostAdminUid = settingsManager.userWorkspaceAdminUid.trim()
            if (currentUser != null && hostAdminUid.isNotBlank() && ::cloudSyncManager.isInitialized) {
                cloudSyncManager.startOrRefreshSession(
                    uid = currentUser.uid,
                    email = pendingUserEmail ?: _signedInUserEmail.value ?: currentUser.email,
                    isReadOnly = true,
                    hostUid = hostAdminUid
                )
                val cloudResult = cloudSyncManager.fetchCloudPersonnelForSelection(hostAdminUid)
                val claimedIds = cloudSyncManager.claimedByOtherPersonnelIds.value + _claimedByOtherPersonnelIds.value
                _claimedByOtherPersonnelIds.value = claimedIds
                cloudResult.onSuccess { list ->
                    val available = list.filter { !it.isDeleted && it.id !in claimedIds }
                    _cloudSelectionPersonnel.value = available
                    _cloudSelectionError.value = if (available.isEmpty()) {
                        val hasAnyPersonnelInWorkspace =
                            cloudSyncManager.lastFetchedRemotePersonnelCount.value > 0 ||
                                repository.getAllPersonnelIncludingDeletedOnce().any { !it.isDeleted }
                        AppStrings.get(
                            if (hasAnyPersonnelInWorkspace) "user_select_persona_all_claimed" else "user_select_persona_empty",
                            currentLanguage.value
                        )
                    } else {
                        null
                    }
                }.onFailure { err ->
                    val allLocalActive = repository.getAllPersonnelIncludingDeletedOnce().filter { !it.isDeleted }
                    val localFallback = allLocalActive.filter { it.id !in claimedIds }
                    if (localFallback.isNotEmpty()) {
                        _cloudSelectionPersonnel.value = localFallback.sortedBy { it.fullName }
                        _cloudSelectionError.value = null
                    } else {
                        _cloudSelectionPersonnel.value = emptyList()
                        _cloudSelectionError.value = if (allLocalActive.isNotEmpty()) {
                            AppStrings.get("user_select_persona_all_claimed", currentLanguage.value)
                        } else {
                            err.localizedMessage
                                ?: AppStrings.get("user_select_persona_error", currentLanguage.value)
                        }
                    }
                }
            } else {
                val claimedIds = _claimedByOtherPersonnelIds.value
                val allLocalActive = repository.getAllPersonnelIncludingDeletedOnce().filter { !it.isDeleted }
                val localFallback = allLocalActive
                    .filter { it.id !in claimedIds }
                    .sortedBy { it.fullName }
                _cloudSelectionPersonnel.value = localFallback
                if (localFallback.isEmpty()) {
                    _cloudSelectionError.value = AppStrings.get(
                        if (allLocalActive.isNotEmpty()) "user_select_persona_all_claimed" else "user_select_persona_empty",
                        currentLanguage.value
                    )
                }
            }
            _isCloudSelectionLoading.value = false
        }
    }

    private fun finalizeUserPersonaSelection(
        personnelId: Long,
        email: String?,
        triggerCloudRefresh: Boolean
    ) {
        pendingLocalPersonaBindUntilMillis = System.currentTimeMillis() + 15_000L
        settingsManager.isUserPersonaLocked = true
        _isUserPersonaLocked.value = true
        _cloudSelectionError.value = null
        selectUserRole(
            email = email,
            passwordForSave = pendingUserPassword,
            saveLogin = pendingUserSaveLogin,
            selectedPersonnelId = personnelId
        )
        if (triggerCloudRefresh && ::cloudSyncManager.isInitialized) {
            viewModelScope.launch(Dispatchers.IO) {
                cloudSyncManager.triggerSyncNow("persona_bound_refresh")
            }
        }
        pendingUserPassword = null
        com.example.worker.DailyAlertScheduler.scheduleDailyCheck(
            context = getApplication(),
            overrideHour = userNotificationHour.value,
            overrideMinute = userNotificationMinute.value
        )
        sessionAccessLoggedKey = "USER:$personnelId"
        recordUserAccessEvent(eventType = "PERSONA_SELECTED", personnelId = personnelId)
    }

    fun completeUserPersonaSelection(personnelId: Long) {
        if (personnelId <= 0L) return
        if (personnelId in _claimedByOtherPersonnelIds.value) {
            _cloudSelectionError.value = AppStrings.get("user_select_persona_already_claimed", currentLanguage.value)
            return
        }
        val email = pendingUserEmail ?: _signedInUserEmail.value ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val hostAdminUid = settingsManager.userWorkspaceAdminUid.trim()
        if (currentUser != null && hostAdminUid.isNotBlank() && ::cloudSyncManager.isInitialized) {
            viewModelScope.launch {
                _isCloudSelectionLoading.value = true
                _cloudSelectionError.value = null
                val bindResult = withContext(Dispatchers.IO) {
                    cloudSyncManager.bindUserPersonaOnce(hostAdminUid, currentUser.uid, personnelId)
                }
                bindResult.onSuccess {
                    finalizeUserPersonaSelection(
                        personnelId = personnelId,
                        email = email,
                        triggerCloudRefresh = true
                    )
                }.onFailure { err ->
                    val errKey = if (err is PersonnelAlreadyClaimedException) {
                        "user_select_persona_already_claimed"
                    } else {
                        "user_select_persona_bind_error"
                    }
                    _cloudSelectionError.value = AppStrings.get(errKey, currentLanguage.value)
                    refreshCloudPersonnelForSelection()
                }
                _isCloudSelectionLoading.value = false
            }
        } else {
            finalizeUserPersonaSelection(
                personnelId = personnelId,
                email = email,
                triggerCloudRefresh = false
            )
        }
    }

    private fun finalizeUserPersonaUpdate(personnelId: Long) {
        pendingLocalPersonaBindUntilMillis = System.currentTimeMillis() + 15_000L
        settingsManager.userSettings.selectedUserPersonnelId = personnelId
        _selectedUserPersonnelId.value = personnelId
        settingsManager.isUserPersonaLocked = true
        _isUserPersonaLocked.value = true
        _cloudSelectionError.value = null
        LeaveNotificationHelper.cancelNotificationsExceptPersonnel(
            context = getApplication(),
            keepPersonnelId = personnelId,
            allKnownPersonnelIds = allPersonnel.value.map { it.id }
        )
        com.example.worker.DailyAlertScheduler.scheduleDailyCheck(
            context = getApplication(),
            overrideHour = userNotificationHour.value,
            overrideMinute = userNotificationMinute.value
        )
        sessionAccessLoggedKey = "USER:$personnelId"
        recordUserAccessEvent(eventType = "PERSONA_SWITCHED", personnelId = personnelId)
    }

    fun updateSelectedUserPersonnel(
        personnelId: Long,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (personnelId <= 0L || _isUserPersonaLocked.value) {
            onResult?.invoke(false)
            return
        }
        if (personnelId in _claimedByOtherPersonnelIds.value) {
            _cloudSelectionError.value = AppStrings.get("user_select_persona_already_claimed", currentLanguage.value)
            refreshCloudPersonnelForSelection()
            onResult?.invoke(false)
            return
        }
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val hostAdminUid = settingsManager.userWorkspaceAdminUid.trim()
        if (currentUser != null && hostAdminUid.isNotBlank() && ::cloudSyncManager.isInitialized) {
            viewModelScope.launch {
                _isCloudSelectionLoading.value = true
                _cloudSelectionError.value = null
                val bindResult = withContext(Dispatchers.IO) {
                    cloudSyncManager.bindUserPersonaOnce(hostAdminUid, currentUser.uid, personnelId)
                }
                bindResult.onSuccess {
                    finalizeUserPersonaUpdate(personnelId)
                    onResult?.invoke(true)
                }.onFailure { err ->
                    val errKey = if (err is PersonnelAlreadyClaimedException) {
                        "user_select_persona_already_claimed"
                    } else {
                        "user_select_persona_bind_error"
                    }
                    _cloudSelectionError.value = AppStrings.get(errKey, currentLanguage.value)
                    refreshCloudPersonnelForSelection()
                    onResult?.invoke(false)
                }
                _isCloudSelectionLoading.value = false
            }
        } else {
            finalizeUserPersonaUpdate(personnelId)
            onResult?.invoke(true)
        }
    }

    fun updateAdminOwnPersonnel(personnelId: Long) {
        if (isReadOnlyUser) return
        val safeId = personnelId.coerceAtLeast(0L)
        val activeEmail = _signedInUserEmail.value
            ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        settingsManager.setAdminLinkedPersonnelId(activeEmail, safeId)
        _adminOwnPersonnelId.value = safeId
    }

    fun updateSignedInUserEmail(email: String?) {
        _signedInUserEmail.value = email
        if (email == null) {
            if (currentAccessRole.value != AppAccessRole.ADMINISTRATOR) {
                refreshCloudSyncSessionForRole(currentAccessRole.value, null)
            }
        } else if (currentAccessRole.value != AppAccessRole.UNSELECTED) {
            refreshCloudSyncSessionForRole(currentAccessRole.value, email)
        }
    }

    fun resolveAdminAccessAfterAuth(
        email: String?,
        saveLogin: Boolean,
        passwordForSave: String? = null,
        onOutcome: (AdminPostAuthRoute) -> Unit
    ) {
        val normalizedEmail = email?.trim().orEmpty()
        pendingAdminSaveLogin = saveLogin
        _signedInUserEmail.value = normalizedEmail.ifBlank { null }
        _adminRevokedNoticeKey.value = null

        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (!isRobolectricRuntime()) {
            val currentEmail = currentUser?.email?.trim().orEmpty()
            if (currentUser == null ||
                !currentUser.isEmailVerified ||
                currentEmail.isBlank() ||
                !currentEmail.equals(normalizedEmail, ignoreCase = true)
            ) {
                settingsManager.clearAdminActivationState()
                _isSuperAdmin.value = false
                _adminActivationState.value = AdminActivationUiState(
                    phase = AdminActivationPhase.ERROR,
                    signedInEmail = currentEmail.ifBlank { normalizedEmail },
                    errorKey = "admin_unauthorized_email_error"
                )
                onOutcome(AdminPostAuthRoute.ACTIVATION_GATE)
                return
            }
        }

        if (isSuperAdminEmail(normalizedEmail)) {
            settingsManager.isSavedSuperAdmin = true
            settingsManager.savedAdminActivationCode = ""
            _isSuperAdmin.value = true
            _adminActivationState.value = AdminActivationUiState(
                phase = AdminActivationPhase.IDLE,
                signedInEmail = normalizedEmail
            )
            if (enterAuthenticatedAdministrator(
                    email = normalizedEmail,
                    passwordForSave = passwordForSave,
                    saveLogin = saveLogin,
                    activationCode = "",
                    isSuperAdminAccount = true
                )
            ) {
                onOutcome(AdminPostAuthRoute.ENTER_DASHBOARD)
            }
            return
        }

        if (currentUser == null || !::cloudSyncManager.isInitialized) {
            if (isRobolectricRuntime() && isAuthorizedAdminEmail(normalizedEmail)) {
                enterAuthenticatedAdministrator(
                    email = normalizedEmail,
                    passwordForSave = passwordForSave,
                    saveLogin = saveLogin
                )
                onOutcome(AdminPostAuthRoute.ENTER_DASHBOARD)
            } else {
                _adminActivationState.value = AdminActivationUiState(
                    phase = AdminActivationPhase.NEED_CODE_OR_REQUEST,
                    signedInEmail = normalizedEmail
                )
                onOutcome(AdminPostAuthRoute.ACTIVATION_GATE)
            }
            return
        }

        _adminActivationState.value = AdminActivationUiState(
            phase = AdminActivationPhase.CHECKING,
            signedInEmail = normalizedEmail
        )
        viewModelScope.launch {
            when (val resolution = cloudSyncManager.resolveAdminAccessAfterGoogleSignIn()) {
                is AdminAccessResolution.AuthorizedSuperAdmin -> {
                    settingsManager.isSavedSuperAdmin = true
                    settingsManager.savedAdminActivationCode = ""
                    _isSuperAdmin.value = true
                    _adminActivationState.value = AdminActivationUiState(
                        phase = AdminActivationPhase.IDLE,
                        signedInEmail = resolution.email
                    )
                    enterAuthenticatedAdministrator(
                        email = resolution.email,
                        passwordForSave = passwordForSave,
                        saveLogin = saveLogin,
                        activationCode = "",
                        isSuperAdminAccount = true
                    )
                    onOutcome(AdminPostAuthRoute.ENTER_DASHBOARD)
                }
                is AdminAccessResolution.AuthorizedSubAdmin -> {
                    settingsManager.isSavedSuperAdmin = false
                    settingsManager.savedAdminActivationCode = resolution.record.activationCode
                    _isSuperAdmin.value = false
                    _adminActivationState.value = AdminActivationUiState(
                        phase = AdminActivationPhase.IDLE,
                        signedInEmail = resolution.record.email,
                        workspaceTitle = resolution.record.workspaceTitle,
                        issuedCode = resolution.record.activationCode
                    )
                    enterAuthenticatedAdministrator(
                        email = resolution.record.email,
                        passwordForSave = passwordForSave,
                        saveLogin = saveLogin,
                        activationCode = resolution.record.activationCode,
                        isSuperAdminAccount = false
                    )
                    onOutcome(AdminPostAuthRoute.ENTER_DASHBOARD)
                }
                is AdminAccessResolution.NeedsActivationOrRequest -> {
                    val req = resolution.existingRequest
                    val phase = when {
                        req?.status == AdminAccountStatus.PENDING -> AdminActivationPhase.PENDING_APPROVAL
                        else -> AdminActivationPhase.NEED_CODE_OR_REQUEST
                    }
                    _isSuperAdmin.value = false
                    _adminActivationState.value = AdminActivationUiState(
                        phase = phase,
                        signedInEmail = normalizedEmail.ifBlank { currentUser.email.orEmpty() },
                        workspaceTitle = req?.workspaceTitle.orEmpty(),
                        issuedCode = resolution.suggestedCode.orEmpty(),
                        errorKey = null
                    )
                    onOutcome(AdminPostAuthRoute.ACTIVATION_GATE)
                }
                is AdminAccessResolution.BlockedStatus -> {
                    settingsManager.clearAdminActivationState()
                    _isSuperAdmin.value = false
                    _adminActivationState.value = AdminActivationUiState(
                        phase = if (resolution.status == AdminAccountStatus.PAUSED) {
                            AdminActivationPhase.BLOCKED_PAUSED
                        } else {
                            AdminActivationPhase.BLOCKED_REVOKED
                        },
                        signedInEmail = normalizedEmail.ifBlank { currentUser.email.orEmpty() },
                        errorKey = resolution.errorKey
                    )
                    onOutcome(AdminPostAuthRoute.ACTIVATION_GATE)
                }
                is AdminAccessResolution.Failed -> {
                    val errKey = when (resolution.error) {
                        AdminActivationError.NETWORK_ERROR -> "auth_network_error"
                        AdminActivationError.EMAIL_MISMATCH -> "admin_unauthorized_email_error"
                        else -> "activation_error_unknown"
                    }
                    _isSuperAdmin.value = false
                    _adminActivationState.value = AdminActivationUiState(
                        phase = AdminActivationPhase.ERROR,
                        signedInEmail = normalizedEmail.ifBlank { currentUser.email.orEmpty() },
                        errorKey = errKey,
                        errorDetail = resolution.details
                    )
                    onOutcome(AdminPostAuthRoute.ACTIVATION_GATE)
                }
            }
        }
    }

    fun submitAdminAccessRequest(workspaceTitle: String) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val email = _signedInUserEmail.value ?: currentUser?.email.orEmpty()
        val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)
        if (currentUser == null || !::cloudSyncManager.isInitialized) {
            _adminActivationState.value = _adminActivationState.value.copy(
                phase = AdminActivationPhase.ERROR,
                errorKey = "activation_error_unknown"
            )
            return
        }
        _adminActivationState.value = _adminActivationState.value.copy(
            phase = AdminActivationPhase.CHECKING,
            signedInEmail = email,
            workspaceTitle = workspaceTitle.trim(),
            errorKey = null,
            errorDetail = null
        )
        viewModelScope.launch {
            cloudSyncManager.submitAdminAccessRequest(workspaceTitle, deviceInfo)
                .onSuccess { req ->
                    _adminActivationState.value = AdminActivationUiState(
                        phase = if (req.status == AdminAccountStatus.APPROVED && req.assignedCode.isNotBlank()) {
                            AdminActivationPhase.NEED_CODE_OR_REQUEST
                        } else {
                            AdminActivationPhase.PENDING_APPROVAL
                        },
                        signedInEmail = req.email,
                        workspaceTitle = req.workspaceTitle,
                        issuedCode = req.assignedCode,
                        errorKey = null
                    )
                }
                .onFailure { err ->
                    val isRevoked = err.message?.contains("REVOKED", ignoreCase = true) == true
                    _adminActivationState.value = _adminActivationState.value.copy(
                        phase = if (isRevoked) AdminActivationPhase.BLOCKED_REVOKED else AdminActivationPhase.ERROR,
                        errorKey = if (isRevoked) "admin_gate_error_revoked" else "activation_error_unknown",
                        errorDetail = if (isRevoked) null else err.localizedMessage
                    )
                }
        }
    }

    fun submitAdminActivationCode(
        rawCode: String,
        saveLogin: Boolean = pendingAdminSaveLogin,
        onOutcome: (AdminPostAuthRoute) -> Unit
    ) {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val email = _signedInUserEmail.value ?: currentUser?.email.orEmpty()
        if (currentUser == null || !::cloudSyncManager.isInitialized) {
            _adminActivationState.value = _adminActivationState.value.copy(
                phase = AdminActivationPhase.ERROR,
                errorKey = "activation_error_unknown"
            )
            return
        }
        val previousPhase = _adminActivationState.value.phase
        _adminActivationState.value = _adminActivationState.value.copy(
            phase = AdminActivationPhase.CHECKING,
            signedInEmail = email,
            errorKey = null,
            errorDetail = null
        )
        viewModelScope.launch {
            when (val res = cloudSyncManager.redeemAdminActivationCode(rawCode)) {
                is AdminCodeRedeemResult.Activated -> {
                    settingsManager.isSavedSuperAdmin = false
                    settingsManager.savedAdminActivationCode = res.record.activationCode
                    _isSuperAdmin.value = false
                    _adminActivationState.value = AdminActivationUiState(
                        phase = AdminActivationPhase.IDLE,
                        signedInEmail = res.record.email,
                        workspaceTitle = res.record.workspaceTitle,
                        issuedCode = res.record.activationCode
                    )
                    enterAuthenticatedAdministrator(
                        email = res.record.email,
                        saveLogin = saveLogin,
                        activationCode = res.record.activationCode,
                        isSuperAdminAccount = false
                    )
                    onOutcome(AdminPostAuthRoute.ENTER_DASHBOARD)
                }
                is AdminCodeRedeemResult.Failed -> {
                    val errKey = when (res.error) {
                        AdminActivationError.INVALID_FORMAT -> "admin_gate_error_invalid_format"
                        AdminActivationError.NOT_FOUND -> "admin_gate_error_not_found"
                        AdminActivationError.EMAIL_MISMATCH -> "admin_gate_error_email_mismatch"
                        AdminActivationError.PAUSED -> "admin_gate_error_paused"
                        AdminActivationError.REVOKED -> "admin_gate_error_revoked"
                        AdminActivationError.ALREADY_CLAIMED -> "admin_gate_error_already_claimed"
                        AdminActivationError.NETWORK_ERROR -> "auth_network_error"
                        AdminActivationError.UNKNOWN -> "activation_error_unknown"
                    }
                    val targetPhase = when (res.error) {
                        AdminActivationError.PAUSED -> AdminActivationPhase.BLOCKED_PAUSED
                        AdminActivationError.REVOKED -> AdminActivationPhase.BLOCKED_REVOKED
                        else -> if (previousPhase == AdminActivationPhase.PENDING_APPROVAL) {
                            AdminActivationPhase.NEED_CODE_OR_REQUEST
                        } else {
                            AdminActivationPhase.NEED_CODE_OR_REQUEST
                        }
                    }
                    _adminActivationState.value = _adminActivationState.value.copy(
                        phase = targetPhase,
                        errorKey = errKey,
                        errorDetail = res.details
                    )
                }
            }
        }
    }

    private suspend fun handleAdminAuthorizationInvalidated(status: AdminAccountStatus) {
        if (currentAccessRole.value != AppAccessRole.ADMINISTRATOR) return
        if (isSuperAdminEmail(_signedInUserEmail.value ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull())) {
            return
        }
        val errKey = if (status == AdminAccountStatus.PAUSED) {
            "admin_gate_error_paused"
        } else {
            "admin_gate_error_revoked"
        }
        settingsManager.clearAdminActivationState()
        settingsManager.savedAccessRole = ""
        withContext(Dispatchers.Main.immediate) {
            _isAdminPasswordSaved.value = false
            _isAdminLoginSaved.value = false
            _isSuperAdmin.value = false
            _adminRevokedNoticeKey.value = errKey
            _adminActivationState.value = AdminActivationUiState(
                phase = if (status == AdminAccountStatus.PAUSED) {
                    AdminActivationPhase.BLOCKED_PAUSED
                } else {
                    AdminActivationPhase.BLOCKED_REVOKED
                },
                signedInEmail = _signedInUserEmail.value.orEmpty(),
                errorKey = errKey
            )
            _currentAccessRole.value = AppAccessRole.UNSELECTED
            reloadProfileSettings(SettingsProfile.ADMIN)
            cloudSyncManager.stopSession(reason = "sub_admin_${status.code.lowercase(Locale.ROOT)}")
        }
    }

    fun approveAdminAccessRequest(applicantUid: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.approveAdminRequest(applicantUid)
                .onSuccess { entry ->
                    _superAdminActionMessage.value = AppStrings.get("super_admin_code_issued_toast", currentLanguage.value)
                    onCodeIssued?.invoke(entry)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun issueManualAdminCode(targetEmail: String, workspaceTitle: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.issueManualAdminActivationCode(targetEmail, workspaceTitle)
                .onSuccess { entry ->
                    _superAdminActionMessage.value = AppStrings.get("super_admin_code_issued_toast", currentLanguage.value)
                    onCodeIssued?.invoke(entry)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun deleteOrRejectAdminRequest(applicantUid: String, deleteEntirely: Boolean) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.revokeOrDeleteAdminRequest(applicantUid, deleteEntirely)
                .onSuccess {
                    _superAdminActionMessage.value = AppStrings.get("super_admin_request_updated_toast", currentLanguage.value)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun setSubAdminStatus(adminUid: String, activationCode: String, status: AdminAccountStatus) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.setSubAdminAccessStatus(adminUid, activationCode, status)
                .onSuccess {
                    val key = when (status) {
                        AdminAccountStatus.ACTIVE -> "super_admin_resumed_toast"
                        AdminAccountStatus.PAUSED -> "super_admin_paused_toast"
                        AdminAccountStatus.REVOKED -> "super_admin_revoked_toast"
                        else -> "super_admin_request_updated_toast"
                    }
                    _superAdminActionMessage.value = AppStrings.get(key, currentLanguage.value)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun rotateSubAdminCode(
        adminUid: String,
        oldCode: String,
        targetEmail: String,
        workspaceTitle: String,
        onRotated: ((AdminActivationCodeEntry) -> Unit)? = null
    ) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.rotateSubAdminActivationCode(adminUid, oldCode, targetEmail, workspaceTitle)
                .onSuccess { entry ->
                    _superAdminActionMessage.value = AppStrings.get("super_admin_code_rotated_toast", currentLanguage.value)
                    onRotated?.invoke(entry)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun setErrorReportStatus(docId: String, status: ErrorReportStatus) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.setErrorReportStatus(docId, status)
                .onSuccess {
                    _superAdminActionMessage.value = AppStrings.get(
                        if (status == ErrorReportStatus.RESOLVED) "super_admin_error_marked_resolved" else "super_admin_error_reopened",
                        currentLanguage.value
                    )
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun setErrorReportGroupStatus(docIds: List<String>, status: ErrorReportStatus) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized || docIds.isEmpty()) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            var anyFailure: Throwable? = null
            for (id in docIds.distinct()) {
                cloudSyncManager.setErrorReportStatus(id, status).onFailure { anyFailure = it }
            }
            if (anyFailure == null) {
                _superAdminActionMessage.value = AppStrings.get(
                    if (status == ErrorReportStatus.RESOLVED) "super_admin_error_marked_resolved" else "super_admin_error_reopened",
                    currentLanguage.value
                )
            } else {
                _superAdminActionMessage.value = anyFailure?.localizedMessage
            }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun deleteErrorReportGroup(docIds: List<String>) {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized || docIds.isEmpty()) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            var anyFailure: Throwable? = null
            for (id in docIds.distinct()) {
                cloudSyncManager.deleteErrorReport(id).onFailure { anyFailure = it }
            }
            if (anyFailure == null) {
                _superAdminActionMessage.value = AppStrings.get("super_admin_error_deleted", currentLanguage.value)
            } else {
                _superAdminActionMessage.value = anyFailure?.localizedMessage
            }
            _isSuperAdminActionLoading.value = false
        }
    }

    fun clearResolvedErrorReports() {
        if (!_isSuperAdmin.value || !::cloudSyncManager.isInitialized) return
        viewModelScope.launch {
            _isSuperAdminActionLoading.value = true
            cloudSyncManager.clearResolvedErrorReports()
                .onSuccess {
                    _superAdminActionMessage.value = AppStrings.get("super_admin_errors_cleared", currentLanguage.value)
                }
                .onFailure { err ->
                    _superAdminActionMessage.value = err.localizedMessage
                }
            _isSuperAdminActionLoading.value = false
        }
    }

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
    private val _recentSearches = MutableStateFlow<List<String>>(settingsManager.recentSearches)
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
    private val _lastUndoAction = MutableStateFlow<UndoAction?>(null)
    val lastUndoAction: StateFlow<UndoAction?> = _lastUndoAction.asStateFlow()

    // In-App Update state (Strict in-app check, download & system install; no external redirects)
    private val _appUpdateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var lastAvailableUpdate: AppUpdateState.UpdateAvailable? = null
    private var lastAutoCheckTimestampMs: Long = 0L

    val allPersonnel: StateFlow<List<Personnel>>
    val trashedPersonnel: StateFlow<List<Personnel>>
    val trashedCount: StateFlow<Int>
    val allLeaves: StateFlow<List<LeaveRecord>>
    val personnelCount: StateFlow<Int>
    val leavesCount: StateFlow<Int>
    val allPermanenceAssignments: StateFlow<List<PermanenceAssignment>>

    private val _selectedAnalyticsYear = MutableStateFlow(settingsManager.selectedAnalyticsYear)
    val selectedAnalyticsYear = _selectedAnalyticsYear.asStateFlow()

    private val _selectedPermanenceYearMonth = MutableStateFlow(
        PermanenceScheduler.defaultActiveYearMonth()
    )
    val selectedPermanenceYearMonth = _selectedPermanenceYearMonth.asStateFlow()

    private val _permanenceCustomOrderIds = MutableStateFlow<List<Long>>(settingsManager.permanenceCustomOrderIds)
    val permanenceCustomOrderIds: StateFlow<List<Long>> = _permanenceCustomOrderIds.asStateFlow()

    private val dayRefreshTrigger = MutableStateFlow(Personnel.toStartOfDay(System.currentTimeMillis()))
    val todayMillis: StateFlow<Long> = dayRefreshTrigger.asStateFlow()

    private val permanenceSyncMutex = Mutex()
    private var lastSyncedPermanenceInputSignature: String? = null
    private var permanenceAutoSyncJob: Job? = null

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
        val next = !isDarkMode.value
        val nextMode = if (next) AppThemeMode.DARK else AppThemeMode.LIGHT
        setThemeMode(nextMode)
    }

    /**
     * Cycles the top-bar theme button across 3 modes:
     * Light Mode -> Dark Mode -> Last Activated Custom Theme -> Light Mode.
     */
    fun cycleTopBarThemeMode() {
        val currentPresetId = selectedThemeEngineId.value
        when {
            currentPresetId.isNotBlank() -> {
                setThemeMode(AppThemeMode.LIGHT)
            }
            !isDarkMode.value -> {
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
        if (mode == AppThemeMode.DARK) {
            isDarkMode.value = true
        } else if (mode == AppThemeMode.LIGHT) {
            isDarkMode.value = false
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

    private fun recordUserAccessEvent(eventType: String, personnelId: Long) {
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

    private val _pinnedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.pinnedNotificationIds)
    val pinnedNotificationIds: StateFlow<Set<String>> = _pinnedNotificationIds.asStateFlow()
    private val _dismissedNotificationIds = MutableStateFlow<Set<String>>(settingsManager.dismissedNotificationIds)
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

    fun exportPdf(context: Context) {
        if (isReadOnlyUser) return
        val list = if (filteredPersonnel.value.isNotEmpty()) filteredPersonnel.value else allPersonnel.value
        val lang = currentLanguage.value
        viewModelScope.launch {
            try {
                val pdfFile = withContext(Dispatchers.IO) {
                    PdfExporter.buildPdfFile(context, list, lang)
                }
                PdfExporter.sharePdfFile(context, pdfFile, lang)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    e.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun resetToSampleData() {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            fun getOffsetDateMillis(daysOffset: Int): Long {
                val c = Calendar.getInstance()
                c.add(Calendar.DAY_OF_YEAR, daysOffset)
                c.set(Calendar.HOUR_OF_DAY, 0)
                c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0)
                c.set(Calendar.MILLISECOND, 0)
                return c.timeInMillis
            }

            val seed = listOf(
                Personnel(
                    fullName = "عبد الرحمن بلقاسمي",
                    fullNameLatin = "Abderrahmane Belkacemi",
                    rank = "ملازم أول - Lieutenant",
                    registrationNumber = "DZ-160492",
                    startDateMillis = getOffsetDateMillis(-7),
                    returnDateMillis = getOffsetDateMillis(3),
                    isReturnedToDuty = false,
                    leaveType = "عطلة سنوية",
                    wilaya = "16 - الجزائر - Alger",
                    notes = "الكتيبة الأولى - السرية الثانية"
                ),
                Personnel(
                    fullName = "محمد الأمين يحياوي",
                    fullNameLatin = "Mohamed El Amine Yahiaoui",
                    rank = "مساعد رئيسي - Adjudant-Major",
                    registrationNumber = "DZ-318920",
                    startDateMillis = getOffsetDateMillis(-4),
                    returnDateMillis = getOffsetDateMillis(6),
                    isReturnedToDuty = false,
                    leaveType = "إجازة",
                    wilaya = "31 - وهران - Oran",
                    notes = "قسم التسيير الإداري"
                ),
                Personnel(
                    fullName = "خالد بن عيسى الدراجي",
                    fullNameLatin = "Khaled Ben Aissa Deradji",
                    rank = "رقيب أول - Sergent-Chef",
                    registrationNumber = "DZ-254100",
                    startDateMillis = getOffsetDateMillis(-10),
                    returnDateMillis = getOffsetDateMillis(0),
                    isReturnedToDuty = false,
                    leaveType = "إجازة قصيرة",
                    wilaya = "25 - قسنطينة - Constantine",
                    notes = "سلاح الإشارة والمواصلات"
                ),
                Personnel(
                    fullName = "ياسين بوجمعة صوالحي",
                    fullNameLatin = "Yacine Boudjemaa Soualhi",
                    rank = "مساعد أول - Adjudant-Chef",
                    registrationNumber = "DZ-057812",
                    startDateMillis = getOffsetDateMillis(-12),
                    returnDateMillis = getOffsetDateMillis(-2),
                    isReturnedToDuty = false,
                    leaveType = "نقاهة",
                    wilaya = "05 - باتنة - Batna",
                    notes = "فصيل الحراسة والتدخل"
                ),
                Personnel(
                    fullName = "حمزة بن زروال الماجري",
                    fullNameLatin = "Hamza Ben Zeroual El Madjri",
                    rank = "عريف أول - Caporal-Chef",
                    registrationNumber = "DZ-194321",
                    startDateMillis = getOffsetDateMillis(-60),
                    returnDateMillis = getOffsetDateMillis(-50),
                    isReturnedToDuty = true,
                    leaveType = "عطلة سنوية",
                    wilaya = "19 - سطيف - Sétif",
                    notes = "الإسناد اللوجيستي (مستحق للإجازة)"
                ),
                Personnel(
                    fullName = "فاروق لعريبي الورتيلاني",
                    fullNameLatin = "Farouk Laribi El Ouartilani",
                    rank = "نقيب - Capitaine",
                    registrationNumber = "DZ-098871",
                    startDateMillis = getOffsetDateMillis(3),
                    returnDateMillis = getOffsetDateMillis(13),
                    isReturnedToDuty = false,
                    leaveType = "إجازة",
                    wilaya = "09 - البليدة - Blida",
                    notes = "قيادة الأركان"
                )
            )
            val prevPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
            val prevPermanenceKeys = repository.getAllPermanenceOnce().map { FirestoreSyncMapper.permanenceDocId(it) }
            cloudSyncManager.markPersonnelDeletedLocally(prevPersonnelIds)
            cloudSyncManager.markPermanenceDeletedLocally(prevPermanenceKeys)
            repository.clearAndReset(seed)
            notifyLocalDataModified()
        }
    }

    fun generateCsvContent(): String {
        fun csvCell(value: String): String = formatCsvCell(value)
        val lang = currentLanguage.value
        val list = allPersonnel.value
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val headers = listOf(
            AppStrings.get("pdf_col_rank", lang),
            AppStrings.get("pdf_col_name", lang),
            AppStrings.get("pdf_col_wilaya", lang),
            AppStrings.get("pdf_col_reg", lang),
            AppStrings.get("pdf_col_start", lang),
            AppStrings.get("pdf_col_return", lang),
            "${AppStrings.get("leave_duration", lang).trimEnd(':', ' ')} (${AppStrings.get("days", lang)})",
            AppStrings.get("status_col_header", lang).trimEnd(':', ' '),
            AppStrings.get("pdf_col_status", lang),
            AppStrings.get("notes_plain", lang)
        )
        sb.append(headers.joinToString(",") { csvCell(it) }).append("\r\n")
        list.forEach { p ->
            val rFormatted = formatRank(p.rank, lang)
            val wFormatted = formatWilaya(p.wilaya, lang, includeCode = false)
            val sFormatted = p.status.getCompactBadgeLabel(lang)
            val cFormatted = p.getCountdownText(lang)
            sb.append(
                listOf(
                    csvCell(rFormatted),
                    csvCell(p.getLocalizedName(lang)),
                    csvCell(wFormatted),
                    csvCell(p.registrationNumber),
                    csvCell(p.formattedStartDate),
                    csvCell(p.formattedReturnDate),
                    p.totalLeaveDays.toString(),
                    csvCell(sFormatted),
                    csvCell(cFormatted),
                    csvCell(p.notes)
                ).joinToString(",")
            ).append("\r\n")
        }
        return sb.toString()
    }

    fun generateJsonContent(): String {
        return FullBackupCodec.exportFullBackupJson(
            personnelList = allPersonnel.value,
            leaveRecords = allLeaves.value,
            stats = stats.value,
            dutyThresholdDays = dutyThresholdDays.value,
            themeMode = currentThemeMode.value,
            themeEngineId = selectedThemeEngineId.value,
            language = currentLanguage.value,
            isDynamicAnimationsEnabled = isDynamicAnimationsEnabled.value,
            isLivingLuxuryMode = isLivingLuxuryMode.value,
            isBiometricEnabled = isBiometricEnabled.value,
            isNoScreenshotEnabled = isNoScreenshotEnabled.value,
            isDriveSyncEnabled = isDriveSyncEnabled.value,
            lastDriveBackupTime = lastDriveBackupTime.value,
            selectedAnalyticsYear = selectedAnalyticsYear.value,
            pinnedNotificationIds = pinnedNotificationIds.value,
            dismissedNotificationIds = dismissedNotificationIds.value,
            recentSearches = recentSearches.value,
            permanenceAssignments = allPermanenceAssignments.value,
            permanenceCustomOrderIds = permanenceCustomOrderIds.value
        )
    }

    fun importPersonnelFromJson(
        jsonString: String,
        replaceAll: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ): Pair<Boolean, String> {
        val lang = currentLanguage.value
        if (isReadOnlyUser) {
            val lockedMsg = AppStrings.get("role_readonly_notice", lang)
            onComplete?.invoke(false, lockedMsg)
            return Pair(false, lockedMsg)
        }
        return try {
            val parsed = FullBackupCodec.parseFullBackupJson(jsonString, replaceAll)
            if (parsed.personnelList.isEmpty() && parsed.leaveRecords.isEmpty()) {
                val emptyMsg = AppStrings.get("import_empty_error", lang)
                onComplete?.invoke(false, emptyMsg)
                return Pair(false, emptyMsg)
            }

            val successMsg = "${AppStrings.get("import_success_prefix", lang)} ${parsed.personnelList.size} ${AppStrings.get("import_records_unit", lang)}"

            viewModelScope.launch {
                try {
                    val importedOrderIds = mutableListOf<Long>()
                    val todayStart = dayRefreshTrigger.value
                    val previousOrderSnapshot = permanenceCustomOrderIds.value
                    withContext(Dispatchers.IO) {
                        permanenceSyncMutex.withLock {
                            val previousPersonnelSnapshot = repository.getAllPersonnelIncludingDeletedOnce()
                            val previousPermanenceSnapshot = repository.getAllPermanenceOnce()
                            _lastUndoAction.value = UndoAction.Imported(
                                previousList = previousPersonnelSnapshot,
                                previousPermanence = previousPermanenceSnapshot,
                                previousCustomOrderIds = previousOrderSnapshot
                            )

                            val existingByReg = if (!replaceAll) {
                                previousPersonnelSnapshot
                                    .sortedBy { it.isDeleted }
                                    .mapNotNull { existing ->
                                        val key = existing.registrationNumber.trim().lowercase(Locale.getDefault())
                                        if (key.isNotBlank()) key to existing else null
                                    }
                                    .toMap()
                            } else {
                                emptyMap()
                            }

                            if (replaceAll) {
                                cloudSyncManager.markPersonnelDeletedLocally(previousPersonnelSnapshot.map { it.id })
                                repository.clearPersonnel()
                            }

                            val oldIdToNewId = mutableMapOf<Long, Long>()
                            val regToNewId = mutableMapOf<String, Long>()
                            val insertedPersonnel = mutableListOf<Personnel>()

                            parsed.personnelList.forEach { p ->
                                val normRegLower = p.registrationNumber.trim().lowercase(Locale.getDefault())
                                val existingMatch = if (!replaceAll && normRegLower.isNotBlank()) {
                                    existingByReg[normRegLower]
                                } else {
                                    null
                                }
                                val resolvedId: Long
                                val savedEntity: Personnel
                                if (existingMatch != null) {
                                    val mergedEntity = p.copy(
                                        id = existingMatch.id,
                                        addedAtMillis = if (p.addedAtMillis > 0L) p.addedAtMillis else existingMatch.addedAtMillis
                                    )
                                    repository.update(mergedEntity)
                                    resolvedId = existingMatch.id
                                    savedEntity = mergedEntity
                                } else {
                                    val entityToInsert = if (replaceAll && p.id > 0L) p else p.copy(id = 0L)
                                    resolvedId = repository.insert(entityToInsert)
                                    savedEntity = entityToInsert.copy(id = resolvedId)
                                }
                                if (p.id > 0L) {
                                    oldIdToNewId[p.id] = resolvedId
                                }
                                if (normRegLower.isNotBlank()) {
                                    regToNewId[normRegLower] = resolvedId
                                }
                                insertedPersonnel.add(savedEntity)
                            }

                            // Restore archived leave records when present, deduplicating by regNo + dates
                            if (parsed.leaveRecords.isNotEmpty()) {
                                parsed.leaveRecords.forEach { leave ->
                                    val mappedPersonnelId = oldIdToNewId[leave.personnelId]
                                        ?: regToNewId[leave.registrationNumber.trim().lowercase(Locale.getDefault())]
                                        ?: leave.personnelId
                                    if (leave.startDateMillis > 0L && leave.returnDateMillis > 0L) {
                                        val existsById = mappedPersonnelId > 0L &&
                                            repository.countExactLeave(mappedPersonnelId, leave.startDateMillis, leave.returnDateMillis) > 0
                                        val existsByReg = leave.registrationNumber.isNotBlank() &&
                                            repository.countExactLeaveByReg(leave.registrationNumber, leave.startDateMillis, leave.returnDateMillis) > 0
                                        if (!existsById && !existsByReg) {
                                            repository.insertLeave(leave.copy(id = 0L, personnelId = mappedPersonnelId))
                                        }
                                    }
                                }
                            }

                            // Ensure current active/completed leaves for imported personnel are recorded when valid
                            insertedPersonnel.forEach { p ->
                                if (p.startDateMillis > 0L && p.returnDateMillis > 0L) {
                                    if (!p.isReturnedToDuty) {
                                        autoRecordLeaveIfNeeded(p)
                                    } else {
                                        markLeaveRecordCompleted(p)
                                    }
                                }
                            }
                            if (replaceAll) {
                                cloudSyncManager.markPermanenceDeletedLocally(
                                    previousPermanenceSnapshot.map { FirestoreSyncMapper.permanenceDocId(it) }
                                )
                                repository.clearAllPermanence()
                            }

                            if (parsed.permanenceAssignments.isNotEmpty()) {
                                val remappedPermanence = parsed.permanenceAssignments.map { pa ->
                                    val mappedId = oldIdToNewId[pa.personnelId] ?: pa.personnelId
                                    pa.copy(id = 0L, personnelId = mappedId)
                                }
                                repository.upsertPermanenceAll(remappedPermanence)
                            }
                            if (parsed.permanenceAssignments.isNotEmpty() || !parsed.settings?.permanenceCustomOrderIds.isNullOrEmpty()) {
                                parsed.settings?.permanenceCustomOrderIds?.forEach { oldId ->
                                    val mapped = oldIdToNewId[oldId] ?: oldId
                                    if (mapped > 0L && mapped !in importedOrderIds) {
                                        importedOrderIds += mapped
                                    }
                                }
                            }

                            if (parsed.permanenceAssignments.isNotEmpty()) {
                                val activePostImport = repository.getAllPersonnelIncludingDeletedOnce().filter { !it.isDeleted }
                                val leavesPostImport = repository.getAllLeavesOnce()
                                val effectiveOrder = if (replaceAll && importedOrderIds.isNotEmpty()) importedOrderIds else previousOrderSnapshot
                                lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                                    personnelSnapshot = activePostImport,
                                    leavesSnapshot = leavesPostImport,
                                    orderSnapshot = effectiveOrder,
                                    todayStart = todayStart
                                )
                            }
                        }
                    }
                    if (replaceAll && importedOrderIds.isNotEmpty()) {
                        settingsManager.permanenceCustomOrderIds = importedOrderIds
                        _permanenceCustomOrderIds.value = importedOrderIds
                    }

                    // Restore app settings on full-replace import when included in backup
                    if (replaceAll) {
                        parsed.settings?.let { s ->
                            s.dutyThresholdDays?.let { setDutyThreshold(it) }
                            s.themeEngineId?.takeIf { it.isNotBlank() }?.let { setThemeEngine(it) }
                                ?: s.themeMode?.let { setThemeMode(AppThemeMode.fromCode(it)) }
                            s.language?.let { setLanguage(AppLanguage.fromCode(it)) }
                            s.isDynamicAnimationsEnabled?.let { setDynamicAnimationsEnabled(it) }
                            s.isLivingLuxuryMode?.let { setLivingLuxuryMode(it) }
                            s.isBiometricEnabled?.let { setBiometricLock(it) }
                            s.isNoScreenshotEnabled?.let { setNoScreenshotEnabled(it) }
                            s.isDriveSyncEnabled?.let { setDriveSyncEnabled(it) }
                            s.lastDriveBackupTime?.takeIf { it > 0L }?.let { updateLastDriveBackup(it) }
                            s.selectedAnalyticsYear?.let { setAnalyticsYear(it) }
                            s.pinnedNotificationIds?.let {
                                _pinnedNotificationIds.value = it
                                settingsManager.pinnedNotificationIds = it
                            }
                            s.dismissedNotificationIds?.let {
                                _dismissedNotificationIds.value = it
                                settingsManager.dismissedNotificationIds = it
                            }
                            s.recentSearches?.let {
                                settingsManager.recentSearches = it
                                _recentSearches.value = it
                            }
                        }
                    }
                    notifyLocalDataModified()
                    onComplete?.invoke(true, successMsg)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    val errMsg = "${AppStrings.get("import_json_error", lang)} ${e.localizedMessage ?: AppStrings.get("import_invalid_data", lang)}"
                    onComplete?.invoke(false, errMsg)
                }
            }

            Pair(true, successMsg)
        } catch (e: Exception) {
            val errMsg = "${AppStrings.get("import_json_error", lang)} ${e.localizedMessage ?: AppStrings.get("import_invalid_data", lang)}"
            onComplete?.invoke(false, errMsg)
            Pair(false, errMsg)
        }
    }

    // ==========================================
    // Room Local Database Management Functions
    // ==========================================

    private suspend fun autoRecordLeaveIfNeeded(person: Personnel) {
        val existsForId = if (person.id > 0L) {
            repository.countExactLeave(person.id, person.startDateMillis, person.returnDateMillis) > 0
        } else {
            false
        }
        val existsForReg = repository.countExactLeaveByReg(
            person.registrationNumber,
            person.startDateMillis,
            person.returnDateMillis
        ) > 0
        if (!existsForId && !existsForReg) {
            val lang = currentLanguage.value
            val record = LeaveRecord(
                personnelId = person.id,
                personnelName = person.fullName.ifBlank { person.fullNameLatin },
                personnelNameLatin = person.fullNameLatin,
                rank = person.rank,
                registrationNumber = person.registrationNumber,
                leaveType = person.leaveType,
                startDateMillis = person.startDateMillis,
                returnDateMillis = person.returnDateMillis,
                durationDays = person.totalLeaveDays,
                statusText = person.status.getCompactBadgeLabel(lang),
                destinationWilaya = person.wilaya,
                notes = person.notes
            )
            repository.insertLeave(record)
        }
    }

    private suspend fun syncLeaveRecordForEditedPersonnel(previous: Personnel?, entity: Personnel) {
        val lang = currentLanguage.value
        val completedLabel = when (lang) {
            AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
            AppLanguage.FRENCH -> "Terminé (Repris le service)"
            AppLanguage.ENGLISH -> "Completed (Returned to duty)"
            AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
        }
        val statusLabel = if (entity.isReturnedToDuty) {
            completedLabel
        } else {
            entity.status.getCompactBadgeLabel(lang)
        }

        if (previous != null) {
            val matching = repository.findMatchingLeave(
                entity.id,
                previous.registrationNumber,
                previous.startDateMillis,
                previous.returnDateMillis
            ) ?: repository.findMatchingLeave(
                entity.id,
                entity.registrationNumber,
                previous.startDateMillis,
                previous.returnDateMillis
            )
            if (matching != null) {
                repository.updateLeave(
                    matching.copy(
                        personnelId = entity.id,
                        personnelName = entity.fullName.ifBlank { entity.fullNameLatin },
                        personnelNameLatin = entity.fullNameLatin,
                        rank = entity.rank,
                        registrationNumber = entity.registrationNumber,
                        leaveType = entity.leaveType,
                        startDateMillis = entity.startDateMillis,
                        returnDateMillis = entity.returnDateMillis,
                        durationDays = entity.totalLeaveDays,
                        statusText = statusLabel,
                        destinationWilaya = entity.wilaya,
                        notes = entity.notes
                    )
                )
                return
            }
        }

        if (entity.startDateMillis <= 0L || entity.returnDateMillis <= 0L) {
            return
        }
        if (!entity.isReturnedToDuty) {
            autoRecordLeaveIfNeeded(entity)
        } else {
            markLeaveRecordCompleted(entity)
        }
    }

    private suspend fun markLeaveRecordCompleted(person: Personnel) {
        if (person.startDateMillis <= 0L || person.returnDateMillis <= 0L) return
        val completedLabel = when (currentLanguage.value) {
            AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
            AppLanguage.FRENCH -> "Terminé (Repris le service)"
            AppLanguage.ENGLISH -> "Completed (Returned to duty)"
            AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
        }
        val exists = repository.countExactLeave(person.id, person.startDateMillis, person.returnDateMillis) > 0
        if (exists) {
            repository.updateLeaveStatus(
                person.id,
                person.startDateMillis,
                person.returnDateMillis,
                completedLabel
            )
        } else {
            val existsByReg = repository.countExactLeaveByReg(
                person.registrationNumber,
                person.startDateMillis,
                person.returnDateMillis
            ) > 0
            if (!existsByReg) {
                repository.insertLeave(
                    LeaveRecord(
                        personnelId = person.id,
                        personnelName = person.fullName.ifBlank { person.fullNameLatin },
                        personnelNameLatin = person.fullNameLatin,
                        rank = person.rank,
                        registrationNumber = person.registrationNumber,
                        leaveType = person.leaveType,
                        startDateMillis = person.startDateMillis,
                        returnDateMillis = person.returnDateMillis,
                        durationDays = person.totalLeaveDays,
                        statusText = completedLabel,
                        destinationWilaya = person.wilaya,
                        notes = person.notes
                    )
                )
            }
        }
    }

    fun deletePersonnelFromRoom(personnel: Personnel) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            cloudSyncManager.markPersonnelDeletedLocally(personnel.id)
            repository.delete(personnel)
            notifyLocalDataModified()
        }
    }

    fun clearAllRoomData() {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    val prevPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
                    val prevPermanenceKeys = repository.getAllPermanenceOnce()
                        .map { FirestoreSyncMapper.permanenceDocId(it) }
                    cloudSyncManager.markPersonnelDeletedLocally(prevPersonnelIds)
                    cloudSyncManager.markPermanenceDeletedLocally(prevPermanenceKeys)
                    // Clear personnel and permanence tables; leave records are permanent and can NEVER be deleted
                    repository.clearPersonnel()
                    repository.clearAllPermanence()
                    lastSyncedPermanenceInputSignature = null
                }
            }
            settingsManager.permanenceCustomOrderIds = emptyList()
            _permanenceCustomOrderIds.value = emptyList()
            notifyLocalDataModified()
        }
    }

    // ==========================================
    // In-App GitHub Update & System Installer
    // ==========================================

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
        val current = _appUpdateState.value
        if (current is AppUpdateState.Idle || current is AppUpdateState.Error) {
            checkForAppUpdate(manual = true)
        }
    }

    fun checkForAppUpdate(manual: Boolean = true) {
        val current = _appUpdateState.value
        if (current is AppUpdateState.Downloading || current is AppUpdateState.ReadyToInstall) {
            if (manual) _showUpdateDialog.value = true
            return
        }

        val now = System.currentTimeMillis()
        if (!manual) {
            if (current is AppUpdateState.Checking || updateCheckJob?.isActive == true) return
            if (now - lastAutoCheckTimestampMs < 15_000L) return
            lastAutoCheckTimestampMs = now
        } else {
            updateCheckJob?.cancel()
            _showUpdateDialog.value = true
            _appUpdateState.value = AppUpdateState.Checking
        }

        updateCheckJob = viewModelScope.launch {
            val activeJob = coroutineContext[Job]
            val result = AppUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            if (updateCheckJob !== activeJob) return@launch
            val latestState = _appUpdateState.value
            if (latestState is AppUpdateState.Downloading || latestState is AppUpdateState.ReadyToInstall) {
                return@launch
            }
            if (result is AppUpdateState.UpdateAvailable) {
                lastAvailableUpdate = result
                _appUpdateState.value = result
            } else if (manual) {
                if (result is AppUpdateState.UpToDate) {
                    lastAvailableUpdate = null
                }
                _appUpdateState.value = result
            } else if (result is AppUpdateState.UpToDate) {
                lastAvailableUpdate = null
                _appUpdateState.value = result
            }
        }
    }

    fun startAppUpdateDownload() {
        val available = (_appUpdateState.value as? AppUpdateState.UpdateAvailable)
            ?: lastAvailableUpdate
            ?: return

        updateDownloadJob?.cancel()
        _appUpdateState.value = AppUpdateState.Downloading(
            versionName = available.versionName,
            downloadedBytes = 0L,
            totalBytes = available.fileSizeBytes,
            progress = 0f
        )

        val app = getApplication<Application>()
        updateDownloadJob = viewModelScope.launch {
            val result = AppUpdateManager.downloadApkInApp(
                context = app,
                downloadUrl = available.downloadUrl,
                versionName = available.versionName,
                expectedSizeBytes = available.fileSizeBytes,
                onProgress = { downloaded, total, progress ->
                    _appUpdateState.value = AppUpdateState.Downloading(
                        versionName = available.versionName,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        progress = progress
                    )
                }
            )
            result.fold(
                onSuccess = { apkFile ->
                    if (!AppUpdateManager.verifyApkSignatureMatchesCurrentApp(app, apkFile)) {
                        runCatching { apkFile.delete() }
                            .onFailure { err ->
                                if (BuildConfig.DEBUG) android.util.Log.w("PersonnelViewModel", "Failed to delete invalid APK: ${err::class.java.simpleName}")
                            }
                        _appUpdateState.value = AppUpdateState.Error(messageKey = "update_signature_mismatch")
                        return@fold
                    }
                    val needsPerm = !AppUpdateManager.canInstallPackages(app)
                    _appUpdateState.value = AppUpdateState.ReadyToInstall(
                        versionName = available.versionName,
                        apkFile = apkFile,
                        requiresPermission = needsPerm
                    )
                    if (!needsPerm) {
                        installDownloadedApk()
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _appUpdateState.value = AppUpdateState.Error(
                        messageKey = "update_download_failed",
                        detail = error.localizedMessage
                    )
                }
            )
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _appUpdateState.value = lastAvailableUpdate ?: AppUpdateState.Idle
        if (_appUpdateState.value is AppUpdateState.Idle) {
            _showUpdateDialog.value = false
        }
    }

    fun installDownloadedApk() {
        val ready = _appUpdateState.value as? AppUpdateState.ReadyToInstall ?: return
        val app = getApplication<Application>()
        when (AppUpdateManager.launchSystemPackageInstaller(app, ready.apkFile)) {
            InstallLaunchResult.LAUNCHED_SYSTEM_INSTALLER -> {
                _appUpdateState.value = ready.copy(requiresPermission = false)
            }
            InstallLaunchResult.PERMISSION_REQUIRED -> {
                _appUpdateState.value = ready.copy(requiresPermission = true)
                AppUpdateManager.openInstallPermissionSettings(app)
            }
            InstallLaunchResult.SIGNATURE_MISMATCH -> {
                _appUpdateState.value = AppUpdateState.Error(messageKey = "update_signature_mismatch")
            }
            InstallLaunchResult.FAILED -> {
                _appUpdateState.value = AppUpdateState.Error(messageKey = "update_install_failed")
            }
        }
    }

    fun refreshInstallPermissionState() {
        val ready = _appUpdateState.value as? AppUpdateState.ReadyToInstall ?: return
        val app = getApplication<Application>()
        if (ready.requiresPermission && AppUpdateManager.canInstallPackages(app)) {
            _appUpdateState.value = ready.copy(requiresPermission = false)
            installDownloadedApk()
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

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

    private val _isPermanenceRefreshing = MutableStateFlow(false)
    val isPermanenceRefreshing: StateFlow<Boolean> = _isPermanenceRefreshing.asStateFlow()

    fun selectPermanenceMonth(yearMonth: String) {
        _selectedPermanenceYearMonth.value = PermanenceScheduler.clampToMinStartMonth(yearMonth)
    }

    fun shiftPermanenceMonth(deltaMonths: Int) {
        val shifted = PermanenceScheduler.shiftYearMonth(
            selectedPermanenceYearMonth.value,
            deltaMonths
        )
        _selectedPermanenceYearMonth.value = PermanenceScheduler.clampToMinStartMonth(shifted)
    }

    fun resetPermanenceToCurrentMonth() {
        _selectedPermanenceYearMonth.value = PermanenceScheduler.defaultActiveYearMonth(dayRefreshTrigger.value)
    }

    fun isPermanenceMonthSealedOrBeforeStart(
        yearMonth: String = selectedPermanenceYearMonth.value,
        todayStart: Long = dayRefreshTrigger.value
    ): Boolean {
        return PermanenceScheduler.isBeforeStartMonth(yearMonth) ||
            PermanenceScheduler.isArchivedMonth(yearMonth, todayStart)
    }

    private fun buildPermanenceInputSignature(
        personnelSnapshot: List<Personnel>,
        leavesSnapshot: List<LeaveRecord>,
        orderSnapshot: List<Long>,
        todayStart: Long
    ): String {
        val eligiblePart = personnelSnapshot
            .filter { PermanenceScheduler.isEligibleForPermanence(it) }
            .sortedBy { it.id }
            .joinToString(";") {
                "${it.id}:${it.rank}:${it.isDeleted}"
            }
        val orderPart = orderSnapshot.joinToString(",")
        val activeMonthPart = PermanenceScheduler.currentYearMonth(todayStart)
        return "$eligiblePart|$orderPart|$activeMonthPart"
    }

    private fun triggerAutoPermanenceSync(forceRegenerate: Boolean = false) {
        if (isReadOnlyUser) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                autoSyncUnarchivedPermanenceSync(
                    personnelSnapshot = repository.allPersonnel.first(),
                    leavesSnapshot = repository.allLeaves.first(),
                    orderSnapshot = permanenceCustomOrderIds.value,
                    todayStart = dayRefreshTrigger.value,
                    forceRegenerateUnarchived = forceRegenerate,
                    refreshInputsInsideLock = true
                )
            }
        }
    }

    private suspend fun autoSyncUnarchivedPermanenceSync(
        personnelSnapshot: List<Personnel>,
        leavesSnapshot: List<LeaveRecord>,
        orderSnapshot: List<Long>,
        todayStart: Long,
        forceRegenerateUnarchived: Boolean,
        refreshInputsInsideLock: Boolean = false
    ) {
        var dataChanged = false
        permanenceSyncMutex.withLock {
            if (isReadOnlyUser) return@withLock
            if (!forceRegenerateUnarchived &&
                ::cloudSyncManager.isInitialized &&
                cloudSyncManager.isInitialCloudSyncPendingForAutoGen()
            ) {
                return@withLock
            }
            val effectivePersonnel = if (refreshInputsInsideLock) repository.allPersonnel.first() else personnelSnapshot
            val effectiveLeaves = if (refreshInputsInsideLock) repository.allLeaves.first() else leavesSnapshot
            val effectiveOrder = if (refreshInputsInsideLock) permanenceCustomOrderIds.value else orderSnapshot
            val effectiveTodayStart = if (refreshInputsInsideLock) dayRefreshTrigger.value else todayStart
            if (sealCompletedPastMonthsUnlockedSync(
                    todayMillisSnapshot = effectiveTodayStart,
                    personnelSnapshotOverride = effectivePersonnel,
                    leavesSnapshotOverride = effectiveLeaves,
                    orderSnapshotOverride = effectiveOrder
                )
            ) {
                dataChanged = true
            }

            val eligiblePersonnel = effectivePersonnel.filter { PermanenceScheduler.isEligibleForPermanence(it) }
            val signature = buildPermanenceInputSignature(effectivePersonnel, effectiveLeaves, effectiveOrder, effectiveTodayStart)

            val activeStartYm = PermanenceScheduler.defaultActiveYearMonth(effectiveTodayStart)
            val selectedYm = selectedPermanenceYearMonth.value
            var allHistory = repository.getAllPermanenceOnce()

            val targetMonths = buildSet {
                add(activeStartYm)
                if (!PermanenceScheduler.isBeforeStartMonth(selectedYm) &&
                    !PermanenceScheduler.isArchivedMonth(selectedYm, effectiveTodayStart)
                ) {
                    add(selectedYm)
                }
                allHistory.map { it.yearMonth }.forEach { ym ->
                    if (!PermanenceScheduler.isBeforeStartMonth(ym) &&
                        !PermanenceScheduler.isArchivedMonth(ym, effectiveTodayStart)
                    ) {
                        add(ym)
                    }
                }
            }.sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

            if (eligiblePersonnel.isEmpty()) {
                // Only clean empty/stale unlocked rows if explicitly requested; otherwise leave saved assignments untouched
                if (forceRegenerateUnarchived) {
                    for (ym in targetMonths) {
                        if (allHistory.any { it.yearMonth == ym && !it.isLocked }) {
                            val lockedOnly = allHistory.filter { it.yearMonth == ym && it.isLocked }
                            repository.replaceMonthPermanence(ym, lockedOnly)
                            allHistory = allHistory.filter { it.yearMonth != ym } + lockedOnly
                            dataChanged = true
                        }
                    }
                }
                lastSyncedPermanenceInputSignature = signature
                return@withLock
            }

            // Ensure preceding unarchived/past chain up to the first target month exists (only generates empty months)
            val firstTargetPrev = PermanenceScheduler.shiftYearMonth(targetMonths.first(), -1)
            if (!PermanenceScheduler.isBeforeStartMonth(firstTargetPrev)) {
                if (ensureChainGeneratedThroughUnlockedSync(
                        targetYearMonth = firstTargetPrev,
                        todayMillisSnapshot = effectiveTodayStart,
                        personnelSnapshotOverride = effectivePersonnel,
                        leavesSnapshotOverride = effectiveLeaves,
                        orderSnapshotOverride = effectiveOrder
                    )
                ) {
                    dataChanged = true
                }
                allHistory = repository.getAllPermanenceOnce()
            }

            for (ym in targetMonths) {
                val existingForYm = allHistory.filter { it.yearMonth == ym }
                if (existingForYm.isEmpty() || forceRegenerateUnarchived) {
                    // Only initialize genuinely empty months or explicitly forced regenerations.
                    // Background updates (personnel edits, settings sync, app restarts) NEVER wipe saved schedules.
                    val lockedRows = existingForYm.filter { row ->
                        row.isLocked && row.personnelId > 0L
                    }
                    val generated = PermanenceScheduler.generateSchedule(
                        yearMonth = ym,
                        allPersonnel = effectivePersonnel,
                        allLeaves = effectiveLeaves,
                        existingMonthAssignments = if (forceRegenerateUnarchived) existingForYm else lockedRows,
                        historicalAssignments = allHistory,
                        preserveLocked = true,
                        todayMillis = effectiveTodayStart,
                        customOrderIds = effectiveOrder,
                        freezeElapsedBeforeToday = existingForYm.isNotEmpty()
                    )
                    if (generated.isNotEmpty() || lockedRows.isNotEmpty() || existingForYm.isNotEmpty()) {
                        val beforeShape = existingForYm.map { Triple(it.dayOfMonth, it.personnelId, it.isLocked) }
                        val afterShape = generated.map { Triple(it.dayOfMonth, it.personnelId, it.isLocked) }
                        if (beforeShape != afterShape) {
                            repository.replaceMonthPermanence(ym, generated)
                            allHistory = allHistory.filter { it.yearMonth != ym } + generated
                            dataChanged = true
                        }
                    }
                } else {
                    // Existing saved month: auto-remove and replace conflicting unlocked upcoming/today weekdays ONLY.
                    // Elapsed past days, weekends (manual-only), and locked days (`isLocked == true`) are never altered.
                    val resolved = PermanenceScheduler.resolveUnlockedWeekdayConflicts(
                        yearMonth = ym,
                        existingMonthAssignments = existingForYm,
                        allPersonnel = effectivePersonnel,
                        allLeaves = effectiveLeaves,
                        historicalAssignments = allHistory,
                        todayMillis = effectiveTodayStart,
                        customOrderIds = effectiveOrder
                    )
                    if (resolved != null) {
                        repository.replaceMonthPermanence(ym, resolved)
                        allHistory = allHistory.filter { it.yearMonth != ym } + resolved
                        dataChanged = true
                    }
                }
            }

            lastSyncedPermanenceInputSignature = signature
        }
        if (dataChanged && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            notifyLocalPermanenceModified(immediate = false)
        }
    }

    fun sealCompletedPastPermanenceMonths(
        todayMillisSnapshot: Long = dayRefreshTrigger.value,
        onComplete: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val modified = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    if (isReadOnlyUser) false else sealCompletedPastMonthsUnlockedSync(todayMillisSnapshot)
                }
            }
            if (modified && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
                notifyLocalPermanenceModified(immediate = false)
            }
            onComplete?.invoke()
        }
    }

    private suspend fun ensureChainGeneratedThroughUnlockedSync(
        targetYearMonth: String,
        todayMillisSnapshot: Long,
        personnelSnapshotOverride: List<Personnel>? = null,
        leavesSnapshotOverride: List<LeaveRecord>? = null,
        orderSnapshotOverride: List<Long>? = null
    ): Boolean {
        if (PermanenceScheduler.isBeforeStartMonth(targetYearMonth)) return false
        val monthsNeeded = PermanenceScheduler.monthsBetweenInclusive(
            PermanenceScheduler.PERMANENCE_START_YEAR_MONTH,
            targetYearMonth
        )
        if (monthsNeeded.isEmpty()) return false

        val personnelSnapshot = personnelSnapshotOverride ?: allPersonnel.value.ifEmpty { repository.allPersonnel.first() }
        if (personnelSnapshot.none { PermanenceScheduler.isEligibleForPermanence(it) }) return false
        val leavesSnapshot = leavesSnapshotOverride ?: allLeaves.value.ifEmpty { repository.allLeaves.first() }
        val orderSnapshot = orderSnapshotOverride ?: permanenceCustomOrderIds.value
        val currentYm = PermanenceScheduler.currentYearMonth(todayMillisSnapshot)
        val now = System.currentTimeMillis()

        var modified = false
        var history = repository.getAllPermanenceOnce()
        for (ym in monthsNeeded) {
            val existingForYm = history.filter { it.yearMonth == ym }
            val isArchived = PermanenceScheduler.compareYearMonths(ym, currentYm) < 0
            if (existingForYm.isEmpty()) {
                val generated = PermanenceScheduler.generateSchedule(
                    yearMonth = ym,
                    allPersonnel = personnelSnapshot,
                    allLeaves = leavesSnapshot,
                    existingMonthAssignments = emptyList(),
                    historicalAssignments = history,
                    preserveLocked = true,
                    todayMillis = todayMillisSnapshot,
                    customOrderIds = orderSnapshot
                ).let { rows ->
                    if (isArchived) rows.map { it.copy(isLocked = true, updatedAtMillis = now) } else rows
                }
                if (generated.isNotEmpty()) {
                    repository.replaceMonthPermanence(ym, generated)
                    history = history.filter { it.yearMonth != ym } + generated
                    modified = true
                }
            } else if (!isArchived) {
                // Heal cross-month Fri 1 / Sat 2 weekend carry if prior month's Thu 31/Fri 30 changed
                val prevYm = PermanenceScheduler.shiftYearMonth(ym, -1)
                val prevRows = history.filter { it.yearMonth == prevYm && it.isWeekendDay && it.weekendGroupId.isNotBlank() }
                if (prevRows.isNotEmpty()) {
                    val prevByGroup = prevRows.groupBy { it.weekendGroupId }
                    var changed = false
                    val synced = existingForYm.map { row ->
                        if (!row.isLocked &&
                            row.isWeekendDay &&
                            row.dayOfMonth <= 2 &&
                            row.dateMillis >= todayMillisSnapshot &&
                            row.weekendGroupId.isNotBlank()
                        ) {
                            val expectedPid = prevByGroup[row.weekendGroupId]?.firstOrNull()?.personnelId
                            if (expectedPid != null && expectedPid != row.personnelId) {
                                changed = true
                                row.copy(personnelId = expectedPid, updatedAtMillis = now)
                            } else row
                        } else row
                    }
                    if (changed) {
                        repository.replaceMonthPermanence(ym, synced)
                        history = history.filter { it.yearMonth != ym } + synced
                        modified = true
                    }
                }
            }
        }
        return modified
    }

    private suspend fun sealCompletedPastMonthsUnlockedSync(
        todayMillisSnapshot: Long,
        personnelSnapshotOverride: List<Personnel>? = null,
        leavesSnapshotOverride: List<LeaveRecord>? = null,
        orderSnapshotOverride: List<Long>? = null
    ): Boolean {
        val deletedOld = repository.deletePermanenceBeforeStartMonth(PermanenceScheduler.PERMANENCE_START_YEAR_MONTH)

        val currentYm = PermanenceScheduler.currentYearMonth(todayMillisSnapshot)
        if (PermanenceScheduler.compareYearMonths(currentYm, PermanenceScheduler.PERMANENCE_START_YEAR_MONTH) <= 0) {
            return deletedOld
        }

        // Lock all existing rows of completed past months forever
        val sealedInitial = repository.sealPastPermanenceMonths(currentYm)

        if (::cloudSyncManager.isInitialized && cloudSyncManager.isInitialCloudSyncPendingForAutoGen()) {
            return deletedOld || sealedInitial
        }

        // When a new month enters, record & permanently seal any completed month since Dec 2026
        val prevYm = PermanenceScheduler.shiftYearMonth(currentYm, -1)
        val generated = ensureChainGeneratedThroughUnlockedSync(
            targetYearMonth = prevYm,
            todayMillisSnapshot = todayMillisSnapshot,
            personnelSnapshotOverride = personnelSnapshotOverride,
            leavesSnapshotOverride = leavesSnapshotOverride,
            orderSnapshotOverride = orderSnapshotOverride
        )
        val sealedAfter = repository.sealPastPermanenceMonths(currentYm)
        return deletedOld || sealedInitial || generated || sealedAfter
    }

    fun updatePermanenceCustomOrder(
        orderedIds: List<Long>,
        regenerateCurrentMonth: Boolean = true,
        preserveLocked: Boolean = true,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (isReadOnlyUser) {
            onComplete?.invoke(false)
            return
        }
        val cleanIds = orderedIds.distinct().filter { it > 0L }
        settingsManager.permanenceCustomOrderIds = cleanIds
        _permanenceCustomOrderIds.value = cleanIds
        notifyLocalSettingsModified(immediate = true)
        val activeMonth = selectedPermanenceYearMonth.value
        if (regenerateCurrentMonth && !isPermanenceMonthSealedOrBeforeStart(activeMonth)) {
            regeneratePermanenceMonth(preserveLocked = preserveLocked, onComplete = onComplete)
        } else {
            onComplete?.invoke(true)
        }
    }

    fun ensurePermanenceMonthGenerated(yearMonth: String = selectedPermanenceYearMonth.value) {
        if (isReadOnlyUser) return
        val todayStart = dayRefreshTrigger.value
        viewModelScope.launch {
            val modified = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    if (::cloudSyncManager.isInitialized && cloudSyncManager.isInitialCloudSyncPendingForAutoGen()) {
                        return@withLock false
                    }
                    var changed = sealCompletedPastMonthsUnlockedSync(todayStart)
                    if (PermanenceScheduler.isBeforeStartMonth(yearMonth)) return@withLock changed
                    if (ensureChainGeneratedThroughUnlockedSync(yearMonth, todayStart)) {
                        changed = true
                    }
                    val isArchived = PermanenceScheduler.isArchivedMonth(yearMonth, todayStart)
                    if (isArchived && repository.sealPastPermanenceMonths(PermanenceScheduler.currentYearMonth(todayStart))) {
                        changed = true
                    }
                    changed
                }
            }
            if (modified && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
                notifyLocalPermanenceModified(immediate = false)
            }
        }
    }

    /**
     * Pull-to-refresh action on Permanence screen: strictly recalculates upcoming unlocked slots
     * using [permanenceCustomOrderIds] while preserving locked days (`isLocked == true`)
     * and already-elapsed days in the active month (`< todayStart`), then syncs to cloud immediately.
     */
    fun pullToRefreshPermanenceByOrder(onComplete: (Boolean) -> Unit = {}) {
        val yearMonth = selectedPermanenceYearMonth.value
        val todayStart = dayRefreshTrigger.value
        if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
            onComplete(false)
            return
        }
        if (_isPermanenceRefreshing.value) {
            onComplete(false)
            return
        }
        _isPermanenceRefreshing.value = true
        val orderSnapshot = settingsManager.permanenceCustomOrderIds.ifEmpty { permanenceCustomOrderIds.value }
        if (permanenceCustomOrderIds.value != orderSnapshot) {
            _permanenceCustomOrderIds.value = orderSnapshot
        }
        viewModelScope.launch {
            var success = false
            try {
                success = withContext(Dispatchers.IO) {
                    permanenceSyncMutex.withLock {
                        sealCompletedPastMonthsUnlockedSync(todayStart)
                        val prevYm = PermanenceScheduler.shiftYearMonth(yearMonth, -1)
                        if (!PermanenceScheduler.isBeforeStartMonth(prevYm)) {
                            ensureChainGeneratedThroughUnlockedSync(prevYm, todayStart)
                        }

                        val personnelSnapshot = repository.allPersonnel.first()
                        val leavesSnapshot = repository.allLeaves.first()
                        var allHistory = repository.getAllPermanenceOnce()
                        val existing = allHistory.filter { it.yearMonth == yearMonth }
                        val generated = PermanenceScheduler.generateSchedule(
                            yearMonth = yearMonth,
                            allPersonnel = personnelSnapshot,
                            allLeaves = leavesSnapshot,
                            existingMonthAssignments = existing,
                            historicalAssignments = allHistory,
                            preserveLocked = true,
                            todayMillis = todayStart,
                            customOrderIds = orderSnapshot,
                            freezeElapsedBeforeToday = true
                        )
                        if (generated.isNotEmpty()) {
                            repository.replaceMonthPermanence(yearMonth, generated)
                            allHistory = allHistory.filter { it.yearMonth != yearMonth } + generated
                        }

                        val futureMonths = allHistory
                            .map { it.yearMonth }
                            .distinct()
                            .filter { ym ->
                                PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                                    !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                            }
                            .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                        for (futureYm in futureMonths) {
                            val futureExisting = allHistory.filter { it.yearMonth == futureYm }
                            val futureGen = PermanenceScheduler.generateSchedule(
                                yearMonth = futureYm,
                                allPersonnel = personnelSnapshot,
                                allLeaves = leavesSnapshot,
                                existingMonthAssignments = futureExisting,
                                historicalAssignments = allHistory,
                                preserveLocked = true,
                                todayMillis = todayStart,
                                customOrderIds = orderSnapshot,
                                freezeElapsedBeforeToday = true
                            )
                            if (futureGen.isNotEmpty()) {
                                repository.replaceMonthPermanence(futureYm, futureGen)
                                allHistory = allHistory.filter { it.yearMonth != futureYm } + futureGen
                            }
                        }

                        lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                            personnelSnapshot,
                            leavesSnapshot,
                            orderSnapshot,
                            todayStart
                        )
                        generated.isNotEmpty()
                    }
                }
                if (success) {
                    notifyLocalPermanenceModified(immediate = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                success = false
            } finally {
                _isPermanenceRefreshing.value = false
            }
            onComplete(success)
        }
    }

    fun regeneratePermanenceMonth(
        preserveLocked: Boolean = true,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val yearMonth = selectedPermanenceYearMonth.value
        val todayStart = dayRefreshTrigger.value
        if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
            onComplete?.invoke(false)
            return
        }
        val orderSnapshot = permanenceCustomOrderIds.value
        viewModelScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    permanenceSyncMutex.withLock {
                        sealCompletedPastMonthsUnlockedSync(todayStart)
                        val prevYm = PermanenceScheduler.shiftYearMonth(yearMonth, -1)
                        if (!PermanenceScheduler.isBeforeStartMonth(prevYm)) {
                            ensureChainGeneratedThroughUnlockedSync(prevYm, todayStart)
                        }

                        val personnelSnapshot = repository.allPersonnel.first()
                        val leavesSnapshot = repository.allLeaves.first()
                        var allHistory = repository.getAllPermanenceOnce()
                        val existing = allHistory.filter { it.yearMonth == yearMonth }
                        // Locked days AND archived/elapsed days NEVER change under any circumstance.
                        val effectivePreserveLocked = true
                        val generated = PermanenceScheduler.generateSchedule(
                            yearMonth = yearMonth,
                            allPersonnel = personnelSnapshot,
                            allLeaves = leavesSnapshot,
                            existingMonthAssignments = existing,
                            historicalAssignments = allHistory,
                            preserveLocked = effectivePreserveLocked,
                            todayMillis = todayStart,
                            customOrderIds = orderSnapshot,
                            freezeElapsedBeforeToday = true
                        )
                        repository.replaceMonthPermanence(yearMonth, generated)
                        allHistory = allHistory.filter { it.yearMonth != yearMonth } + generated

                        // Keep any already-saved subsequent unarchived months chained smoothly from `yearMonth`
                        val futureMonths = allHistory
                            .map { it.yearMonth }
                            .distinct()
                            .filter { ym ->
                                PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                                    !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                            }
                            .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                        for (futureYm in futureMonths) {
                            val futureExisting = allHistory.filter { it.yearMonth == futureYm }
                            val futureGen = PermanenceScheduler.generateSchedule(
                                yearMonth = futureYm,
                                allPersonnel = personnelSnapshot,
                                allLeaves = leavesSnapshot,
                                existingMonthAssignments = futureExisting,
                                historicalAssignments = allHistory,
                                preserveLocked = effectivePreserveLocked,
                                todayMillis = todayStart,
                                customOrderIds = orderSnapshot,
                                freezeElapsedBeforeToday = true
                            )
                            if (futureGen.isNotEmpty()) {
                                repository.replaceMonthPermanence(futureYm, futureGen)
                                allHistory = allHistory.filter { it.yearMonth != futureYm } + futureGen
                            }
                        }

                        lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                            personnelSnapshot,
                            leavesSnapshot,
                            orderSnapshot,
                            todayStart
                        )
                        generated.isNotEmpty()
                    }
                }
                if (success) {
                    notifyLocalPermanenceModified(immediate = true)
                }
                onComplete?.invoke(success)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onComplete?.invoke(false)
            }
        }
    }

    /**
     * Reassigns a single regular weekday (Sun-Wed) OR an entire Thu-Fri-Sat weekend block
     * as one unified unit to [newPersonnelId], then automatically reprograms subsequent
     * unlocked weekdays across the current month AND the next month(s) starting from [newPersonnelId]'s
     * place in [permanenceCustomOrderIds], strictly WITHOUT altering:
     * - Existing weekend blocks
     * - Custom personnel order
     * - Any locked days (`isLocked == true`)
     */
    fun assignPermanenceDayOrWeekend(
        dayOfMonth: Int,
        newPersonnelId: Long,
        lockAfterAssign: Boolean = true
    ) {
        val yearMonth = selectedPermanenceYearMonth.value
        val todayStart = dayRefreshTrigger.value
        if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) return
        val orderSnapshot = permanenceCustomOrderIds.value
        viewModelScope.launch {
            val modified = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    sealCompletedPastMonthsUnlockedSync(todayStart)
                    val personnelSnapshot = repository.allPersonnel.first()
                    val leavesSnapshot = repository.allLeaves.first()

                    if (repository.getPermanenceForMonthOnce(yearMonth).isEmpty()) {
                        ensureChainGeneratedThroughUnlockedSync(
                            targetYearMonth = yearMonth,
                            todayMillisSnapshot = todayStart,
                            personnelSnapshotOverride = personnelSnapshot,
                            leavesSnapshotOverride = leavesSnapshot,
                            orderSnapshotOverride = orderSnapshot
                        )
                    }

                    var allRows = repository.getAllPermanenceOnce()
                    val existing = allRows.filter { it.yearMonth == yearMonth }.toMutableList()
                    val target = existing.firstOrNull { it.dayOfMonth == dayOfMonth }
                    val targetArchived = if (target != null) {
                        PermanenceScheduler.isArchivedAssignment(target, todayStart) || (
                            target.isWeekendDay && target.weekendGroupId.isNotBlank() &&
                                allRows.any {
                                    it.weekendGroupId == target.weekendGroupId &&
                                        PermanenceScheduler.isArchivedAssignment(it, todayStart)
                                }
                            )
                    } else {
                        val (yCheck, mCheck) = PermanenceScheduler.parseYearMonth(yearMonth)
                        val calCheck = Calendar.getInstance().apply {
                            set(Calendar.YEAR, yCheck)
                            set(Calendar.MONTH, mCheck)
                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        }
                        val dMillisCheck = Personnel.toStartOfDay(calCheck.timeInMillis)
                        val isWkCheck = PermanenceScheduler.isWeekendDayOfWeek(calCheck.get(Calendar.DAY_OF_WEEK))
                        PermanenceScheduler.isArchivedDay(dMillisCheck, isWkCheck, todayStart)
                    }
                    val targetLocked = target != null && (
                        target.isLocked || (
                            target.isWeekendDay && target.weekendGroupId.isNotBlank() &&
                                allRows.any { it.weekendGroupId == target.weekendGroupId && it.isLocked }
                            )
                        )
                    if (targetArchived || targetLocked) {
                        return@withLock false
                    }
                    val now = System.currentTimeMillis()
                    var editedBlockEndDay = dayOfMonth
                    var anchorEditedWeekday: Int? = dayOfMonth

                    if (target != null) {
                        if (target.isWeekendDay && target.weekendGroupId.isNotBlank()) {
                            val groupId = target.weekendGroupId
                            anchorEditedWeekday = null
                            editedBlockEndDay = existing
                                .filter { it.weekendGroupId == groupId }
                                .maxOfOrNull { it.dayOfMonth }
                                ?: dayOfMonth
                            val affectedMonths = allRows
                                .filter { it.weekendGroupId == groupId }
                                .map { it.yearMonth }
                                .plus(yearMonth)
                                .distinct()
                            for (ym in affectedMonths) {
                                if (isPermanenceMonthSealedOrBeforeStart(ym, todayStart)) continue
                                val ymRows = allRows.filter { it.yearMonth == ym }
                                val updatedYm = ymRows.map { row ->
                                    if (row.weekendGroupId == groupId &&
                                        !row.isLocked &&
                                        !PermanenceScheduler.isArchivedAssignment(row, todayStart)
                                    ) {
                                        row.copy(
                                            personnelId = newPersonnelId,
                                            isLocked = lockAfterAssign,
                                            updatedAtMillis = now
                                        )
                                    } else row
                                }
                                repository.replaceMonthPermanence(ym, updatedYm)
                                allRows = allRows.filter { it.yearMonth != ym } + updatedYm
                            }
                        } else {
                            anchorEditedWeekday = dayOfMonth
                            editedBlockEndDay = dayOfMonth
                            val updated = existing.map { row ->
                                if (row.dayOfMonth == dayOfMonth &&
                                    !row.isLocked &&
                                    !PermanenceScheduler.isArchivedAssignment(row, todayStart)
                                ) {
                                    row.copy(
                                        personnelId = newPersonnelId,
                                        isLocked = lockAfterAssign,
                                        updatedAtMillis = now
                                    )
                                } else row
                            }
                            repository.replaceMonthPermanence(yearMonth, updated)
                            allRows = allRows.filter { it.yearMonth != yearMonth } + updated
                        }
                    } else {
                        val (y, m) = PermanenceScheduler.parseYearMonth(yearMonth)
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, y)
                            set(Calendar.MONTH, m)
                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        }
                        val dMillis = Personnel.toStartOfDay(cal.timeInMillis)
                        val dow = cal.get(Calendar.DAY_OF_WEEK)
                        val isWk = PermanenceScheduler.isWeekendDayOfWeek(dow)
                        val wkGroup = if (isWk) PermanenceScheduler.computeWeekendGroupId(dMillis) else ""
                        anchorEditedWeekday = if (isWk) null else dayOfMonth
                        editedBlockEndDay = dayOfMonth
                        existing += PermanenceAssignment(
                            yearMonth = yearMonth,
                            dayOfMonth = dayOfMonth,
                            dateMillis = dMillis,
                            dayOfWeek = dow,
                            isWeekendDay = isWk,
                            weekendGroupId = wkGroup,
                            personnelId = newPersonnelId,
                            isLocked = lockAfterAssign,
                            updatedAtMillis = now
                        )
                        val sorted = existing.sortedBy { it.dayOfMonth }
                        repository.replaceMonthPermanence(yearMonth, sorted)
                        allRows = allRows.filter { it.yearMonth != yearMonth } + sorted
                    }

                    // Automatically reprogram remaining unlocked weekdays in this month & next month(s)
                    val nextMonth = PermanenceScheduler.shiftYearMonth(yearMonth, 1)
                    val futureTargets = (allRows.map { it.yearMonth } + listOf(nextMonth))
                        .distinct()
                        .filter { ym ->
                            PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                                !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                        }
                        .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                    val reprogrammed = PermanenceScheduler.reprogramFromManualEdit(
                        editedYearMonth = yearMonth,
                        editedBlockEndDay = editedBlockEndDay,
                        anchorEditedWeekday = anchorEditedWeekday,
                        allPersonnel = personnelSnapshot,
                        allLeaves = leavesSnapshot,
                        historicalAssignments = allRows,
                        targetFutureMonths = futureTargets,
                        todayMillis = todayStart,
                        customOrderIds = orderSnapshot
                    )
                    for (update in reprogrammed) {
                        if (!isPermanenceMonthSealedOrBeforeStart(update.yearMonth, todayStart)) {
                            repository.replaceMonthPermanence(update.yearMonth, update.assignments)
                        }
                    }

                    lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                        personnelSnapshot,
                        leavesSnapshot,
                        orderSnapshot,
                        todayStart
                    )
                    true
                }
            }
            if (modified) {
                notifyLocalPermanenceModified(immediate = true)
            }
        }
    }

    /**
     * Swaps two regular weekdays (Sun-Wed) between their assigned personnel.
     * Enforces: "لكن في ايام نهاية الاسبوع لاتعكس بين الافراد ابدا" — rejects swaps touching any weekend day,
     * and rejects any modification to archived past months.
     */
    fun swapPermanenceWeekdays(
        dayA: Int,
        dayB: Int,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val lang = currentLanguage.value
        val yearMonth = selectedPermanenceYearMonth.value
        val todayStart = dayRefreshTrigger.value
        if (isReadOnlyUser) {
            onResult?.invoke(false, AppStrings.get("role_readonly_notice", lang))
            return
        }
        if (isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
            onResult?.invoke(false, AppStrings.get("permanence_archived_readonly", lang))
            return
        }
        if (dayA == dayB) {
            onResult?.invoke(false, AppStrings.get("permanence_swap_same_day", lang))
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    val existing = repository.getPermanenceForMonthOnce(yearMonth)
                    val rowA = existing.firstOrNull { it.dayOfMonth == dayA }
                    val rowB = existing.firstOrNull { it.dayOfMonth == dayB }
                    if (rowA == null || rowB == null) {
                        return@withLock false to AppStrings.get("permanence_swap_unavailable", lang)
                    }
                    if (PermanenceScheduler.isArchivedAssignment(rowA, todayStart) ||
                        PermanenceScheduler.isArchivedAssignment(rowB, todayStart)
                    ) {
                        return@withLock false to AppStrings.get("permanence_archived_readonly", lang)
                    }
                    if (rowA.isWeekendDay || rowB.isWeekendDay) {
                        return@withLock false to AppStrings.get("permanence_weekend_no_swap", lang)
                    }
                    if (rowA.isLocked || rowB.isLocked) {
                        return@withLock false to AppStrings.get("permanence_locked_no_swap", lang)
                    }
                    if (rowA.personnelId == rowB.personnelId) {
                        return@withLock false to AppStrings.get("permanence_swap_same_person", lang)
                    }
                    val now = System.currentTimeMillis()
                    val updated = existing.map { row ->
                        when (row.dayOfMonth) {
                            dayA -> row.copy(personnelId = rowB.personnelId, isLocked = true, updatedAtMillis = now)
                            dayB -> row.copy(personnelId = rowA.personnelId, isLocked = true, updatedAtMillis = now)
                            else -> row
                        }
                    }
                    repository.replaceMonthPermanence(yearMonth, updated)
                    true to AppStrings.get("permanence_swap_success", lang)
                }
            }
            onResult?.invoke(res.first, res.second)
            if (res.first) {
                notifyLocalPermanenceModified(immediate = true)
            }
        }
    }

    fun togglePermanenceLock(dayOfMonth: Int) {
        val yearMonth = selectedPermanenceYearMonth.value
        val todayStart = dayRefreshTrigger.value
        if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) return
        val orderSnapshot = permanenceCustomOrderIds.value
        viewModelScope.launch {
            val toggled = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    val allRows = repository.getAllPermanenceOnce()
                    val existing = allRows.filter { it.yearMonth == yearMonth }
                    val target = existing.firstOrNull { it.dayOfMonth == dayOfMonth } ?: return@withLock false
                    if (PermanenceScheduler.isArchivedAssignment(target, todayStart)) {
                        return@withLock false
                    }
                    val nextLock = !target.isLocked
                    val now = System.currentTimeMillis()
                    if (target.isWeekendDay && target.weekendGroupId.isNotBlank()) {
                        val groupId = target.weekendGroupId
                        if (allRows.any {
                                it.weekendGroupId == groupId &&
                                    PermanenceScheduler.isArchivedAssignment(it, todayStart)
                            }
                        ) {
                            return@withLock false
                        }
                        val affectedMonths = allRows
                            .filter { it.weekendGroupId == groupId }
                            .map { it.yearMonth }
                            .plus(yearMonth)
                            .distinct()
                        for (ym in affectedMonths) {
                            if (isPermanenceMonthSealedOrBeforeStart(ym, todayStart)) continue
                            val ymRows = allRows.filter { it.yearMonth == ym }
                            val updatedYm = ymRows.map { row ->
                                if (row.weekendGroupId == groupId) {
                                    row.copy(isLocked = nextLock, updatedAtMillis = now)
                                } else row
                            }
                            repository.replaceMonthPermanence(ym, updatedYm)
                        }
                    } else {
                        var updated = existing.map { row ->
                            if (row.dayOfMonth == dayOfMonth) {
                                row.copy(isLocked = nextLock, updatedAtMillis = now)
                            } else row
                        }
                        if (!nextLock) {
                            val personnelSnapshot = repository.allPersonnel.first()
                            val leavesSnapshot = repository.allLeaves.first()
                            PermanenceScheduler.resolveUnlockedWeekdayConflicts(
                                yearMonth = yearMonth,
                                existingMonthAssignments = updated,
                                allPersonnel = personnelSnapshot,
                                allLeaves = leavesSnapshot,
                                historicalAssignments = allRows.filter { it.yearMonth != yearMonth } + updated,
                                todayMillis = todayStart,
                                customOrderIds = orderSnapshot
                            )?.let { resolved ->
                                updated = resolved
                            }
                        }
                        repository.replaceMonthPermanence(yearMonth, updated)
                    }
                    true
                }
            }
            if (toggled) {
                notifyLocalPermanenceModified(immediate = true)
            }
        }
    }

    fun exportPermanencePdf(context: Context) {
        if (isReadOnlyUser) return
        val summary = permanenceMonthSummary.value
        val lang = currentLanguage.value
        viewModelScope.launch {
            try {
                val pdfFile = withContext(Dispatchers.IO) {
                    PdfExporter.buildPermanencePdfFile(context, summary, lang)
                }
                PdfExporter.sharePdfFile(context, pdfFile, lang)
            } catch (e: CancellationException) {
                throw e
            } catch (err: Exception) {
                android.widget.Toast.makeText(
                    context,
                    err.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
