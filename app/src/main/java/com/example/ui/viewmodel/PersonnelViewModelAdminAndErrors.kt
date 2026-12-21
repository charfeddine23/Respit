package com.example.ui

import android.os.Build
import androidx.lifecycle.viewModelScope
import com.example.cloud.AdminAccessResolution
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationError
import com.example.cloud.AdminCodeRedeemResult
import com.example.cloud.ErrorReportStatus
import com.example.data.SettingsProfile
import com.example.util.AppStrings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
                val phase = if (req?.status == AdminAccountStatus.PENDING) {
                    AdminActivationPhase.PENDING_APPROVAL
                } else {
                    AdminActivationPhase.NEED_CODE_OR_REQUEST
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
                    else -> AdminActivationPhase.NEED_CODE_OR_REQUEST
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
    val errKey = if (status == AdminAccountStatus.PAUSED) "admin_gate_error_paused" else "admin_gate_error_revoked"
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

internal fun PersonnelViewModel.approveAdminAccessRequestImpl(
    applicantUid: String,
    onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null
) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
    viewModelScope.launch {
        _isSuperAdminActionLoading.value = true
        cloudSyncManager.approveAdminRequest(applicantUid)
            .onSuccess { entry ->
                _superAdminActionMessage.value = AppStrings.get("super_admin_code_issued_toast", currentLanguage.value)
                onCodeIssued?.invoke(entry)
            }
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
        _isSuperAdminActionLoading.value = false
    }
}

internal fun PersonnelViewModel.issueManualAdminCodeImpl(
    targetEmail: String,
    workspaceTitle: String,
    onCodeIssued: ((AdminActivationCodeEntry) -> Unit)? = null
) {
    if (!_isSuperAdmin.value || !isCloudSyncInitialized) return
    viewModelScope.launch {
        _isSuperAdminActionLoading.value = true
        cloudSyncManager.issueManualAdminActivationCode(targetEmail, workspaceTitle)
            .onSuccess { entry ->
                _superAdminActionMessage.value = AppStrings.get("super_admin_code_issued_toast", currentLanguage.value)
                onCodeIssued?.invoke(entry)
            }
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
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
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
        _isSuperAdminActionLoading.value = false
    }
}

internal fun PersonnelViewModel.setSubAdminStatusImpl(
    adminUid: String,
    activationCode: String,
    status: AdminAccountStatus
) {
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
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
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
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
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
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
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
        _superAdminActionMessage.value = if (anyFailure == null) {
            AppStrings.get(
                if (status == ErrorReportStatus.RESOLVED) "super_admin_error_marked_resolved" else "super_admin_error_reopened",
                currentLanguage.value
            )
        } else {
            anyFailure?.localizedMessage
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
        _superAdminActionMessage.value = if (anyFailure == null) {
            AppStrings.get("super_admin_error_deleted", currentLanguage.value)
        } else {
            anyFailure?.localizedMessage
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
            .onFailure { err -> _superAdminActionMessage.value = err.localizedMessage }
        _isSuperAdminActionLoading.value = false
    }
}
