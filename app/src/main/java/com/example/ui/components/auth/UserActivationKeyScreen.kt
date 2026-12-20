package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceActivationCodec
import com.example.ui.UserActivationPhase
import com.example.ui.UserActivationUiState
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings


/**
 * Mandatory User Workspace Activation Key Screen:
 * Users signed in with Google must enter or scan their Admin's XXXX-XXXX activation key
 * and hold APPROVED access before viewing any operational data.
 */
@Composable
fun UserActivationKeyScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = false,
    signedInEmail: String?,
    activationState: UserActivationUiState,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onActivateKey: (String) -> Unit,
    onRefreshPending: () -> Unit,
    onSwitchKey: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val brandAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    var keyInput by rememberSaveable { mutableStateOf(activationState.keyCode) }
    var showQrScanner by remember { mutableStateOf(false) }

    LaunchedEffect(activationState.keyCode) {
        if (activationState.keyCode.isNotBlank() && keyInput.isBlank()) {
            keyInput = activationState.keyCode
        }
    }

    val isChecking = activationState.phase == UserActivationPhase.CHECKING
    val isPendingApproval = activationState.phase == UserActivationPhase.PENDING_APPROVAL
    val resolvedError = activationState.errorKey?.let { errKey ->
        val base = AppStrings.get(errKey, currentLang)
        val detail = activationState.errorDetail
        if (!detail.isNullOrBlank() && errKey == "activation_error_unknown") "$base ($detail)" else base
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("user_activation_key_screen"),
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
                        backButtonTestTag = "user_activation_back_btn",
                        themeButtonTestTag = "user_activation_theme_btn",
                        langButtonTestTag = "user_activation_lang_btn",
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
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AuthBrandHeader(
                                badgeText = AppStrings.get(
                                    if (isPendingApproval) "activation_pending_badge" else "activation_key_badge",
                                    currentLang
                                ),
                                badgeIcon = if (isPendingApproval) Icons.Default.HourglassTop else Icons.Default.Key,
                                badgeAccent = if (isPendingApproval) RoyalBlueAccent else brandAccent,
                                isDark = effectiveDark,
                                appTitle = AppStrings.get("app_title", currentLang),
                                title = AppStrings.get(
                                    if (isPendingApproval) "activation_pending_title" else "activation_screen_title",
                                    currentLang
                                ),
                                subtitle = AppStrings.get(
                                    if (isPendingApproval) "activation_pending_subtitle" else "activation_screen_subtitle",
                                    currentLang
                                ),
                                showLogoCircle = true
                            )

                            if (!signedInEmail.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = EmeraldSuccess,
                                            secondaryAccent = brandAccent,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                        .testTag("user_activation_email_badge")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Email,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = signedInEmail,
                                            color = textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (isPendingApproval) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = RoyalBlueAccent.copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, RoyalBlueAccent.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (activationState.workspaceTitle.isNotBlank()) {
                                            Text(
                                                text = activationState.workspaceTitle,
                                                color = textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        if (activationState.keyCode.isNotBlank()) {
                                            Text(
                                                text = activationState.keyCode,
                                                color = brandAccent,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 18.sp,
                                                letterSpacing = 2.sp
                                            )
                                        }
                                        Text(
                                            text = AppStrings.get("activation_pending_hint", currentLang),
                                            color = textSecondary,
                                            fontSize = 12.5.sp,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }

                                AuthPrimaryGradientButton(
                                    text = AppStrings.get("activation_refresh_status_btn", currentLang),
                                    isLoading = isChecking,
                                    onClick = onRefreshPending,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_activation_refresh_btn")
                                )

                                OutlinedButton(
                                    onClick = {
                                        keyInput = ""
                                        onSwitchKey()
                                    },
                                    enabled = !isChecking,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("user_activation_switch_key_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = brandAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = AppStrings.get("activation_switch_key_btn", currentLang),
                                        color = brandAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                AuthPillTextField(
                                    value = keyInput,
                                    onValueChange = { raw ->
                                        val normalized = WorkspaceActivationCodec.normalizeActivationKey(raw)
                                        keyInput = normalized ?: raw.uppercase().take(16)
                                    },
                                    placeholder = AppStrings.get("activation_key_input_hint", currentLang),
                                    leadingIcon = Icons.Default.Key,
                                    isDark = effectiveDark,
                                    isError = !resolvedError.isNullOrBlank(),
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Done,
                                    onImeAction = {
                                        if (!isChecking && keyInput.isNotBlank()) {
                                            onActivateKey(keyInput)
                                        }
                                    },
                                    modifier = Modifier.testTag("user_activation_key_field")
                                )

                                OutlinedButton(
                                    onClick = { showQrScanner = true },
                                    enabled = !isChecking,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.2.dp, secondaryAccent.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("user_activation_scan_qr_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = null,
                                        tint = brandAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = AppStrings.get("activation_scan_qr_btn", currentLang),
                                        color = textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (!resolvedError.isNullOrBlank()) {
                                    AuthFeedbackBanner(
                                        message = resolvedError,
                                        isError = true,
                                        textTestTag = "user_activation_error_text"
                                    )
                                }

                                AuthPrimaryGradientButton(
                                    text = AppStrings.get(
                                        if (isChecking) "activation_checking_btn" else "activation_submit_btn",
                                        currentLang
                                    ),
                                    isLoading = isChecking,
                                    enabled = !isChecking && keyInput.isNotBlank(),
                                    onClick = { onActivateKey(keyInput) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_activation_submit_btn")
                                )
                            }

                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !isChecking,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("user_activation_signout_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = AppStrings.get("activation_signout_switch_google", currentLang),
                                    color = RedDanger,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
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
            onQrDetected = { detectedKey ->
                showQrScanner = false
                keyInput = detectedKey
                onActivateKey(detectedKey)
            },
            onDismiss = { showQrScanner = false }
        )
    }
}
