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

