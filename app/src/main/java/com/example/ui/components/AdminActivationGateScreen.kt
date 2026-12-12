package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

/**
 * Clean, streamlined Sub-Administrator Activation Gate:
 * Minimal unboxed header with compact account switcher, focused activation card (code + inline QR trigger),
 * and a quiet secondary workspace-request section.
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
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color(0xFFF8FAFC) else SlateTextPrimary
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

    val titleKey = when {
        isPaused -> "admin_gate_blocked_paused_title"
        isRevoked -> "admin_gate_blocked_revoked_title"
        isPending -> "admin_gate_pending_title"
        else -> "admin_gate_title"
    }
    val headerIcon = when {
        isPaused -> Icons.Default.PauseCircle
        isRevoked -> Icons.Default.Block
        isPending -> Icons.Default.HourglassTop
        else -> Icons.Default.AdminPanelSettings
    }
    val headerAccent = when {
        isPaused -> AmberWarning
        isRevoked -> RedDanger
        isPending -> secondaryAccent
        else -> brandAccent
    }
    val emailToShow = signedInEmail?.takeIf { it.isNotBlank() }
        ?: activationState.signedInEmail.takeIf { it.isNotBlank() }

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

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding()
                ) {
                    val availableHeight = maxHeight
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = availableHeight)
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

                        Spacer(modifier = Modifier.height(22.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Unboxed Editorial Hero
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    headerAccent.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                                                    secondaryAccent.copy(alpha = if (effectiveDark) 0.10f else 0.06f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = headerAccent.copy(alpha = 0.42f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = headerIcon,
                                        contentDescription = null,
                                        tint = headerAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Text(
                                    text = AppStrings.get(titleKey, currentLang),
                                    color = textPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )

                                // Compact Signed-In Account + Inline Switch Action
                                Surface(
                                    shape = CircleShape,
                                    color = if (effectiveDark) {
                                        Color.White.copy(alpha = 0.06f)
                                    } else {
                                        Color.White.copy(alpha = 0.78f)
                                    },
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = if (effectiveDark) {
                                            Color.White.copy(alpha = 0.14f)
                                        } else {
                                            brandAccent.copy(alpha = 0.22f)
                                        }
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        if (!emailToShow.isNullOrBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .weight(1f, fill = false)
                                                    .testTag("admin_gate_email_badge")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Email,
                                                    contentDescription = null,
                                                    tint = brandAccent,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = emailToShow,
                                                    color = textPrimary.copy(alpha = 0.90f),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = AppStrings.get("activation_signout_switch_google", currentLang),
                                                color = textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(end = 4.dp)
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(RedDanger.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                                                .clickable(enabled = !isChecking) { onSignOut() }
                                                .testTag("admin_gate_signout_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = AppStrings.get("activation_signout_switch_google", currentLang),
                                                tint = RedDanger,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            when {
                                isPaused || isRevoked -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(
                                                shape = RoundedCornerShape(24.dp),
                                                elevation = 6.dp,
                                                borderAlpha = 0.85f,
                                                isDark = effectiveDark,
                                                cornerRadius = 24.dp
                                            )
                                            .padding(18.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            if (!resolvedError.isNullOrBlank()) {
                                                AuthFeedbackBanner(
                                                    message = resolvedError,
                                                    isError = true,
                                                    textTestTag = "admin_gate_error_text"
                                                )
                                            }

                                            GatePrimaryActionButton(
                                                text = AppStrings.get("activation_refresh_status_btn", currentLang),
                                                isLoading = isChecking,
                                                enabled = !isChecking,
                                                primaryAccent = brandAccent,
                                                secondaryAccent = secondaryAccent,
                                                onClick = onRefreshStatus,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_gate_refresh_btn")
                                            )
                                        }
                                    }
                                }

                                isPending -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(
                                                shape = RoundedCornerShape(24.dp),
                                                elevation = 6.dp,
                                                borderAlpha = 0.85f,
                                                isDark = effectiveDark,
                                                cornerRadius = 24.dp
                                            )
                                            .padding(18.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            if (activationState.workspaceTitle.isNotBlank()) {
                                                Text(
                                                    text = activationState.workspaceTitle,
                                                    color = textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            Text(
                                                text = AppStrings.get("admin_gate_pending_subtitle", currentLang),
                                                color = textSecondary,
                                                fontSize = 13.sp,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 19.sp
                                            )

                                            GatePrimaryActionButton(
                                                text = AppStrings.get("activation_refresh_status_btn", currentLang),
                                                isLoading = isChecking,
                                                enabled = !isChecking,
                                                primaryAccent = brandAccent,
                                                secondaryAccent = secondaryAccent,
                                                onClick = onRefreshStatus,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_gate_refresh_btn")
                                            )

                                            GateSecondaryTonalButton(
                                                text = AppStrings.get("admin_gate_switch_to_code_btn", currentLang),
                                                icon = Icons.Default.Key,
                                                accent = brandAccent,
                                                effectiveDark = effectiveDark,
                                                enabled = !isChecking,
                                                onClick = { forceCodeEntry = true },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_gate_switch_to_code_btn")
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    // Primary Card: Activation Code + Inline QR Trigger
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(
                                                shape = RoundedCornerShape(24.dp),
                                                elevation = 6.dp,
                                                borderAlpha = 0.88f,
                                                isDark = effectiveDark,
                                                cornerRadius = 24.dp
                                            )
                                            .padding(18.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (activationState.issuedCode.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = EmeraldSuccess.copy(alpha = 0.12f),
                                                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = AppStrings.get("admin_gate_approved_suggested_hint", currentLang),
                                                            color = EmeraldSuccess,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = activationState.issuedCode,
                                                            color = textPrimary,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 15.sp,
                                                            letterSpacing = 1.4.sp
                                                        )
                                                    }
                                                }
                                            }

                                            // Code Input + Compact QR Tile on one clean row
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                GateCleanTextField(
                                                    value = codeInput,
                                                    onValueChange = { raw ->
                                                        val normalized = AdminActivationCodec.normalizeActivationCode(raw)
                                                        codeInput = normalized ?: raw.uppercase().take(22)
                                                    },
                                                    placeholder = AppStrings.get("admin_gate_code_hint", currentLang),
                                                    leadingIcon = Icons.Default.Key,
                                                    isDark = effectiveDark,
                                                    accent = brandAccent,
                                                    isError = !resolvedError.isNullOrBlank(),
                                                    keyboardType = KeyboardType.Ascii,
                                                    imeAction = ImeAction.Done,
                                                    onImeAction = {
                                                        if (!isChecking && codeInput.isNotBlank()) {
                                                            onActivateCode(codeInput)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("admin_gate_code_field")
                                                )

                                                Surface(
                                                    onClick = { showQrScanner = true },
                                                    enabled = !isChecking,
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = brandAccent.copy(alpha = if (effectiveDark) 0.14f else 0.10f),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        brandAccent.copy(alpha = if (effectiveDark) 0.36f else 0.28f)
                                                    ),
                                                    modifier = Modifier
                                                        .size(54.dp)
                                                        .testTag("admin_gate_scan_qr_btn")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.QrCodeScanner,
                                                            contentDescription = AppStrings.get("activation_scan_qr_btn", currentLang),
                                                            tint = brandAccent,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            if (!resolvedError.isNullOrBlank()) {
                                                AuthFeedbackBanner(
                                                    message = resolvedError,
                                                    isError = true,
                                                    textTestTag = "admin_gate_error_text"
                                                )
                                            }

                                            GatePrimaryActionButton(
                                                text = AppStrings.get(
                                                    if (isChecking) "activation_checking_btn" else "admin_gate_activate_btn",
                                                    currentLang
                                                ),
                                                isLoading = isChecking,
                                                enabled = !isChecking && codeInput.isNotBlank(),
                                                primaryAccent = brandAccent,
                                                secondaryAccent = secondaryAccent,
                                                onClick = { onActivateCode(codeInput) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_gate_activate_btn")
                                            )
                                        }
                                    }

                                    // Quiet Secondary Card: Request New Workspace
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(
                                                shape = RoundedCornerShape(22.dp),
                                                elevation = 2.dp,
                                                borderAlpha = 0.60f,
                                                isDark = effectiveDark,
                                                cornerRadius = 22.dp
                                            )
                                            .padding(horizontal = 18.dp, vertical = 16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                HorizontalDivider(
                                                    modifier = Modifier.weight(0.25f),
                                                    color = textSecondary.copy(alpha = 0.22f)
                                                )
                                                Text(
                                                    text = AppStrings.get("admin_gate_request_section", currentLang),
                                                    color = textSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                HorizontalDivider(
                                                    modifier = Modifier.weight(1f),
                                                    color = textSecondary.copy(alpha = 0.22f)
                                                )
                                            }

                                            GateCleanTextField(
                                                value = workspaceTitleInput,
                                                onValueChange = { workspaceTitleInput = it.take(80) },
                                                placeholder = AppStrings.get("admin_gate_workspace_hint", currentLang),
                                                leadingIcon = Icons.Default.Business,
                                                isDark = effectiveDark,
                                                accent = secondaryAccent,
                                                keyboardType = KeyboardType.Text,
                                                imeAction = ImeAction.Done,
                                                onImeAction = {
                                                    if (!isChecking) {
                                                        onSubmitRequest(workspaceTitleInput)
                                                    }
                                                },
                                                modifier = Modifier.testTag("admin_gate_workspace_field")
                                            )

                                            GateSecondaryTonalButton(
                                                text = AppStrings.get("admin_gate_send_request_btn", currentLang),
                                                icon = Icons.AutoMirrored.Filled.Send,
                                                accent = secondaryAccent,
                                                effectiveDark = effectiveDark,
                                                enabled = !isChecking,
                                                onClick = {
                                                    forceCodeEntry = false
                                                    onSubmitRequest(workspaceTitleInput)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_gate_request_btn")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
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

@Composable
private fun GateCleanTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    isDark: Boolean,
    accent: Color,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val containerColor = if (isDark) Color(0x7A0B1322) else Color(0xCCF8FAFC)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFCBD5E1)
    val textColor = if (isDark) Color(0xFFF8FAFC) else SlateTextPrimary
    val hintColor = if (isDark) Color(0xFF94A3B8) else SlateTextSecondary

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = hintColor,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = hintColor,
                modifier = Modifier.size(19.dp)
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onDone = { onImeAction() }
        ),
        isError = isError,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            errorContainerColor = containerColor,
            focusedBorderColor = accent,
            unfocusedBorderColor = borderColor,
            errorBorderColor = RedDanger,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            cursorColor = accent
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
    )
}

@Composable
private fun GatePrimaryActionButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val contentTint = contrastOnAccent(primaryAccent)
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(primaryAccent, secondaryAccent)
    )

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = contentTint,
            disabledContentColor = contentTint.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = primaryAccent.copy(alpha = 0.35f),
                spotColor = secondaryAccent.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(
                if (enabled) gradientBrush else Brush.horizontalGradient(
                    listOf(primaryAccent.copy(alpha = 0.35f), secondaryAccent.copy(alpha = 0.35f))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = contentTint,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) contentTint else contentTint.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GateSecondaryTonalButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    effectiveDark: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (effectiveDark) 0.12f else 0.08f),
        border = BorderStroke(
            width = 0.9.dp,
            color = accent.copy(alpha = if (effectiveDark) 0.34f else 0.28f)
        ),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
