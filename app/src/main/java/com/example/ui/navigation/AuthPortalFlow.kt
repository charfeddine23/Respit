package com.example.ui.navigation

import android.util.Patterns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import com.example.auth.UserAuthHelper
import com.example.data.SettingsProfile
import com.example.ui.AdminPostAuthRoute
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.UserPostAuthRoute
import com.example.ui.components.AdminActivationGateScreen
import com.example.ui.components.AdminLoginScreen
import com.example.ui.components.AdminWelcomeScreen
import com.example.ui.components.RoleGateScreen
import com.example.ui.components.UserActivationKeyScreen
import com.example.ui.components.UserLoginScreen
import com.example.ui.components.UserPersonaSelectionScreen
import com.example.util.AppLanguage
import com.example.util.AppStrings

private enum class AuthPortalStep {
    ROLE_GATE,
    USER_LOGIN,
    USER_ACTIVATION_KEY,
    USER_SELECT_PERSONNEL,
    ADMIN_WELCOME,
    ADMIN_LOGIN,
    ADMIN_ACCESS_GATE
}

@Composable
fun AuthPortalFlow(
    viewModel: PersonnelViewModel,
    currentAccessRole: AppAccessRole,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    onFirebaseUserEmailChanged: (String?) -> Unit
) {
    val context = LocalContext.current
    val authScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authStep by rememberSaveable { mutableStateOf(AuthPortalStep.ROLE_GATE) }
    var isEmailAuthLoading by remember { mutableStateOf(false) }
    var isGoogleAuthLoading by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var authInfoMessage by remember { mutableStateOf<String?>(null) }
    var rememberUserSession by rememberSaveable { mutableStateOf(true) }

    val isUserLoginSavedState by viewModel.isUserLoginSaved.collectAsState()
    val isAdminLoginSavedState by viewModel.isAdminLoginSaved.collectAsState()
    val selectedUserPersonnelIdState by viewModel.selectedUserPersonnelId.collectAsState()
    val signedInUserEmailState by viewModel.signedInUserEmail.collectAsState()
    val userActivationState by viewModel.userActivationState.collectAsState()
    val userRevokedNotice by viewModel.userRevokedNotice.collectAsState()
    val adminActivationState by viewModel.adminActivationState.collectAsState()
    val adminRevokedNoticeKey by viewModel.adminRevokedNoticeKey.collectAsState()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsState()

    fun clearAuthFeedback() {
        authErrorMessage = null
        authInfoMessage = null
        isEmailAuthLoading = false
        isGoogleAuthLoading = false
    }

    fun isNetworkFailure(errorCode: String?, message: String?): Boolean {
        if (errorCode == "ERROR_NETWORK_REQUEST_FAILED") return true
        val lower = message?.lowercase().orEmpty()
        return lower.contains("network error") ||
            lower.contains("unable to resolve host") ||
            lower.contains("failed to connect") ||
            lower.contains("timeout") ||
            lower.contains("error_network_request_failed")
    }

    fun mapFirebaseAuthError(errorCode: String?, message: String?): String {
        if (isNetworkFailure(errorCode, message)) {
            return AppStrings.get("auth_network_error", currentLang)
        }
        return when (errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" -> AppStrings.get("user_login_provider_disabled", currentLang)
            "ERROR_WEAK_PASSWORD" -> AppStrings.get("admin_weak_password", currentLang)
            "ERROR_EMAIL_ALREADY_IN_USE" -> AppStrings.get("admin_email_in_use", currentLang)
            "ERROR_INVALID_EMAIL" -> AppStrings.get("user_login_invalid_email", currentLang)
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_WRONG_PASSWORD",
            "ERROR_USER_NOT_FOUND" -> AppStrings.get("user_login_auth_error", currentLang)
            "ERROR_EMAIL_NOT_VERIFIED" -> message?.takeIf { it.isNotBlank() }
                ?: AppStrings.get("admin_unauthorized_email_error", currentLang)
            else -> message?.takeIf { it.isNotBlank() } ?: AppStrings.get("user_login_auth_error", currentLang)
        }
    }

    fun validateLoginInputs(email: String, password: String): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return AppStrings.get("user_login_empty_email", currentLang)
        if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
            return AppStrings.get("user_login_invalid_email", currentLang)
        }
        if (password.isEmpty()) return AppStrings.get("user_login_empty_password", currentLang)
        return null
    }

    fun routeAdminPostAuth(route: AdminPostAuthRoute) {
        when (route) {
            AdminPostAuthRoute.ENTER_DASHBOARD -> Unit
            AdminPostAuthRoute.ACTIVATION_GATE -> {
                authStep = AuthPortalStep.ADMIN_ACCESS_GATE
            }
        }
    }

    fun launchAdminGoogleSignIn(rememberLogin: Boolean) {
        isGoogleAuthLoading = true
        authErrorMessage = null
        authInfoMessage = null
        viewModel.clearAdminRevokedNotice()
        UserAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = authScope,
            onAuthSuccess = { email ->
                isGoogleAuthLoading = false
                onFirebaseUserEmailChanged(email)
                viewModel.resolveAdminAccessAfterAuth(
                    email = email,
                    saveLogin = rememberLogin,
                    onOutcome = ::routeAdminPostAuth
                )
            },
            onUnauthenticated = {
                UserAuthHelper.onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    scope = authScope,
                    onAuthSuccess = { email ->
                        isGoogleAuthLoading = false
                        onFirebaseUserEmailChanged(email)
                        viewModel.resolveAdminAccessAfterAuth(
                            email = email,
                            saveLogin = rememberLogin,
                            onOutcome = ::routeAdminPostAuth
                        )
                    },
                    onAuthError = { msg ->
                        isGoogleAuthLoading = false
                        authErrorMessage = when {
                            isNetworkFailure(msg, msg) -> AppStrings.get("auth_network_error", currentLang)
                            !msg.isNullOrBlank() -> msg
                            else -> AppStrings.get("role_user_auth_error", currentLang)
                        }
                    },
                    onAuthCancelled = {
                        isGoogleAuthLoading = false
                    }
                )
            }
        )
    }

    fun routeUserPostAuth(route: UserPostAuthRoute) {
        when (route) {
            UserPostAuthRoute.ACTIVATE_KEY,
            UserPostAuthRoute.PENDING_APPROVAL -> {
                authStep = AuthPortalStep.USER_ACTIVATION_KEY
            }
            UserPostAuthRoute.SELECT_PERSONA -> {
                authStep = AuthPortalStep.USER_SELECT_PERSONNEL
            }
            UserPostAuthRoute.ENTER_DASHBOARD -> Unit
        }
    }

    fun launchUserGoogleSignIn(preEnteredKey: String?, rememberLogin: Boolean) {
        rememberUserSession = rememberLogin
        isGoogleAuthLoading = true
        authErrorMessage = null
        authInfoMessage = null
        viewModel.clearUserRevokedNotice()
        UserAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = authScope,
            onAuthSuccess = { email ->
                isGoogleAuthLoading = false
                onFirebaseUserEmailChanged(email)
                if (!preEnteredKey.isNullOrBlank()) {
                    viewModel.submitUserGoogleLoginWithPreKey(
                        preEnteredKey = preEnteredKey,
                        email = email,
                        saveLogin = rememberLogin,
                        onOutcome = ::routeUserPostAuth
                    )
                } else {
                    viewModel.resolveUserWorkspaceAfterGoogleSignIn(
                        email = email,
                        saveLogin = rememberLogin,
                        onOutcome = ::routeUserPostAuth
                    )
                }
            },
            onUnauthenticated = {
                UserAuthHelper.onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    scope = authScope,
                    onAuthSuccess = { email ->
                        isGoogleAuthLoading = false
                        onFirebaseUserEmailChanged(email)
                        if (!preEnteredKey.isNullOrBlank()) {
                            viewModel.submitUserGoogleLoginWithPreKey(
                                preEnteredKey = preEnteredKey,
                                email = email,
                                saveLogin = rememberLogin,
                                onOutcome = ::routeUserPostAuth
                            )
                        } else {
                            viewModel.resolveUserWorkspaceAfterGoogleSignIn(
                                email = email,
                                saveLogin = rememberLogin,
                                onOutcome = ::routeUserPostAuth
                            )
                        }
                    },
                    onAuthError = { msg ->
                        isGoogleAuthLoading = false
                        authErrorMessage = when {
                            isNetworkFailure(msg, msg) -> AppStrings.get("auth_network_error", currentLang)
                            !msg.isNullOrBlank() -> msg
                            else -> AppStrings.get("role_user_auth_error", currentLang)
                        }
                    },
                    onAuthCancelled = {
                        isGoogleAuthLoading = false
                    }
                )
            }
        )
    }

    LaunchedEffect(Unit) {
        if (currentAccessRole == AppAccessRole.UNSELECTED && UserAuthHelper.isSignedIn()) {
            val email = UserAuthHelper.currentSignedInEmail()
            onFirebaseUserEmailChanged(email)
            when {
                viewModel.wasUserRoleSaved && isUserLoginSavedState -> {
                    rememberUserSession = true
                    viewModel.resolveUserWorkspaceAfterGoogleSignIn(
                        email = email,
                        saveLogin = true,
                        onOutcome = ::routeUserPostAuth
                    )
                }
                viewModel.wasAdminRoleSaved && isAdminLoginSavedState -> {
                    viewModel.resolveAdminAccessAfterAuth(
                        email = email,
                        saveLogin = true,
                        onOutcome = ::routeAdminPostAuth
                    )
                }
                else -> {
                    UserAuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = authScope,
                        onSignOutComplete = { onFirebaseUserEmailChanged(null) }
                    )
                }
            }
        }
    }

    LaunchedEffect(userRevokedNotice) {
        if (userRevokedNotice && currentAccessRole == AppAccessRole.UNSELECTED) {
            authStep = AuthPortalStep.USER_LOGIN
        }
    }

    LaunchedEffect(adminRevokedNoticeKey) {
        if (!adminRevokedNoticeKey.isNullOrBlank() && currentAccessRole == AppAccessRole.UNSELECTED) {
            authStep = AuthPortalStep.ADMIN_ACCESS_GATE
        }
    }

    LaunchedEffect(currentAccessRole, authStep) {
        if (currentAccessRole == AppAccessRole.UNSELECTED) {
            viewModel.previewAuthSettingsProfile(
                if (authStep == AuthPortalStep.USER_LOGIN ||
                    authStep == AuthPortalStep.USER_ACTIVATION_KEY ||
                    authStep == AuthPortalStep.USER_SELECT_PERSONNEL
                ) {
                    SettingsProfile.USER
                } else {
                    SettingsProfile.ADMIN
                }
            )
        }
    }

    when (authStep) {
        AuthPortalStep.ROLE_GATE -> {
            RoleGateScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                onLanguageChange = { viewModel.setLanguage(it) },
                onToggleTheme = { viewModel.toggleTheme() },
                onSelectUser = {
                    clearAuthFeedback()
                    if (isUserLoginSavedState && viewModel.wasUserRoleSaved && UserAuthHelper.isSignedIn()) {
                        val savedEmail = UserAuthHelper.currentSignedInEmail()
                        rememberUserSession = true
                        viewModel.resolveUserWorkspaceAfterGoogleSignIn(
                            email = savedEmail,
                            saveLogin = true,
                            onOutcome = ::routeUserPostAuth
                        )
                    } else {
                        authStep = AuthPortalStep.USER_LOGIN
                    }
                },
                onOpenAdminPortal = {
                    clearAuthFeedback()
                    authStep = AuthPortalStep.ADMIN_WELCOME
                }
            )
        }
        AuthPortalStep.USER_LOGIN -> {
            UserLoginScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled,
                isSigningIn = isGoogleAuthLoading,
                initialRememberLogin = rememberUserSession,
                errorMessage = authErrorMessage ?: if (userRevokedNotice) {
                    AppStrings.get("activation_error_revoked", currentLang)
                } else null,
                infoMessage = null,
                onBack = {
                    clearAuthFeedback()
                    viewModel.clearUserRevokedNotice()
                    authStep = AuthPortalStep.ROLE_GATE
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onContinueWithGoogle = { preEnteredKey, rememberLogin ->
                    launchUserGoogleSignIn(preEnteredKey, rememberLogin)
                }
            )
        }
        AuthPortalStep.USER_ACTIVATION_KEY -> {
            val activeEmail = signedInUserEmailState ?: UserAuthHelper.currentSignedInEmail()
            UserActivationKeyScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled,
                signedInEmail = activeEmail,
                activationState = userActivationState,
                onBack = {
                    clearAuthFeedback()
                    authStep = AuthPortalStep.USER_LOGIN
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onActivateKey = { enteredKey ->
                    viewModel.submitUserActivationKey(
                        rawKey = enteredKey,
                        saveLogin = rememberUserSession,
                        onOutcome = ::routeUserPostAuth
                    )
                },
                onRefreshPending = {
                    viewModel.resolveUserWorkspaceAfterGoogleSignIn(
                        email = activeEmail,
                        saveLogin = rememberUserSession,
                        onOutcome = ::routeUserPostAuth
                    )
                },
                onSwitchKey = {
                    viewModel.resetUserActivationToKeyEntry()
                },
                onSignOut = {
                    clearAuthFeedback()
                    UserAuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = authScope,
                        onSignOutComplete = { onFirebaseUserEmailChanged(null) }
                    )
                    viewModel.logoutAccessRole()
                    authStep = AuthPortalStep.USER_LOGIN
                }
            )
        }
        AuthPortalStep.USER_SELECT_PERSONNEL -> {
            val cloudSelectionPersonnel by viewModel.cloudSelectionPersonnel.collectAsState()
            val isCloudSelectionLoading by viewModel.isCloudSelectionLoading.collectAsState()
            val cloudSelectionError by viewModel.cloudSelectionError.collectAsState()
            UserPersonaSelectionScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                personnelList = cloudSelectionPersonnel,
                isLoading = isCloudSelectionLoading,
                errorMessage = cloudSelectionError,
                initialSelectedId = selectedUserPersonnelIdState,
                onBack = {
                    clearAuthFeedback()
                    viewModel.cancelPendingUserPersonaSelection()
                    onFirebaseUserEmailChanged(null)
                    if (UserAuthHelper.isSignedIn()) {
                        UserAuthHelper.signOut(
                            credentialManager = credentialManager,
                            scope = authScope,
                            onSignOutComplete = { onFirebaseUserEmailChanged(null) }
                        )
                    }
                    authStep = AuthPortalStep.USER_LOGIN
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onRetry = { viewModel.refreshCloudPersonnelForSelection() },
                onConfirmSelection = { chosenPersonnelId ->
                    viewModel.completeUserPersonaSelection(chosenPersonnelId)
                }
            )
        }
        AuthPortalStep.ADMIN_WELCOME -> {
            AdminWelcomeScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                isGoogleSigningIn = isGoogleAuthLoading,
                initialRememberLogin = viewModel.isAdminCredentialsSaved || isAdminLoginSavedState,
                errorMessage = authErrorMessage,
                onBack = {
                    clearAuthFeedback()
                    authStep = AuthPortalStep.ROLE_GATE
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onHaveAccount = {
                    clearAuthFeedback()
                    authStep = AuthPortalStep.ADMIN_LOGIN
                },
                onContinueWithGoogle = { rememberLogin -> launchAdminGoogleSignIn(rememberLogin) }
            )
        }
        AuthPortalStep.ADMIN_LOGIN -> {
            val savedAdminCreds = remember(authStep) { viewModel.loadSavedAdminCredentials() }
            AdminLoginScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                isSigningIn = isEmailAuthLoading,
                isGoogleSigningIn = isGoogleAuthLoading,
                initialEmail = savedAdminCreds?.first.orEmpty(),
                initialPassword = savedAdminCreds?.second.orEmpty(),
                initialRememberLogin = viewModel.isAdminCredentialsSaved,
                errorMessage = authErrorMessage,
                infoMessage = authInfoMessage,
                onBack = {
                    clearAuthFeedback()
                    authStep = AuthPortalStep.ADMIN_WELCOME
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onSignIn = { email, password, rememberLogin ->
                    val validationError = validateLoginInputs(email, password)
                    when {
                        validationError != null -> {
                            authErrorMessage = validationError
                            authInfoMessage = null
                        }
                        !viewModel.isAuthorizedAdminEmail(email) -> {
                            authErrorMessage = AppStrings.get("admin_unauthorized_email_error", currentLang)
                            authInfoMessage = null
                        }
                        else -> {
                            isEmailAuthLoading = true
                            authErrorMessage = null
                            authInfoMessage = null
                            UserAuthHelper.signInWithEmail(
                                email = email,
                                password = password,
                                scope = authScope,
                                onSuccess = { signedEmail ->
                                    isEmailAuthLoading = false
                                    onFirebaseUserEmailChanged(signedEmail)
                                    viewModel.resolveAdminAccessAfterAuth(
                                        email = signedEmail,
                                        saveLogin = rememberLogin,
                                        passwordForSave = if (rememberLogin) password else null,
                                        onOutcome = ::routeAdminPostAuth
                                    )
                                },
                                onError = { code, msg ->
                                    isEmailAuthLoading = false
                                    authErrorMessage = mapFirebaseAuthError(code, msg)
                                }
                            )
                        }
                    }
                },
                onForgotPassword = { email ->
                    val trimmed = email.trim()
                    if (trimmed.isEmpty()) {
                        authErrorMessage = AppStrings.get("user_login_empty_email", currentLang)
                        authInfoMessage = null
                    } else if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                        authErrorMessage = AppStrings.get("user_login_invalid_email", currentLang)
                        authInfoMessage = null
                    } else if (!viewModel.isAuthorizedAdminEmail(trimmed)) {
                        authErrorMessage = AppStrings.get("admin_unauthorized_email_error", currentLang)
                        authInfoMessage = null
                    } else {
                        isEmailAuthLoading = true
                        authErrorMessage = null
                        authInfoMessage = null
                        UserAuthHelper.sendPasswordReset(
                            email = trimmed,
                            scope = authScope,
                            onSuccess = {
                                isEmailAuthLoading = false
                                authInfoMessage = AppStrings.get("user_login_reset_sent", currentLang)
                            },
                            onError = { code, msg ->
                                isEmailAuthLoading = false
                                authErrorMessage = when {
                                    isNetworkFailure(code, msg) -> AppStrings.get("auth_network_error", currentLang)
                                    code == "ERROR_OPERATION_NOT_ALLOWED" ->
                                        AppStrings.get("user_login_provider_disabled", currentLang)
                                    else -> msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get("user_login_reset_error", currentLang)
                                }
                            }
                        )
                    }
                },
                onContinueWithGoogle = { rememberLogin -> launchAdminGoogleSignIn(rememberLogin) }
            )
        }
        AuthPortalStep.ADMIN_ACCESS_GATE -> {
            val activeEmail = signedInUserEmailState ?: UserAuthHelper.currentSignedInEmail()
            AdminActivationGateScreen(
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled,
                signedInEmail = activeEmail,
                activationState = adminActivationState,
                onBack = {
                    clearAuthFeedback()
                    viewModel.clearAdminRevokedNotice()
                    authStep = AuthPortalStep.ADMIN_WELCOME
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onLanguageChange = { viewModel.setLanguage(it) },
                onActivateCode = { enteredCode ->
                    viewModel.submitAdminActivationCode(
                        rawCode = enteredCode,
                        onOutcome = ::routeAdminPostAuth
                    )
                },
                onSubmitRequest = { workspaceTitle ->
                    viewModel.submitAdminAccessRequest(workspaceTitle)
                },
                onRefreshStatus = {
                    viewModel.resolveAdminAccessAfterAuth(
                        email = activeEmail,
                        saveLogin = isAdminLoginSavedState,
                        onOutcome = ::routeAdminPostAuth
                    )
                },
                onSignOut = {
                    clearAuthFeedback()
                    viewModel.clearAdminRevokedNotice()
                    UserAuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = authScope,
                        onSignOutComplete = { onFirebaseUserEmailChanged(null) }
                    )
                    viewModel.logoutAccessRole()
                    authStep = AuthPortalStep.ADMIN_WELCOME
                }
            )
        }
    }
}

