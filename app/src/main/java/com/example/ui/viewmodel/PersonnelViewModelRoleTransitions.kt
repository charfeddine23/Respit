package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.SettingsProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun PersonnelViewModel.enterAuthenticatedAdministratorImpl(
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

internal fun PersonnelViewModel.switchAccessRoleImpl() {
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

internal fun PersonnelViewModel.logoutAccessRoleImpl() {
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

internal fun PersonnelViewModel.setRobolectricTestRoleImpl(role: AppAccessRole) {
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
