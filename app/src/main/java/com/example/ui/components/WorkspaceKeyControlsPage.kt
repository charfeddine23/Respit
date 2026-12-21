package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceActivationConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date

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
