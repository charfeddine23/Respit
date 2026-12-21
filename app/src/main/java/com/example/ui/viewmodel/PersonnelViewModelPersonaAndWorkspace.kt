package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.cloud.PersonnelAlreadyClaimedException
import com.example.data.Personnel
import com.example.util.AppStrings
import com.example.util.LeaveNotificationHelper
import com.example.worker.DailyAlertScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    DailyAlertScheduler.scheduleDailyCheck(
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
    DailyAlertScheduler.scheduleDailyCheck(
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
