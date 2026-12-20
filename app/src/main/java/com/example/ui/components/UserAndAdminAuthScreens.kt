package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceActivationCodec
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings


/**
 * User Login Screen:
 * Requires entering or QR-scanning the Admin's XXXX-XXXX workspace activation key first
 * (or toggling Returning User quick sign-in) before continuing with Google Sign-In.
 */
@Composable
fun UserLoginScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = false,
    isSigningIn: Boolean = false,
    initialRememberLogin: Boolean = true,
    initialPreKey: String = "",
    errorMessage: String? = null,
    infoMessage: String? = null,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onContinueWithGoogle: (preEnteredKey: String?, rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val brandAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    var keyInput by rememberSaveable { mutableStateOf(initialPreKey) }
    var isReturningUserMode by rememberSaveable { mutableStateOf(false) }
    var rememberLogin by rememberSaveable { mutableStateOf(initialRememberLogin) }
    var showQrScanner by remember { mutableStateOf(false) }

    val normalizedKey = WorkspaceActivationCodec.normalizeActivationKey(keyInput)
    val canContinueWithGoogle = !isSigningIn && (isReturningUserMode || normalizedKey != null)

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("user_login_screen"),
            color = Color.Transparent
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DynamicAuroraBackground(
                    isDark = effectiveDark,
                    animationsEnabled = animationsEnabled
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthTopBar(
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        showBackButton = true,
                        backButtonTestTag = "user_login_back_btn",
                        themeButtonTestTag = "user_login_theme_btn",
                        langButtonTestTag = "user_login_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(16.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AuthBrandHeader(
                                badgeText = AppStrings.get("auth_user_portal_badge", currentLang),
                                badgeIcon = Icons.Default.Visibility,
                                badgeAccent = EmeraldSuccess,
                                isDark = effectiveDark,
                                appTitle = AppStrings.get("app_title", currentLang),
                                title = AppStrings.get("user_login_google_title", currentLang),
                                subtitle = null,
                                showLogoCircle = true
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldSuccess.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("user_login_google_subtitle", currentLang),
                                        color = textSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (!isReturningUserMode) {
                                Text(
                                    text = AppStrings.get("user_login_prekey_step_title", currentLang),
                                    color = textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                AuthPillTextField(
                                    value = keyInput,
                                    onValueChange = { raw ->
                                        val normalized = WorkspaceActivationCodec.normalizeActivationKey(raw)
                                        keyInput = normalized ?: raw.uppercase().take(12)
                                    },
                                    placeholder = AppStrings.get("user_login_prekey_hint", currentLang),
                                    leadingIcon = Icons.Default.Key,
                                    trailingAction = {
                                        IconButton(
                                            onClick = { showQrScanner = true },
                                            enabled = !isSigningIn,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("user_login_scan_qr_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCodeScanner,
                                                contentDescription = AppStrings.get("activation_scan_qr_btn", currentLang),
                                                tint = brandAccent,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    },
                                    isDark = effectiveDark,
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Done,
                                    onImeAction = {
                                        if (canContinueWithGoogle) {
                                            onContinueWithGoogle(normalizedKey, rememberLogin)
                                        }
                                    },
                                    modifier = Modifier.testTag("user_login_prekey_field")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (normalizedKey != null) EmeraldSuccess else textSecondary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = AppStrings.get(
                                            if (normalizedKey != null) "user_login_prekey_valid" else "user_login_prekey_required_hint",
                                            currentLang
                                        ),
                                        color = if (normalizedKey != null) EmeraldSuccess else textSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (normalizedKey != null) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AuthRememberLoginToggle(
                                    checked = isReturningUserMode,
                                    onCheckedChange = { isReturningUserMode = it },
                                    label = AppStrings.get("user_login_returning_toggle", currentLang),
                                    isDark = effectiveDark,
                                    enabled = !isSigningIn,
                                    testTag = "user_login_returning_toggle",
                                    modifier = Modifier.weight(1f)
                                )

                                AuthRememberLoginToggle(
                                    checked = rememberLogin,
                                    onCheckedChange = { rememberLogin = it },
                                    label = AppStrings.get("auth_remember_login", currentLang),
                                    isDark = effectiveDark,
                                    enabled = !isSigningIn,
                                    testTag = "user_login_remember_checkbox",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (!infoMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = infoMessage,
                                    isError = false,
                                    textTestTag = "user_login_info_text"
                                )
                            }

                            if (!errorMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = errorMessage,
                                    isError = true,
                                    textTestTag = "user_login_error_text"
                                )
                            }

                            AuthGoogleButton(
                                text = AppStrings.get(
                                    if (isSigningIn) "user_login_signing_in" else "user_login_continue_google_btn",
                                    currentLang
                                ),
                                isDark = effectiveDark,
                                isLoading = isSigningIn,
                                enabled = canContinueWithGoogle,
                                onClick = {
                                    onContinueWithGoogle(
                                        if (isReturningUserMode) null else normalizedKey,
                                        rememberLogin
                                    )
                                },
                                modifier = Modifier.testTag("user_login_google_btn")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            currentLang = currentLang,
            isDarkMode = effectiveDark,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            normalizeScannedCode = { WorkspaceActivationCodec.normalizeActivationKey(it) },
            onQrDetected = { detectedKey ->
                showQrScanner = false
                isReturningUserMode = false
                keyInput = detectedKey
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

/**
 * Administrator Portal Screen 1:
 * Welcome card with cyan corner wave, "Have an account", and "Continue with Google".
 */
@Composable
fun AdminWelcomeScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isGoogleSigningIn: Boolean = false,
    initialRememberLogin: Boolean = false,
    errorMessage: String? = null,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onHaveAccount: () -> Unit,
    onContinueWithGoogle: (rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val brandAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    var rememberLogin by rememberSaveable { mutableStateOf(initialRememberLogin) }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("admin_welcome_screen"),
            color = Color.Transparent
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DynamicAuroraBackground(
                    isDark = effectiveDark,
                    animationsEnabled = animationsEnabled
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthTopBar(
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        showBackButton = true,
                        backButtonTestTag = "admin_welcome_back_btn",
                        themeButtonTestTag = "admin_welcome_theme_btn",
                        langButtonTestTag = "admin_welcome_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(20.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AuthBrandHeader(
                                badgeText = AppStrings.get("auth_admin_portal_badge", currentLang),
                                badgeIcon = Icons.Default.AdminPanelSettings,
                                badgeAccent = secondaryAccent,
                                isDark = effectiveDark,
                                appTitle = "${AppStrings.get("admin_welcome_title", currentLang)} ${AppStrings.get("admin_welcome_to", currentLang)} ${AppStrings.get("app_title", currentLang)}",
                                subtitle = AppStrings.get("auth_admin_portal_subtitle", currentLang),
                                showLogoCircle = true
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            AuthPrimaryGradientButton(
                                text = AppStrings.get("admin_have_account_btn", currentLang),
                                enabled = !isGoogleSigningIn,
                                onClick = onHaveAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_welcome_login_btn")
                            )

                            AuthOrDivider(
                                label = AppStrings.get("auth_or_divider", currentLang),
                                isDark = effectiveDark
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = errorMessage,
                                    isError = true,
                                    textTestTag = "admin_welcome_error_text"
                                )
                            }

                            AuthGoogleButton(
                                text = AppStrings.get("admin_continue_google_btn", currentLang),
                                isDark = effectiveDark,
                                isLoading = isGoogleSigningIn,
                                onClick = { onContinueWithGoogle(rememberLogin) },
                                modifier = Modifier.testTag("admin_welcome_google_btn")
                            )

                            AuthRememberLoginToggle(
                                checked = rememberLogin,
                                onCheckedChange = { rememberLogin = it },
                                label = AppStrings.get("auth_remember_login", currentLang),
                                isDark = effectiveDark,
                                enabled = !isGoogleSigningIn,
                                testTag = "admin_welcome_remember_checkbox"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

/**
 * Administrator Portal Screen 2:
 * Full Login window with Email, Password, Forgot Password, Sign in button, and Continue with Google.
 */
@Composable
fun AdminLoginScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isSigningIn: Boolean = false,
    isGoogleSigningIn: Boolean = false,
    initialEmail: String = "",
    initialPassword: String = "",
    initialRememberLogin: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignIn: (email: String, password: String, rememberLogin: Boolean) -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onContinueWithGoogle: (rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val brandAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent

    var emailInput by rememberSaveable { mutableStateOf(initialEmail) }
    var passwordInput by rememberSaveable { mutableStateOf(initialPassword) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberLogin by rememberSaveable { mutableStateOf(initialRememberLogin) }

    val busy = isSigningIn || isGoogleSigningIn

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("admin_login_screen"),
            color = Color.Transparent
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DynamicAuroraBackground(
                    isDark = effectiveDark,
                    animationsEnabled = animationsEnabled
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthTopBar(
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        showBackButton = true,
                        backButtonTestTag = "admin_login_back_btn",
                        themeButtonTestTag = "admin_login_theme_btn",
                        langButtonTestTag = "admin_login_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(16.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AuthBrandHeader(
                                badgeText = AppStrings.get("auth_admin_portal_badge", currentLang),
                                badgeIcon = Icons.Default.AdminPanelSettings,
                                badgeAccent = secondaryAccent,
                                isDark = effectiveDark,
                                appTitle = AppStrings.get("app_title", currentLang),
                                title = AppStrings.get("auth_admin_portal_title", currentLang),
                                subtitle = AppStrings.get("auth_admin_portal_subtitle", currentLang),
                                showLogoCircle = true
                            )

                            AuthPillTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                placeholder = AppStrings.get("user_login_email_hint", currentLang),
                                leadingIcon = Icons.Outlined.Email,
                                isDark = effectiveDark,
                                isError = !errorMessage.isNullOrBlank(),
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                autofillKind = AuthAutofillKind.EMAIL,
                                modifier = Modifier.testTag("admin_login_email_field")
                            )

                            AuthPillTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                placeholder = AppStrings.get("user_login_password_hint", currentLang),
                                leadingIcon = Icons.Outlined.Lock,
                                isDark = effectiveDark,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                                isError = !errorMessage.isNullOrBlank(),
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                autofillKind = AuthAutofillKind.PASSWORD,
                                onImeAction = {
                                    if (!busy) {
                                        onSignIn(emailInput, passwordInput, rememberLogin)
                                    }
                                },
                                modifier = Modifier.testTag("admin_login_password_field")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuthRememberLoginToggle(
                                    checked = rememberLogin,
                                    onCheckedChange = { rememberLogin = it },
                                    label = AppStrings.get("auth_remember_login", currentLang),
                                    isDark = effectiveDark,
                                    enabled = !busy,
                                    testTag = "admin_login_remember_checkbox",
                                    modifier = Modifier.weight(1f, fill = false)
                                )

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !busy) {
                                            onForgotPassword(emailInput)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("admin_login_forgot_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = AppStrings.get("user_login_forgot_password", currentLang),
                                        color = brandAccent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = TextDecoration.Underline
                                    )
                                }
                            }

                            if (!errorMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = errorMessage,
                                    isError = true,
                                    textTestTag = "admin_login_error_text"
                                )
                            }

                            if (!infoMessage.isNullOrBlank()) {
                                AuthFeedbackBanner(
                                    message = infoMessage,
                                    isError = false,
                                    textTestTag = "admin_login_info_text"
                                )
                            }

                            AuthPrimaryGradientButton(
                                text = AppStrings.get(
                                    if (isSigningIn) "user_login_signing_in" else "user_login_sign_in_btn",
                                    currentLang
                                ),
                                isLoading = isSigningIn,
                                enabled = !busy,
                                onClick = { onSignIn(emailInput, passwordInput, rememberLogin) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_login_submit_btn")
                            )

                            AuthOrDivider(
                                label = AppStrings.get("auth_or_divider", currentLang),
                                isDark = effectiveDark
                            )

                            AuthGoogleButton(
                                text = AppStrings.get("admin_continue_google_btn", currentLang),
                                isDark = effectiveDark,
                                isLoading = isGoogleSigningIn,
                                onClick = { onContinueWithGoogle(rememberLogin) },
                                modifier = Modifier.testTag("admin_login_google_btn")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
