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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.util.AppLanguage
import com.example.util.AppStrings

private val BrandAmberGold = Color(0xFFF59E0B)
internal const val DEFAULT_USER_LOGIN_EMAIL = "charfeddine23aa@gmail.com"

/**
 * User Login Screen:
 * Password-only login bound to the default User email (no visible email box,
 * no Forgot Password, no Register, no Google, and no Guest Mode).
 */
@Composable
fun UserLoginScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isSigningIn: Boolean = false,
    initialPassword: String = "",
    initialRememberLogin: Boolean = false,
    errorMessage: String? = null,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignIn: (email: String, password: String, rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF8195AA) else Color(0xFF475569)

    var passwordInput by rememberSaveable { mutableStateOf(initialPassword) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberLogin by rememberSaveable { mutableStateOf(initialRememberLogin) }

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
                    Spacer(modifier = Modifier.height(24.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = AppStrings.get("app_title", currentLang),
                                color = BrandAmberGold,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = KufiArabicBrandFontFamily,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = AppStrings.get("user_login_title", currentLang),
                                    color = textPrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = AppStrings.get("user_login_subtitle", currentLang),
                                    color = textSecondary,
                                    fontSize = 13.5.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            AuthPillTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                placeholder = AppStrings.get("user_login_password_hint", currentLang),
                                leadingIcon = Icons.Outlined.Lock,
                                isDark = effectiveDark,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                onImeAction = {
                                    if (!isSigningIn) {
                                        onSignIn(DEFAULT_USER_LOGIN_EMAIL, passwordInput, rememberLogin)
                                    }
                                },
                                modifier = Modifier.testTag("user_login_password_field")
                            )

                            AuthRememberLoginToggle(
                                checked = rememberLogin,
                                onCheckedChange = { rememberLogin = it },
                                label = AppStrings.get("auth_remember_login", currentLang),
                                isDark = effectiveDark,
                                enabled = !isSigningIn,
                                testTag = "user_login_remember_checkbox"
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    color = RedDanger,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_login_error_text")
                                )
                            }

                            AuthPrimaryGradientButton(
                                text = AppStrings.get(
                                    if (isSigningIn) "user_login_signing_in" else "user_login_sign_in_btn",
                                    currentLang
                                ),
                                isLoading = isSigningIn,
                                onClick = { onSignIn(DEFAULT_USER_LOGIN_EMAIL, passwordInput, rememberLogin) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_login_submit_btn")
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
 * Administrator Portal Screen 1:
 * Welcome card with cyan corner wave, "Register now !", "Have an account",
 * "Continue with Google", and "Guest Mode".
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
    onRegisterNow: () -> Unit,
    onHaveAccount: () -> Unit,
    onContinueWithGoogle: (rememberLogin: Boolean) -> Unit,
    onGuestMode: (rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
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
                    Spacer(modifier = Modifier.height(24.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 34.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = AppStrings.get("admin_welcome_title", currentLang),
                                color = textPrimary,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("admin_welcome_to", currentLang),
                                    color = textPrimary,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${AppStrings.get("app_title", currentLang)} !",
                                    color = BrandAmberGold,
                                    fontSize = 29.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = KufiArabicBrandFontFamily
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            AuthPrimaryGradientButton(
                                text = AppStrings.get("admin_register_now_btn", currentLang),
                                enabled = !isGoogleSigningIn,
                                onClick = onRegisterNow,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .testTag("admin_welcome_register_btn")
                            )

                            AuthPrimaryGradientButton(
                                text = AppStrings.get("admin_have_account_btn", currentLang),
                                enabled = !isGoogleSigningIn,
                                onClick = onHaveAccount,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .testTag("admin_welcome_login_btn")
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    color = RedDanger,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_welcome_error_text")
                                )
                            }

                            AuthGoogleButton(
                                text = AppStrings.get("admin_continue_google_btn", currentLang),
                                isDark = effectiveDark,
                                isLoading = isGoogleSigningIn,
                                onClick = { onContinueWithGoogle(rememberLogin) },
                                modifier = Modifier.testTag("admin_welcome_google_btn")
                            )

                            AuthGuestModeButton(
                                text = AppStrings.get("admin_guest_mode_btn", currentLang),
                                isDark = effectiveDark,
                                onClick = { onGuestMode(rememberLogin) },
                                modifier = Modifier.testTag("admin_welcome_guest_btn")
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
 * Full Login window with Register link, Sign in button, Continue with Google, and Guest Mode.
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
    onNavigateToRegister: () -> Unit,
    onContinueWithGoogle: (rememberLogin: Boolean) -> Unit,
    onGuestMode: (rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF8195AA) else Color(0xFF475569)
    val cyanLink = if (effectiveDark) Color(0xFF14E0F5) else Color(0xFF0284C7)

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
                    Spacer(modifier = Modifier.height(20.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = AppStrings.get("app_title", currentLang),
                                color = BrandAmberGold,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = KufiArabicBrandFontFamily,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = AppStrings.get("user_login_title", currentLang),
                                    color = textPrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = AppStrings.get("user_login_subtitle", currentLang),
                                    color = textSecondary,
                                    fontSize = 13.5.sp
                                )
                            }

                            AuthPillTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                placeholder = AppStrings.get("user_login_email_hint", currentLang),
                                leadingIcon = Icons.Outlined.Email,
                                isDark = effectiveDark,
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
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
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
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

                                Text(
                                    text = AppStrings.get("user_login_forgot_password", currentLang),
                                    color = textSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = !busy) {
                                            onForgotPassword(emailInput)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("admin_login_forgot_btn")
                                )
                            }

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    color = RedDanger,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_login_error_text")
                                )
                            }

                            if (!infoMessage.isNullOrBlank()) {
                                Text(
                                    text = infoMessage,
                                    color = EmeraldSuccess,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_login_info_text")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = AppStrings.get("admin_register_link", currentLang),
                                    color = cyanLink,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = !busy) { onNavigateToRegister() }
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                        .testTag("admin_login_register_link")
                                )

                                AuthPrimaryGradientButton(
                                    text = AppStrings.get(
                                        if (isSigningIn) "user_login_signing_in" else "user_login_sign_in_btn",
                                        currentLang
                                    ),
                                    isLoading = isSigningIn,
                                    enabled = !busy,
                                    onClick = { onSignIn(emailInput, passwordInput, rememberLogin) },
                                    modifier = Modifier
                                        .fillMaxWidth(0.58f)
                                        .testTag("admin_login_submit_btn")
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            AuthGoogleButton(
                                text = AppStrings.get("admin_continue_google_btn", currentLang),
                                isDark = effectiveDark,
                                isLoading = isGoogleSigningIn,
                                onClick = { onContinueWithGoogle(rememberLogin) },
                                modifier = Modifier.testTag("admin_login_google_btn")
                            )

                            AuthGuestModeButton(
                                text = AppStrings.get("admin_guest_mode_btn", currentLang),
                                isDark = effectiveDark,
                                onClick = { onGuestMode(rememberLogin) },
                                modifier = Modifier.testTag("admin_login_guest_btn")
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
 * Administrator Portal Screen 3:
 * Register screen (Email, Password, Confirm Password, Register, link back to Login, Google & Guest Mode).
 */
@Composable
fun AdminRegisterScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isRegistering: Boolean = false,
    isGoogleSigningIn: Boolean = false,
    initialRememberLogin: Boolean = false,
    errorMessage: String? = null,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onRegister: (email: String, password: String, confirmPassword: String, rememberLogin: Boolean) -> Unit,
    onNavigateToLogin: () -> Unit,
    onContinueWithGoogle: (rememberLogin: Boolean) -> Unit,
    onGuestMode: (rememberLogin: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF8195AA) else Color(0xFF475569)
    val cyanLink = if (effectiveDark) Color(0xFF14E0F5) else Color(0xFF0284C7)

    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var confirmPasswordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberLogin by rememberSaveable { mutableStateOf(initialRememberLogin) }

    val busy = isRegistering || isGoogleSigningIn

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("admin_register_screen"),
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
                        backButtonTestTag = "admin_register_back_btn",
                        themeButtonTestTag = "admin_register_theme_btn",
                        langButtonTestTag = "admin_register_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(20.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = AppStrings.get("app_title", currentLang),
                                color = BrandAmberGold,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = KufiArabicBrandFontFamily,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = AppStrings.get("admin_register_title", currentLang),
                                    color = textPrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = AppStrings.get("admin_register_subtitle", currentLang),
                                    color = textSecondary,
                                    fontSize = 13.5.sp
                                )
                            }

                            AuthPillTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                placeholder = AppStrings.get("user_login_email_hint", currentLang),
                                leadingIcon = Icons.Outlined.Email,
                                isDark = effectiveDark,
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                modifier = Modifier.testTag("admin_register_email_field")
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
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Next,
                                modifier = Modifier.testTag("admin_register_password_field")
                            )

                            AuthPillTextField(
                                value = confirmPasswordInput,
                                onValueChange = { confirmPasswordInput = it },
                                placeholder = AppStrings.get("admin_confirm_password_hint", currentLang),
                                leadingIcon = Icons.Outlined.Lock,
                                isDark = effectiveDark,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                onImeAction = {
                                    if (!busy) {
                                        onRegister(emailInput, passwordInput, confirmPasswordInput, rememberLogin)
                                    }
                                },
                                modifier = Modifier.testTag("admin_register_confirm_field")
                            )

                            AuthRememberLoginToggle(
                                checked = rememberLogin,
                                onCheckedChange = { rememberLogin = it },
                                label = AppStrings.get("auth_remember_login", currentLang),
                                isDark = effectiveDark,
                                enabled = !busy,
                                testTag = "admin_register_remember_checkbox"
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    color = RedDanger,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_register_error_text")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = AppStrings.get("admin_have_account_login_link", currentLang),
                                    color = cyanLink,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = !busy) { onNavigateToLogin() }
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                        .testTag("admin_register_login_link")
                                )

                                AuthPrimaryGradientButton(
                                    text = AppStrings.get(
                                        if (isRegistering) "admin_registering" else "admin_register_btn",
                                        currentLang
                                    ),
                                    isLoading = isRegistering,
                                    enabled = !busy,
                                    onClick = {
                                        onRegister(emailInput, passwordInput, confirmPasswordInput, rememberLogin)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth(0.58f)
                                        .testTag("admin_register_submit_btn")
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            AuthGoogleButton(
                                text = AppStrings.get("admin_continue_google_btn", currentLang),
                                isDark = effectiveDark,
                                isLoading = isGoogleSigningIn,
                                onClick = { onContinueWithGoogle(rememberLogin) },
                                modifier = Modifier.testTag("admin_register_google_btn")
                            )

                            AuthGuestModeButton(
                                text = AppStrings.get("admin_guest_mode_btn", currentLang),
                                isDark = effectiveDark,
                                onClick = { onGuestMode(rememberLogin) },
                                modifier = Modifier.testTag("admin_register_guest_btn")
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
