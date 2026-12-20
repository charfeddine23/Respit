package com.example.ui

import android.os.Build
import androidx.lifecycle.viewModelScope
import com.example.cloud.ActivationJoinResult
import com.example.cloud.ActivationKeyJoinError
import com.example.cloud.AdminAccessResolution
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationError
import com.example.cloud.AdminCodeRedeemResult
import com.example.cloud.ErrorReportStatus
import com.example.cloud.PersonnelAlreadyClaimedException
import com.example.cloud.WorkspaceActivationCodec
import com.example.cloud.WorkspaceMemberStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.Personnel
import com.example.data.SettingsProfile
import com.example.util.AppStrings
import com.example.util.LeaveNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

// Extracted from PersonnelViewModel.kt: User/Admin Auth, Workspace Management & Error Reports

internal fun PersonnelViewModel.selectUserRoleImpl(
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

internal fun PersonnelViewModel.prepareUserPersonaSelectionImpl(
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

internal fun PersonnelViewModel.cancelPendingUserPersonaSelectionImpl() {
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
    if (isCloudSyncInitialized) {
        cloudSyncManager.stopSession(reason = "user_persona_cancelled")
    }
    reloadProfileSettings(SettingsProfile.USER)
}

internal fun PersonnelViewModel.resetUserActivationToKeyEntryImpl() {
    _userActivationState.value = UserActivationUiState(phase = UserActivationPhase.NEED_KEY)
}

internal fun PersonnelViewModel.resolveUserWorkspaceAfterGoogleSignInImpl(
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
    if (authUser == null || !isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.submitUserGoogleLoginWithPreKeyImpl(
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
    if (currentUser == null || !isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.submitUserActivationKeyImpl(
    rawKey: String,
    saveLogin: Boolean,
    onOutcome: (UserPostAuthRoute) -> Unit
) {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val email = pendingUserEmail ?: _signedInUserEmail.value ?: currentUser?.email.orEmpty()
    val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
    val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)

    if (currentUser == null || !isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.leaveCurrentWorkspaceAsUserImpl() {
    val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    viewModelScope.launch {
        if (uid != null && isCloudSyncInitialized) {
            cloudSyncManager.leaveWorkspaceAsUser(uid)
        }
        withContext(Dispatchers.IO) {
            repository.clearAllCachedOperationalData()
        }
        clearLocalUserBindingAndCache()
        logoutAccessRole()
    }
}

internal fun PersonnelViewModel.persistUserWorkspaceBindingImpl(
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

internal suspend fun PersonnelViewModel.clearLocalUserBindingAndCacheImpl() {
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

internal suspend fun PersonnelViewModel.handleWorkspaceMembershipInvalidatedImpl(revoked: Boolean) {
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

internal suspend fun PersonnelViewModel.handleCloudBoundPersonnelSyncedImpl(personnelId: Long, locked: Boolean) {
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

internal fun PersonnelViewModel.ensureWorkspaceInitializedNowImpl() {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
    viewModelScope.launch {
        cloudSyncManager.ensureAdminWorkspaceReady()
    }
}

internal fun PersonnelViewModel.toggleWorkspaceKeyPausedImpl() {
    val current = workspaceConfig.value ?: return
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.toggleWorkspaceRequireApprovalImpl() {
    val current = workspaceConfig.value ?: return
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.setWorkspaceKeyExpiryHoursImpl(hoursFromNowOrZero: Long) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.setWorkspaceMaxMembersImpl(maxCap: Int) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.rotateWorkspaceActivationKeyImpl(revokeExistingSessions: Boolean) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.approveWorkspaceMemberImpl(memberUid: String) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.revokeWorkspaceMemberImpl(memberUid: String) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.removeWorkspaceMemberImpl(memberUid: String) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.assignWorkspaceMemberPersonnelImpl(memberUid: String, personnelId: Long) {
    if (isReadOnlyUser || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.ensureValidSelectedUserPersonnelImpl(activePersonnel: List<Personnel>): Boolean {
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

internal fun PersonnelViewModel.refreshCloudPersonnelForSelectionImpl() {
    viewModelScope.launch {
        _isCloudSelectionLoading.value = true
        _cloudSelectionError.value = null
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val hostAdminUid = settingsManager.userWorkspaceAdminUid.trim()
        if (currentUser != null && hostAdminUid.isNotBlank() && isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.finalizeUserPersonaSelectionImpl(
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
    if (triggerCloudRefresh && isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.completeUserPersonaSelectionImpl(personnelId: Long) {
    if (personnelId <= 0L) return
    if (personnelId in _claimedByOtherPersonnelIds.value) {
        _cloudSelectionError.value = AppStrings.get("user_select_persona_already_claimed", currentLanguage.value)
        return
    }
    val email = pendingUserEmail ?: _signedInUserEmail.value ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val hostAdminUid = settingsManager.userWorkspaceAdminUid.trim()
    if (currentUser != null && hostAdminUid.isNotBlank() && isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.finalizeUserPersonaUpdateImpl(personnelId: Long) {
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

internal fun PersonnelViewModel.updateSelectedUserPersonnelImpl(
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
    if (currentUser != null && hostAdminUid.isNotBlank() && isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.updateAdminOwnPersonnelImpl(personnelId: Long) {
    if (isReadOnlyUser) return
    val safeId = personnelId.coerceAtLeast(0L)
    val activeEmail = _signedInUserEmail.value
        ?: runCatching { Firebase.auth.currentUser?.email }.getOrNull()
    settingsManager.setAdminLinkedPersonnelId(activeEmail, safeId)
    _adminOwnPersonnelId.value = safeId
}

internal fun PersonnelViewModel.updateSignedInUserEmailImpl(email: String?) {
    _signedInUserEmail.value = email
    if (email == null) {
        if (currentAccessRole.value != AppAccessRole.ADMINISTRATOR) {
            refreshCloudSyncSessionForRole(currentAccessRole.value, null)
        }
    } else if (currentAccessRole.value != AppAccessRole.UNSELECTED) {
        refreshCloudSyncSessionForRole(currentAccessRole.value, email)
    }
}

internal fun PersonnelViewModel.resolveAdminAccessAfterAuthImpl(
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

    if (currentUser == null || !isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.submitAdminAccessRequestImpl(workspaceTitle: String) {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val email = _signedInUserEmail.value ?: currentUser?.email.orEmpty()
    val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})".trim().take(150)
    if (currentUser == null || !isCloudSyncInitialized) {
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

internal fun PersonnelViewModel.submitAdminActivationCodeImpl(
    rawCode: String,
    saveLogin: Boolean = pendingAdminSaveLogin,
    onOutcome: (AdminPostAuthRoute) -> Unit
) {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val email = _signedInUserEmail.value ?: currentUser?.email.orEmpty()
    if (currentUser == null || !isCloudSyncInitialized) {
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

internal suspend fun PersonnelViewModel.handleAdminAuthorizationInvalidatedImpl(status: AdminAccountStatus) {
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

internal fun PersonnelViewModel.approveAdminAccessRequestImpl(applicantUid: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.issueManualAdminCodeImpl(targetEmail: String, workspaceTitle: String, onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.deleteOrRejectAdminRequestImpl(applicantUid: String, deleteEntirely: Boolean) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.setSubAdminStatusImpl(adminUid: String, activationCode: String, status: AdminAccountStatus) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.rotateSubAdminCodeImpl(
    adminUid: String,
    oldCode: String,
    targetEmail: String,
    workspaceTitle: String,
    onRotated: ((AdminActivationCodeEntry) -> Unit)? = null
) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.setErrorReportStatusImpl(docId: String, status: ErrorReportStatus) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

internal fun PersonnelViewModel.setErrorReportGroupStatusImpl(docIds: List<String>, status: ErrorReportStatus) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized || docIds.isEmpty()) return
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

internal fun PersonnelViewModel.deleteErrorReportGroupImpl(docIds: List<String>) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized || docIds.isEmpty()) return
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

internal fun PersonnelViewModel.clearResolvedErrorReportsImpl() {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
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

