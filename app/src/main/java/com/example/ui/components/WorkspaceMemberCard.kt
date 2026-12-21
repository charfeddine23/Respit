package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun WorkspaceEmptyGlassCard(
    message: String,
    isDark: Boolean,
    textSecondary: Color,
    testTag: String,
    icon: ImageVector? = null,
    iconTint: Color = textSecondary
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
            .padding(24.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = if (isDark) 0.18f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = message,
                fontSize = 13.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun WorkspaceMemberLuxuryCard(
    member: WorkspaceMember,
    allPersonnel: List<Personnel>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    dateFormatter: SimpleDateFormat,
    onApprove: () -> Unit,
    onToggleRevoke: () -> Unit,
    onAssignPersonnel: () -> Unit,
    onDelete: () -> Unit
) {
    val statusTint = when (member.status) {
        WorkspaceMemberStatus.APPROVED -> EmeraldSuccess
        WorkspaceMemberStatus.PENDING -> AmberWarning
        WorkspaceMemberStatus.REVOKED -> RedDanger
    }
    val statusText = AppStrings.get(
        when (member.status) {
            WorkspaceMemberStatus.APPROVED -> "workspace_member_status_approved"
            WorkspaceMemberStatus.PENDING -> "workspace_member_status_pending"
            WorkspaceMemberStatus.REVOKED -> "workspace_member_status_revoked"
        },
        currentLang
    )
    val boundPerson = remember(member.boundPersonnelId, allPersonnel) {
        if (member.boundPersonnelId > 0L) {
            allPersonnel.firstOrNull { it.id == member.boundPersonnelId }
        } else null
    }
    val displayTitle = member.displayName.ifBlank { member.email.substringBefore('@') }
    val initials = remember(displayTitle) {
        val parts = displayTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "?"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
            .testTag("workspace_member_card_${member.memberUid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(statusTint.copy(alpha = if (isDark) 0.20f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = statusTint,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = member.email.ifBlank { member.memberUid },
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = statusTint.copy(alpha = if (isDark) 0.20f else 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Text(
                            text = statusText,
                            color = statusTint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (member.deviceInfo.isNotBlank() || member.lastActiveAtMillis > 0L) {
                val metaParts = buildList {
                    if (member.deviceInfo.isNotBlank()) add(member.deviceInfo)
                    if (member.lastActiveAtMillis > 0L) {
                        add("${AppStrings.get("workspace_last_active", currentLang)} ${dateFormatter.format(Date(member.lastActiveAtMillis))}")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = metaParts.joinToString("  •  "),
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = { if (!isLoading) onAssignPersonnel() },
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("workspace_bind_persona_${member.memberUid}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (boundPerson != null) Icons.Default.Lock else Icons.Default.Person,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (boundPerson != null) {
                            "${formatRank(boundPerson.rank, currentLang)} / ${boundPerson.getLocalizedName(currentLang)}"
                        } else {
                            AppStrings.get("workspace_member_unbound_label", currentLang)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (boundPerson != null) textPrimary else textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = AppStrings.get("workspace_assign_btn", currentLang),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.status == WorkspaceMemberStatus.PENDING) {
                    Button(
                        onClick = onApprove,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_approve_member_${member.memberUid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = contrastOnAccent(EmeraldSuccess),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("workspace_approve_btn", currentLang),
                            color = contrastOnAccent(EmeraldSuccess),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        onClick = { if (!isLoading) onToggleRevoke() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = RedDanger.copy(alpha = if (isDark) 0.16f else 0.10f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_reject_member_${member.memberUid}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = RedDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("workspace_revoke_btn", currentLang),
                                color = RedDanger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    val isRevoked = member.status == WorkspaceMemberStatus.REVOKED
                    val actionTint = if (isRevoked) EmeraldSuccess else CoralRedAccent
                    Surface(
                        onClick = { if (!isLoading) onToggleRevoke() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = actionTint.copy(alpha = if (isDark) 0.14f else 0.09f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_toggle_revoke_${member.memberUid}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (isRevoked) Icons.Default.Check else Icons.Default.Block,
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get(
                                    if (isRevoked) "workspace_restore_btn" else "workspace_revoke_btn",
                                    currentLang
                                ),
                                color = actionTint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        onClick = { if (!isLoading) onDelete() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = CoralRedAccent.copy(alpha = if (isDark) 0.14f else 0.09f),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("workspace_delete_member_${member.memberUid}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = AppStrings.get("delete", currentLang),
                                tint = CoralRedAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
