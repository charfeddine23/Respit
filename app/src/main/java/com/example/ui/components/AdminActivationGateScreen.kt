package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.HorizontalDivider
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
import com.example.cloud.AdminActivationCodec
import com.example.ui.AdminActivationPhase
import com.example.ui.AdminActivationUiState
import com.example.ui.theme.AmberWarning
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
 * Mandatory Gate for Sub-Administrators:
 * Allows submitting a request to the Super Admin OR entering/QR-scanning a 16-char XXXX-XXXX-XXXX-XXXX code.
 * Handles Pending Approval, Paused, and Revoked states cleanly.
 */
@Composable
fun AdminActivationGateScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = false,
    signedInEmail: String?,
    activationState: AdminActivationUiState,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onActivateCode: (String) -> Unit,
    onSubmitRequest: (String) -> Unit,
    onRefreshStatus: () -> Unit,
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

    var codeInput by rememberSaveable { mutableStateOf(activationState.issuedCode) }
    var workspaceTitleInput by rememberSaveable { mutableStateOf(activationState.workspaceTitle) }
    var forceCodeEntry by rememberSaveable { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }

    LaunchedEffect(activationState.issuedCode) {
        if (activationState.issuedCode.isNotBlank() && codeInput.isBlank()) {
            codeInput = activationState.issuedCode
        }
    }
    LaunchedEffect(activationState.workspaceTitle) {
        if (activationState.workspaceTitle.isNotBlank() && workspaceTitleInput.isBlank()) {
            workspaceTitleInput = activationState.workspaceTitle
        }
    }

    val isChecking = activationState.phase == AdminActivationPhase.CHECKING
    val isPending = activationState.phase == AdminActivationPhase.PENDING_APPROVAL && !forceCodeEntry
    val isPaused = activationState.phase == AdminActivationPhase.BLOCKED_PAUSED
    val isRevoked = activationState.phase == AdminActivationPhase.BLOCKED_REVOKED

    val resolvedError = activationState.errorKey?.let { errKey ->
        val base = AppStrings.get(errKey, currentLang)
        val detail = activationState.errorDetail
        if (!detail.isNullOrBlank() && errKey == "activation_error_unknown") "$base ($detail)" else base
    }

    val badgeKey = when {
        isPending -> "admin_gate_pending_badge"
        else -> "admin_gate_badge"
    }
    val titleKey = when {
        isPaused -> "admin_gate_blocked_paused_title"
        isRevoked -> "admin_gate_blocked_revoked_title"
        isPending -> "admin_gate_pending_title"
        else -> "admin_gate_title"
    }
    val subtitleKey = when {
        isPending -> "admin_gate_pending_subtitle"
        else -> "admin_gate_subtitle"
    }
    val badgeIcon = when {
        isPaused -> Icons.Default.PauseCircle
        isRevoked -> Icons.Default.Block
        isPending -> Icons.Default.HourglassTop
        else -> Icons.Default.AdminPanelSettings
    }
    val badgeAccent = when {
        isPaused -> AmberWarning
        isRevoked -> RedDanger
        isPending -> RoyalBlueAccent
        else -> secondaryAccent
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("admin_activation_gate_screen"),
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
                        backButtonTestTag = "admin_gate_back_btn",
                        themeButtonTestTag = "admin_gate_theme_btn",
                        langButtonTestTag = "admin_gate_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                    Spacer(modifier = Modifier.height(14.dp))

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
                                badgeText = AppStrings.get(badgeKey, currentLang),
                                badgeIcon = badgeIcon,
                                badgeAccent = badgeAccent,
                                isDark = effectiveDark,
                                appTitle = AppStrings.get("app_title", currentLang),
                                title = AppStrings.get(titleKey, currentLang),
                                subtitle = AppStrings.get(subtitleKey, currentLang),
                                showLogoCircle = true
                            )

                            val emailToShow = signedInEmail?.takeIf { it.isNotBlank() }
                                ?: activationState.signedInEmail.takeIf { it.isNotBlank() }
                            if (!emailToShow.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = secondaryAccent,
                                            secondaryAccent = brandAccent,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                        .testTag("admin_gate_email_badge")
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
                                            tint = secondaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = emailToShow,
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

                            when {
                                isPaused || isRevoked -> {
                                    if (!resolvedError.isNullOrBlank()) {
                                        AuthFeedbackBanner(
                                            message = resolvedError,
                                            isError = true,
                                            textTestTag = "admin_gate_error_text"
                                        )
                                    }

                                    AuthPrimaryGradientButton(
                                        text = AppStrings.get("activation_refresh_status_btn", currentLang),
                                        isLoading = isChecking,
                                        onClick = onRefreshStatus,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gate_refresh_btn")
                                    )
                                }

                                isPending -> {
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
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                            Text(
                                                text = AppStrings.get("admin_gate_pending_subtitle", currentLang),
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
                                        onClick = onRefreshStatus,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gate_refresh_btn")
                                    )

                                    OutlinedButton(
                                        onClick = { forceCodeEntry = true },
                                        enabled = !isChecking,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("admin_gate_switch_to_code_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            tint = brandAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = AppStrings.get("admin_gate_switch_to_code_btn", currentLang),
                                            color = brandAccent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                else -> {
                                    if (activationState.issuedCode.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = EmeraldSuccess.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = AppStrings.get("admin_gate_approved_suggested_hint", currentLang),
                                                    color = EmeraldSuccess,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = activationState.issuedCode,
                                                    color = textPrimary,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp,
                                                    letterSpacing = 1.5.sp
                                                )
                                            }
                                        }
                                    }

                                    AuthPillTextField(
                                        value = codeInput,
                                        onValueChange = { raw ->
                                            val normalized = AdminActivationCodec.normalizeActivationCode(raw)
                                            codeInput = normalized ?: raw.uppercase().take(22)
                                        },
                                        placeholder = AppStrings.get("admin_gate_code_hint", currentLang),
                                        leadingIcon = Icons.Default.Key,
                                        isDark = effectiveDark,
                                        isError = !resolvedError.isNullOrBlank(),
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done,
                                        onImeAction = {
                                            if (!isChecking && codeInput.isNotBlank()) {
                                                onActivateCode(codeInput)
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_gate_code_field")
                                    )

                                    OutlinedButton(
                                        onClick = { showQrScanner = true },
                                        enabled = !isChecking,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.2.dp, secondaryAccent.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("admin_gate_scan_qr_btn")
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
                                            textTestTag = "admin_gate_error_text"
                                        )
                                    }

                                    AuthPrimaryGradientButton(
                                        text = AppStrings.get(
                                            if (isChecking) "activation_checking_btn" else "admin_gate_activate_btn",
                                            currentLang
                                        ),
                                        isLoading = isChecking,
                                        enabled = !isChecking && codeInput.isNotBlank(),
                                        onClick = { onActivateCode(codeInput) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gate_activate_btn")
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))
                                    HorizontalDivider(
                                        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = 0.12f)
                                    )

                                    Text(
                                        text = AppStrings.get("admin_gate_request_section", currentLang),
                                        color = textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    AuthPillTextField(
                                        value = workspaceTitleInput,
                                        onValueChange = { workspaceTitleInput = it.take(80) },
                                        placeholder = AppStrings.get("admin_gate_workspace_hint", currentLang),
                                        leadingIcon = Icons.Default.Business,
                                        isDark = effectiveDark,
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Done,
                                        onImeAction = {
                                            if (!isChecking) {
                                                onSubmitRequest(workspaceTitleInput)
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_gate_workspace_field")
                                    )

                                    OutlinedButton(
                                        onClick = {
                                            forceCodeEntry = false
                                            onSubmitRequest(workspaceTitleInput)
                                        },
                                        enabled = !isChecking,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.2.dp, secondaryAccent.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("admin_gate_request_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            tint = secondaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = AppStrings.get("admin_gate_send_request_btn", currentLang),
                                            color = secondaryAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !isChecking,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("admin_gate_signout_btn")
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
            normalizeScannedCode = { AdminActivationCodec.normalizeActivationCode(it) },
            onQrDetected = { detectedCode ->
                showQrScanner = false
                forceCodeEntry = true
                codeInput = detectedCode
                onActivateCode(detectedCode)
            },
            onDismiss = { showQrScanner = false }
        )
    }
}
