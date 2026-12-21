package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Locale

@Composable
internal fun ConsoleTabChip(
    label: String,
    badgeCount: Int,
    badgeColor: Color,
    selected: Boolean,
    effectiveDark: Boolean,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .liquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                isDark = effectiveDark,
                accent = accent,
                isSelected = selected,
                softTintWhenSelected = true
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) textPrimary else textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(shape = CircleShape, color = badgeColor) {
                Text(
                    text = if (badgeCount > 99) "99+" else "$badgeCount",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
internal fun EmptyConsolePlaceholder(
    icon: ImageVector,
    message: String,
    textSecondary: Color,
    effectiveDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background((if (effectiveDark) Color.White else RoyalBlueAccent).copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = textSecondary, modifier = Modifier.size(28.dp))
            }
            Text(
                text = message,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun AdminRequestCard(
    request: AdminAccessRequest,
    dateText: String,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val (statusLabel, statusColor) = adminStatusBadge(request.status, currentLang)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_request_${request.applicantUid}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.displayName.ifBlank { request.email },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = request.email,
                        fontSize = 12.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = statusLabel, color = statusColor, effectiveDark = effectiveDark)
            }

            if (request.workspaceTitle.isNotBlank()) {
                Text(
                    text = request.workspaceTitle,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoyalBlueAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (request.deviceInfo.isNotBlank() || dateText.isNotBlank()) {
                Text(
                    text = listOf(request.deviceInfo, dateText).filter { it.isNotBlank() }.joinToString(" • "),
                    fontSize = 11.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (request.assignedCode.isNotBlank()) {
                CodeActionsRow(
                    code = request.assignedCode,
                    currentLang = currentLang,
                    effectiveDark = effectiveDark,
                    accent = EmeraldSuccess,
                    onCopy = { onCopyCode(request.assignedCode) },
                    onShare = onShareCode,
                    onShowQr = onShowQr
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (request.status != AdminAccountStatus.APPROVED && request.status != AdminAccountStatus.ACTIVE) {
                    Button(
                        onClick = onApprove,
                        enabled = !isActionLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("super_admin_approve_${request.applicantUid}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("super_admin_approve_issue_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (request.status == AdminAccountStatus.PENDING) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isActionLoading,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("super_admin_reject_${request.applicantUid}")
                    ) {
                        Text(
                            text = AppStrings.get("super_admin_reject_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberWarning
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("super_admin_delete_req_${request.applicantUid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = AppStrings.get("super_admin_delete_req_btn", currentLang),
                        tint = RedDanger
                    )
                }
            }
        }
    }
}

@Composable
internal fun ApprovedAdminCard(
    record: ApprovedAdminRecord,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onPauseToggle: () -> Unit,
    onRevokeToggle: () -> Unit,
    onRotateCode: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val (statusLabel, statusColor) = adminStatusBadge(record.status, currentLang)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_record_${record.adminUid}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.workspaceTitle.ifBlank { record.displayName.ifBlank { record.email } },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            AppStrings.get("super_admin_bound_email_fmt", currentLang),
                            record.email
                        ),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = statusLabel, color = statusColor, effectiveDark = effectiveDark)
            }

            CodeActionsRow(
                code = record.activationCode,
                currentLang = currentLang,
                effectiveDark = effectiveDark,
                accent = statusColor,
                onCopy = { onCopyCode(record.activationCode) },
                onShare = onShareCode,
                onShowQr = onShowQr
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isPaused = record.status == AdminAccountStatus.PAUSED
                val isRevoked = record.status == AdminAccountStatus.REVOKED
                OutlinedButton(
                    onClick = onPauseToggle,
                    enabled = !isActionLoading && !isRevoked,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_pause_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayCircle else Icons.Default.PauseCircle,
                        contentDescription = null,
                        tint = if (isPaused) EmeraldSuccess else AmberWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(if (isPaused) "super_admin_resume_btn" else "super_admin_pause_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPaused) EmeraldSuccess else AmberWarning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onRevokeToggle,
                    enabled = !isActionLoading,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_revoke_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = if (isRevoked) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = null,
                        tint = if (isRevoked) EmeraldSuccess else RedDanger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(if (isRevoked) "super_admin_reactivate_btn" else "super_admin_revoke_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRevoked) EmeraldSuccess else RedDanger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRotateCode,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("super_admin_rotate_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = AppStrings.get("super_admin_rotate_code_btn", currentLang),
                        tint = RoyalBlueAccent
                    )
                }
            }
        }
    }
}

@Composable
internal fun UnclaimedCodeCard(
    entry: AdminActivationCodeEntry,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val badgeColor = when {
        entry.revoked -> RedDanger
        entry.paused -> AmberWarning
        else -> RoyalBlueAccent
    }
    val badgeText = when {
        entry.revoked -> AppStrings.get("super_admin_status_revoked", currentLang)
        entry.paused -> AppStrings.get("super_admin_status_paused", currentLang)
        else -> AppStrings.get("super_admin_status_unclaimed", currentLang)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = (if (effectiveDark) Color.White else RoyalBlueAccent).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (entry.workspaceTitle.isNotBlank()) {
                        Text(
                            text = entry.workspaceTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            AppStrings.get("super_admin_bound_email_fmt", currentLang),
                            entry.targetEmail
                        ),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = badgeText, color = badgeColor, effectiveDark = effectiveDark)
            }
            CodeActionsRow(
                code = entry.code,
                currentLang = currentLang,
                effectiveDark = effectiveDark,
                accent = badgeColor,
                onCopy = onCopyCode,
                onShare = onShareCode,
                onShowQr = onShowQr
            )
        }
    }
}

@Composable
internal fun CodeActionsRow(
    code: String,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    accent: Color,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShowQr: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = if (effectiveDark) 0.14f else 0.09f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = AppStrings.get("super_admin_copy_code", currentLang),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = AppStrings.get("super_admin_share_code", currentLang),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onShowQr,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = AppStrings.get("super_admin_show_qr_btn", currentLang),
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun StatusBadgePill(label: String, color: Color, effectiveDark: Boolean) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

internal fun adminStatusBadge(status: AdminAccountStatus, lang: AppLanguage): Pair<String, Color> = when (status) {
    AdminAccountStatus.ACTIVE -> AppStrings.get("super_admin_status_active", lang) to EmeraldSuccess
    AdminAccountStatus.APPROVED -> AppStrings.get("super_admin_status_approved", lang) to RoyalBlueAccent
    AdminAccountStatus.PAUSED -> AppStrings.get("super_admin_status_paused", lang) to AmberWarning
    AdminAccountStatus.REVOKED -> AppStrings.get("super_admin_status_revoked", lang) to RedDanger
    AdminAccountStatus.PENDING -> AppStrings.get("super_admin_status_pending", lang) to AmberWarning
}
