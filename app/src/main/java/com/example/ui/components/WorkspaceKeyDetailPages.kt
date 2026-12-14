package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceActivationConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date

internal enum class WorkspaceKeySubPage {
    HOME,
    QR_AND_KEY,
    ROTATE_KEY,
    CONTROLS,
    MEMBERS,
    PENDING_REQUESTS,
    BIND_PERSONNEL
}

@Composable
internal fun WorkspaceSubPageTopBar(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean,
    textPrimary: Color,
    currentLang: AppLanguage,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 5.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 24.dp,
                        isDark = isDark,
                        accent = accentColor,
                        secondaryAccent = RoyalBlueAccent
                    )
                    .testTag("workspace_subpage_back_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AppStrings.get("back", currentLang),
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = if (isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = badgeColor.copy(alpha = if (isDark) 0.20f else 0.13f)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun WorkspaceLuxuryNavRow(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    testTag: String,
    badgeText: String? = null,
    badgeTint: Color = accentColor,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
    ) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.20f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = badgeTint.copy(alpha = if (isDark) 0.20f else 0.13f)
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeTint,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = textSecondary.copy(alpha = 0.75f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
internal fun WorkspaceQrKeyDetailPage(
    workspaceConfig: WorkspaceActivationConfig,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    statusLabel: String,
    statusColor: Color,
    capDisplay: String,
    compactDateFormatter: SimpleDateFormat,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenRotatePage: () -> Unit
) {
    val isExpired = workspaceConfig.isExpired()
    val buttonContentColor = contrastOnAccent(accentCyan)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_qr_key"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_nav_qr_key_title", currentLang),
            icon = Icons.Default.QrCode2,
            accentColor = accentCyan,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            badgeText = "Epoch #${workspaceConfig.keyEpoch}",
            badgeColor = RoyalBlueAccent,
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(26.dp),
                    elevation = 6.dp,
                    isDark = isDark,
                    cornerRadius = 26.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = if (isDark) 0.20f else 0.13f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                ActivationQrCodeImage(
                    keyCode = workspaceConfig.keyCode,
                    size = 210.dp,
                    contentDescription = AppStrings.get("workspace_qr_content_desc", currentLang),
                    modifier = Modifier.testTag("workspace_qr_code")
                )

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = workspaceConfig.keyCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.6.sp,
                        color = accentCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("workspace_key_code_text")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = textSecondary.copy(alpha = if (isDark) 0.14f else 0.09f)
                    ) {
                        Text(
                            text = "${AppStrings.get("workspace_key_capacity_label", currentLang)}: ${workspaceConfig.activeMembersCount} / $capDisplay",
                            color = textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    if (workspaceConfig.expiresAtMillis > 0L) {
                        Surface(
                            shape = CircleShape,
                            color = (if (isExpired) RedDanger else accentCyan)
                                .copy(alpha = if (isDark) 0.16f else 0.10f)
                        ) {
                            Text(
                                text = compactDateFormatter.format(Date(workspaceConfig.expiresAtMillis)),
                                color = if (isExpired) RedDanger else accentCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onCopy,
                        shape = RoundedCornerShape(16.dp),
                        color = accentCyan.copy(alpha = if (isDark) 0.16f else 0.11f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("workspace_copy_key_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("workspace_copy_key", currentLang),
                                color = accentCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onShare,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentCyan),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("workspace_share_key_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = buttonContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("workspace_share_key", currentLang),
                            color = buttonContentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!isLoading) {
            WorkspaceLuxuryNavRow(
                title = AppStrings.get("workspace_rotate_key_btn", currentLang),
                icon = Icons.Default.Autorenew,
                accentColor = CoralRedAccent,
                isDark = isDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                testTag = "workspace_rotate_key_btn",
                onClick = onOpenRotatePage
            )
        } else {
            WorkspaceLuxuryNavRow(
                title = AppStrings.get("workspace_rotate_key_btn", currentLang),
                icon = Icons.Default.Autorenew,
                accentColor = CoralRedAccent.copy(alpha = 0.5f),
                isDark = isDark,
                textPrimary = textPrimary.copy(alpha = 0.6f),
                textSecondary = textSecondary,
                testTag = "workspace_rotate_key_btn",
                onClick = {}
            )
        }
    }
}

@Composable
internal fun WorkspaceRotateKeyPage(
    currentKeyCode: String,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    onBack: () -> Unit,
    onKeepExisting: () -> Unit,
    onRevokeAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_rotate_key"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_rotate_dialog_title", currentLang),
            icon = Icons.Default.Autorenew,
            accentColor = CoralRedAccent,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(26.dp),
                    elevation = 6.dp,
                    isDark = isDark,
                    cornerRadius = 26.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(CoralRedAccent.copy(alpha = if (isDark) 0.20f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = null,
                        tint = CoralRedAccent,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = accentCyan.copy(alpha = if (isDark) 0.16f else 0.10f)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = currentKeyCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            color = accentCyan,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }

                Text(
                    text = AppStrings.get("workspace_rotate_dialog_desc", currentLang),
                    fontSize = 13.5.sp,
                    color = textSecondary,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onKeepExisting,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("workspace_rotate_keep_btn")
                ) {
                    Text(
                        text = AppStrings.get("workspace_rotate_keep_btn", currentLang),
                        color = contrastOnAccent(RoyalBlueAccent),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }

                Button(
                    onClick = onRevokeAll,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("workspace_rotate_revoke_btn")
                ) {
                    Text(
                        text = AppStrings.get("workspace_rotate_revoke_btn", currentLang),
                        color = contrastOnAccent(RedDanger),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun WorkspaceKeyControlsPage(
    workspaceConfig: WorkspaceActivationConfig,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    capDisplay: String,
    selectedExpiryHours: Long,
    dateFormatter: SimpleDateFormat,
    onBack: () -> Unit,
    onTogglePaused: () -> Unit,
    onToggleRequireApproval: () -> Unit,
    onSetExpiryHours: (Long) -> Unit,
    onSetMaxMembers: (Int) -> Unit
) {
    val isExpired = workspaceConfig.isExpired()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_controls"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_controls_title", currentLang),
            icon = Icons.Default.Tune,
            accentColor = RoyalBlueAccent,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            onBack = onBack
        )

        // Card 1: Access Toggles
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 5.dp,
                    isDark = isDark,
                    cornerRadius = 24.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = { if (!isLoading) onTogglePaused() },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        (if (workspaceConfig.paused) AmberWarning else EmeraldSuccess)
                                            .copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (workspaceConfig.paused) {
                                        Icons.Default.PauseCircle
                                    } else {
                                        Icons.Default.PlayCircle
                                    },
                                    contentDescription = null,
                                    tint = if (workspaceConfig.paused) AmberWarning else EmeraldSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = AppStrings.get("workspace_pause_toggle_title", currentLang),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get("workspace_pause_toggle_sub", currentLang),
                                    fontSize = 11.5.sp,
                                    color = textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = workspaceConfig.paused,
                            enabled = !isLoading,
                            onCheckedChange = { onTogglePaused() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AmberWarning
                            ),
                            modifier = Modifier.testTag("workspace_pause_switch")
                        )
                    }
                }

                HorizontalDivider(color = textSecondary.copy(alpha = 0.12f))

                Surface(
                    onClick = { if (!isLoading) onToggleRequireApproval() },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(RoyalBlueAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = RoyalBlueAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = AppStrings.get("workspace_approval_toggle_title", currentLang),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get(
                                        if (workspaceConfig.requireApproval) "workspace_mode_manual_sub"
                                        else "workspace_mode_auto_sub",
                                        currentLang
                                    ),
                                    fontSize = 11.5.sp,
                                    color = textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = workspaceConfig.requireApproval,
                            enabled = !isLoading,
                            onCheckedChange = { onToggleRequireApproval() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = RoyalBlueAccent
                            ),
                            modifier = Modifier.testTag("workspace_approval_switch")
                        )
                    }
                }
            }
        }

        // Card 2: Key Expiration
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 5.dp,
                    isDark = isDark,
                    cornerRadius = 24.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.get("workspace_expiry_title", currentLang),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    if (workspaceConfig.expiresAtMillis > 0L) {
                        Text(
                            text = "${AppStrings.get("workspace_expires_on", currentLang)} ${dateFormatter.format(Date(workspaceConfig.expiresAtMillis))}",
                            fontSize = 11.sp,
                            color = if (isExpired) RedDanger else accentCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                val expiryOptions = listOf(
                    0L to AppStrings.get("workspace_unlimited", currentLang),
                    24L to AppStrings.get("workspace_expiry_24h", currentLang),
                    168L to AppStrings.get("workspace_expiry_7d", currentLang),
                    720L to AppStrings.get("workspace_expiry_30d", currentLang)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = textSecondary.copy(alpha = if (isDark) 0.10f else 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        expiryOptions.forEach { (hours, label) ->
                            val isSelected = selectedExpiryHours == hours
                            Surface(
                                onClick = { if (!isLoading) onSetExpiryHours(hours) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    accentCyan.copy(alpha = if (isDark) 0.24f else 0.16f)
                                } else {
                                    Color.Transparent
                                },
                                border = if (isSelected) BorderStroke(1.dp, accentCyan.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("workspace_expiry_${hours}h")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) accentCyan else textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Max Linked Members
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 5.dp,
                    isDark = isDark,
                    cornerRadius = 24.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${AppStrings.get("workspace_max_members_title", currentLang)} (${workspaceConfig.activeMembersCount} / $capDisplay)",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )

                val capOptions = listOf(0, 5, 15, 30, 50)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = textSecondary.copy(alpha = if (isDark) 0.10f else 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        capOptions.forEach { cap ->
                            val label = if (cap == 0) {
                                AppStrings.get("workspace_unlimited", currentLang)
                            } else {
                                "$cap"
                            }
                            val isSelected = workspaceConfig.maxMembers == cap
                            Surface(
                                onClick = { if (!isLoading) onSetMaxMembers(cap) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    RoyalBlueAccent.copy(alpha = if (isDark) 0.24f else 0.16f)
                                } else {
                                    Color.Transparent
                                },
                                border = if (isSelected) BorderStroke(1.dp, RoyalBlueAccent.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(if (cap == 0) 1.5f else 1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("workspace_cap_$cap")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) RoyalBlueAccent else textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
