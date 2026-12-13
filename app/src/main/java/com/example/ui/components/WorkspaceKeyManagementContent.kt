package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MemberFilterOption {
    ALL,
    APPROVED,
    REVOKED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceKeyManagementContent(
    workspaceConfig: WorkspaceActivationConfig?,
    members: List<WorkspaceMember>,
    allPersonnel: List<Personnel>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean = false,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp,
    isFullScreenPage: Boolean = false,
    embeddedInHub: Boolean = false,
    onBack: () -> Unit,
    onEnsureInitialized: () -> Unit,
    onTogglePaused: () -> Unit,
    onToggleRequireApproval: () -> Unit,
    onSetExpiryHours: (Long) -> Unit,
    onSetMaxMembers: (Int) -> Unit,
    onRotateKey: (revokeExistingSessions: Boolean) -> Unit,
    onApproveMember: (String) -> Unit,
    onRevokeMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onAssignMemberPersonnel: (memberUid: String, personnelId: Long) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val dateFormatter = remember(currentLang) {
        SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault())
    }
    val compactDateFormatter = remember(currentLang) {
        SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault())
    }

    var showRotateDialog by remember { mutableStateOf(false) }
    var showQrExpandedDialog by remember { mutableStateOf(false) }
    var controlsExpanded by remember { mutableStateOf(false) }
    var memberSearchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(MemberFilterOption.ALL) }
    var memberPendingDelete by remember { mutableStateOf<WorkspaceMember?>(null) }
    var memberPendingAssign by remember { mutableStateOf<WorkspaceMember?>(null) }

    LaunchedEffect(workspaceConfig) {
        if (workspaceConfig == null) {
            onEnsureInitialized()
        }
    }

    fun copyKeyToClipboard(keyCode: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        clipboard.setText(AnnotatedString(keyCode))
        Toast.makeText(
            context,
            AppStrings.get("workspace_key_copied_toast", currentLang),
            Toast.LENGTH_SHORT
        ).show()
    }

    fun shareWorkspaceKey(keyCode: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val shareBody = String.format(
            Locale.getDefault(),
            AppStrings.get("workspace_share_message_fmt", currentLang),
            keyCode
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        context.startActivity(
            Intent.createChooser(
                sendIntent,
                AppStrings.get("workspace_share_key", currentLang)
            )
        )
    }

    if (showRotateDialog && workspaceConfig != null) {
        WorkspaceRotateKeyDialog(
            currentLang = currentLang,
            isDarkMode = effectiveDark,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            currentKeyCode = workspaceConfig.keyCode,
            onKeepExisting = {
                showRotateDialog = false
                onRotateKey(false)
            },
            onRevokeAll = {
                showRotateDialog = false
                onRotateKey(true)
            },
            onDismiss = { showRotateDialog = false }
        )
    }

    if (showQrExpandedDialog && workspaceConfig != null) {
        WorkspaceQrExpandedDialog(
            workspaceConfig = workspaceConfig,
            currentLang = currentLang,
            isDarkMode = effectiveDark,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onCopy = { copyKeyToClipboard(workspaceConfig.keyCode) },
            onShare = { shareWorkspaceKey(workspaceConfig.keyCode) },
            onDismiss = { showQrExpandedDialog = false }
        )
    }

    memberPendingDelete?.let { target ->
        LiquidGlassConfirmDialog(
            title = AppStrings.get("workspace_remove_member_title", currentLang),
            message = "${AppStrings.get("workspace_remove_member_desc", currentLang)}\n${target.displayName} (${target.email})",
            confirmText = AppStrings.get("delete", currentLang),
            cancelText = AppStrings.get("cancel", currentLang),
            icon = Icons.Default.DeleteOutline,
            accentColor = RedDanger,
            secondaryColor = CoralRedAccent,
            isDarkMode = effectiveDark,
            currentLang = currentLang,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            dialogTestTag = "workspace_remove_member_dialog",
            confirmTestTag = "workspace_confirm_remove_member",
            cancelTestTag = "workspace_cancel_remove_member",
            onConfirm = {
                onRemoveMember(target.memberUid)
                memberPendingDelete = null
            },
            onDismiss = { memberPendingDelete = null }
        )
    }

    memberPendingAssign?.let { target ->
        MemberPersonnelAssignmentDialog(
            member = target,
            allPersonnel = allPersonnel.filter { !it.isDeleted }.sortedBy { it.fullName },
            currentLang = currentLang,
            isDarkMode = effectiveDark,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onSelectPersonnel = { selectedId ->
                onAssignMemberPersonnel(target.memberUid, selectedId)
                memberPendingAssign = null
            },
            onDismiss = { memberPendingAssign = null }
        )
    }

    val scrollState = rememberScrollState()
    val pendingMembers = remember(members) { members.filter { it.status == WorkspaceMemberStatus.PENDING } }
    val managedMembers = remember(members) { members.filter { it.status != WorkspaceMemberStatus.PENDING } }
    val hasRevokedMembers = remember(managedMembers) {
        managedMembers.any { it.status == WorkspaceMemberStatus.REVOKED }
    }
    val hasApprovedMembers = remember(managedMembers) {
        managedMembers.any { it.status == WorkspaceMemberStatus.APPROVED }
    }
    val filteredManagedMembers = remember(managedMembers, memberSearchQuery, selectedFilter) {
        val query = memberSearchQuery.trim()
        managedMembers.filter { member ->
            val matchesFilter = when (selectedFilter) {
                MemberFilterOption.ALL -> true
                MemberFilterOption.APPROVED -> member.status == WorkspaceMemberStatus.APPROVED
                MemberFilterOption.REVOKED -> member.status == WorkspaceMemberStatus.REVOKED
            }
            val matchesQuery = query.isEmpty() ||
                member.displayName.contains(query, ignoreCase = true) ||
                member.email.contains(query, ignoreCase = true) ||
                member.deviceInfo.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = if (embeddedInHub) 10.dp else 16.dp)
            .testTag("settings_workspace_access_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!embeddedInHub && isFullScreenPage && topBarClearance > 0.dp) {
            Spacer(modifier = Modifier.height(topBarClearance))
        }

        if (!embeddedInHub) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        elevation = 5.dp,
                        isDark = effectiveDark,
                        cornerRadius = 22.dp
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                                isDark = effectiveDark,
                                accent = accentCyan,
                                secondaryAccent = RoyalBlueAccent
                            )
                            .testTag("workspace_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = AppStrings.get("back", currentLang),
                                tint = accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassPanel(
                                shape = RoundedCornerShape(13.dp),
                                cornerRadius = 13.dp,
                                isDark = effectiveDark,
                                accent = accentCyan,
                                secondaryAccent = RoyalBlueAccent,
                                isSelected = true,
                                softTintWhenSelected = true
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppStrings.get("workspace_key_management_title", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = AppStrings.get("workspace_key_management_sub", currentLang),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp)),
                color = accentCyan
            )
        }

        if (workspaceConfig == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(20.dp),
                        elevation = 4.dp,
                        isDark = effectiveDark,
                        cornerRadius = 20.dp
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = accentCyan)
                    Text(
                        text = AppStrings.get("workspace_initializing", currentLang),
                        color = textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val isExpired = workspaceConfig.isExpired()
            val statusColor = when {
                workspaceConfig.paused -> AmberWarning
                isExpired -> RedDanger
                else -> EmeraldSuccess
            }
            val statusLabel = AppStrings.get(
                when {
                    workspaceConfig.paused -> "workspace_status_paused"
                    isExpired -> "workspace_status_expired"
                    else -> "workspace_status_active"
                },
                currentLang
            )
            val capDisplay = if (workspaceConfig.maxMembers <= 0) {
                AppStrings.get("workspace_unlimited", currentLang)
            } else {
                "${workspaceConfig.maxMembers}"
            }

            // 1. Compact Executive Key & QR Hero Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 6.dp,
                        isDark = effectiveDark,
                        cornerRadius = 24.dp
                    )
                    .testTag("workspace_key_hero_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Key info on start + Tappable QR thumbnail on end
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = statusColor.copy(alpha = if (effectiveDark) 0.20f else 0.13f)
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
                                                .background(statusColor)
                                        )
                                        Text(
                                            text = statusLabel,
                                            color = statusColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = RoyalBlueAccent.copy(alpha = if (effectiveDark) 0.18f else 0.11f)
                                ) {
                                    Text(
                                        text = "Epoch #${workspaceConfig.keyEpoch}",
                                        color = RoyalBlueAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = workspaceConfig.keyCode,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 25.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.2.sp,
                                color = accentCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("workspace_key_code_text")
                            )

                            val metaSummary = buildString {
                                append("${workspaceConfig.activeMembersCount} / $capDisplay")
                                if (workspaceConfig.expiresAtMillis > 0L) {
                                    append("  •  ")
                                    append(compactDateFormatter.format(Date(workspaceConfig.expiresAtMillis)))
                                }
                            }
                            Text(
                                text = metaSummary,
                                fontSize = 11.5.sp,
                                color = if (isExpired) RedDanger else textSecondary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Compact Tappable QR Preview
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showQrExpandedDialog = true
                                }
                                .testTag("workspace_qr_code")
                        ) {
                            ActivationQrCodeImage(
                                keyCode = workspaceConfig.keyCode,
                                size = 84.dp,
                                contentDescription = AppStrings.get("workspace_qr_content_desc", currentLang)
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = AppStrings.get("workspace_qr_tap_hint", currentLang),
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Primary Action Row: Copy + Share + Compact Rotate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { copyKeyToClipboard(workspaceConfig.keyCode) },
                            shape = RoundedCornerShape(14.dp),
                            color = accentCyan.copy(alpha = if (effectiveDark) 0.16f else 0.11f),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("workspace_copy_key_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = accentCyan,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = AppStrings.get("workspace_copy_key", currentLang),
                                    color = accentCyan,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { shareWorkspaceKey(workspaceConfig.keyCode) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentCyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("workspace_share_key_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("workspace_share_key", currentLang),
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = {
                                if (!isLoading) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showRotateDialog = true
                                }
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            color = CoralRedAccent.copy(alpha = if (effectiveDark) 0.16f else 0.11f),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("workspace_rotate_key_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Autorenew,
                                    contentDescription = AppStrings.get("workspace_rotate_key_btn", currentLang),
                                    tint = CoralRedAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Collapsible Key Controls & Limits Card
            val remainingExpiryMillis = workspaceConfig.expiresAtMillis - System.currentTimeMillis()
            val selectedExpiryHours = when {
                workspaceConfig.expiresAtMillis <= 0L -> 0L
                remainingExpiryMillis <= 25L * 3600_000L -> 24L
                remainingExpiryMillis <= 169L * 3600_000L -> 168L
                else -> 720L
            }
            val expiryShortLabel = when (selectedExpiryHours) {
                24L -> AppStrings.get("workspace_expiry_24h", currentLang)
                168L -> AppStrings.get("workspace_expiry_7d", currentLang)
                720L -> AppStrings.get("workspace_expiry_30d", currentLang)
                else -> AppStrings.get("workspace_unlimited", currentLang)
            }
            val joinStateShort = if (workspaceConfig.paused) {
                AppStrings.get("workspace_status_paused", currentLang)
            } else {
                AppStrings.get("workspace_controls_open", currentLang)
            }
            val approvalShort = if (workspaceConfig.requireApproval) {
                AppStrings.get("workspace_controls_manual_short", currentLang)
            } else {
                AppStrings.get("workspace_controls_auto_short", currentLang)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(20.dp),
                        elevation = 4.dp,
                        isDark = effectiveDark,
                        cornerRadius = 20.dp
                    )
                    .testTag("workspace_controls_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Accordion Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controlsExpanded = !controlsExpanded
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("workspace_controls_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoyalBlueAccent.copy(alpha = if (effectiveDark) 0.20f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = RoyalBlueAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = AppStrings.get("workspace_controls_title", currentLang),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$joinStateShort • $approvalShort • $expiryShortLabel",
                                fontSize = 11.sp,
                                color = if (workspaceConfig.paused) AmberWarning else textSecondary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(textSecondary.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (controlsExpanded) {
                                    Icons.Default.KeyboardArrowUp
                                } else {
                                    Icons.Default.KeyboardArrowDown
                                },
                                contentDescription = AppStrings.get("workspace_controls_title", currentLang),
                                tint = textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = controlsExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(color = textSecondary.copy(alpha = 0.14f))

                            // Pause New Joins (checked = workspaceConfig.paused)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isLoading) { onTogglePaused() }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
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
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = AppStrings.get("workspace_pause_toggle_title", currentLang),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                        Text(
                                            text = AppStrings.get("workspace_pause_toggle_sub", currentLang),
                                            fontSize = 11.sp,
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

                            HorizontalDivider(color = textSecondary.copy(alpha = 0.12f))

                            // Manual Join Approval
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isLoading) { onToggleRequireApproval() }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(RoyalBlueAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = RoyalBlueAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = AppStrings.get("workspace_approval_toggle_title", currentLang),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                        Text(
                                            text = AppStrings.get(
                                                if (workspaceConfig.requireApproval) "workspace_mode_manual_sub"
                                                else "workspace_mode_auto_sub",
                                                currentLang
                                            ),
                                            fontSize = 11.sp,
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

                            HorizontalDivider(color = textSecondary.copy(alpha = 0.12f))

                            // Expiry Segmented Pill Selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = AppStrings.get("workspace_expiry_title", currentLang),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    if (workspaceConfig.expiresAtMillis > 0L) {
                                        Text(
                                            text = "${AppStrings.get("workspace_expires_on", currentLang)} ${dateFormatter.format(Date(workspaceConfig.expiresAtMillis))}",
                                            fontSize = 10.5.sp,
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
                                    color = textSecondary.copy(alpha = if (effectiveDark) 0.10f else 0.08f),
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
                                                    accentCyan.copy(alpha = if (effectiveDark) 0.24f else 0.16f)
                                                } else {
                                                    Color.Transparent
                                                },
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
                                                        fontSize = 11.sp,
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

                            HorizontalDivider(color = textSecondary.copy(alpha = 0.12f))

                            // Max Linked Members Segmented Pill Selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${AppStrings.get("workspace_max_members_title", currentLang)} (${workspaceConfig.activeMembersCount} / $capDisplay)",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                val capOptions = listOf(0, 5, 15, 30, 50)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = textSecondary.copy(alpha = if (effectiveDark) 0.10f else 0.08f),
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
                                                    RoyalBlueAccent.copy(alpha = if (effectiveDark) 0.24f else 0.16f)
                                                } else {
                                                    Color.Transparent
                                                },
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
                                                        fontSize = 11.sp,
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
            }

            // 3. Pending Join Requests Section
            if (pendingMembers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = AppStrings.get("workspace_pending_section", currentLang),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = AmberWarning.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${pendingMembers.size}",
                            color = AmberWarning,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                pendingMembers.forEach { member ->
                    WorkspaceMemberCard(
                        member = member,
                        allPersonnel = allPersonnel,
                        isLoading = isLoading,
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        accentColor = AmberWarning,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        dateFormatter = compactDateFormatter,
                        onApprove = { onApproveMember(member.memberUid) },
                        onToggleRevoke = { onRevokeMember(member.memberUid) },
                        onAssignPersonnel = { memberPendingAssign = member },
                        onDelete = { memberPendingDelete = member }
                    )
                }
            }

            // 4. Linked Users & Devices List
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    tint = accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = AppStrings.get("workspace_members_section", currentLang),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = accentCyan.copy(alpha = if (effectiveDark) 0.18f else 0.12f)
                ) {
                    Text(
                        text = "${managedMembers.size}",
                        color = accentCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                    )
                }
            }

            // Show lightweight search + status filter when team has 3+ members or mixed statuses
            if (managedMembers.size >= 3) {
                OutlinedTextField(
                    value = memberSearchQuery,
                    onValueChange = { memberSearchQuery = it },
                    placeholder = {
                        Text(
                            text = AppStrings.get("workspace_members_search_hint", currentLang),
                            fontSize = 12.5.sp,
                            color = textSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (memberSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { memberSearchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = AppStrings.get("cancel", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentCyan.copy(alpha = 0.65f),
                        unfocusedBorderColor = textSecondary.copy(alpha = 0.22f),
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_members_search_field")
                )
            }

            if (hasApprovedMembers && hasRevokedMembers) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val filterOptions = listOf(
                        MemberFilterOption.ALL to AppStrings.get("workspace_filter_all", currentLang),
                        MemberFilterOption.APPROVED to AppStrings.get("workspace_member_status_approved", currentLang),
                        MemberFilterOption.REVOKED to AppStrings.get("workspace_member_status_revoked", currentLang)
                    )
                    filterOptions.forEach { (option, label) ->
                        val isSelected = selectedFilter == option
                        val tint = when (option) {
                            MemberFilterOption.ALL -> accentCyan
                            MemberFilterOption.APPROVED -> EmeraldSuccess
                            MemberFilterOption.REVOKED -> RedDanger
                        }
                        Surface(
                            onClick = { selectedFilter = option },
                            shape = CircleShape,
                            color = if (isSelected) tint.copy(alpha = 0.18f) else textSecondary.copy(alpha = 0.08f),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) tint else textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (managedMembers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(18.dp),
                            elevation = 3.dp,
                            isDark = effectiveDark,
                            cornerRadius = 18.dp
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("workspace_members_empty", currentLang),
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (filteredManagedMembers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(18.dp),
                            elevation = 3.dp,
                            isDark = effectiveDark,
                            cornerRadius = 18.dp
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("workspace_no_matching_members", currentLang),
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                filteredManagedMembers.forEach { member ->
                    WorkspaceMemberCard(
                        member = member,
                        allPersonnel = allPersonnel,
                        isLoading = isLoading,
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        accentColor = accentCyan,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        dateFormatter = compactDateFormatter,
                        onApprove = { onApproveMember(member.memberUid) },
                        onToggleRevoke = {
                            if (member.status == WorkspaceMemberStatus.REVOKED) {
                                onApproveMember(member.memberUid)
                            } else {
                                onRevokeMember(member.memberUid)
                            }
                        },
                        onAssignPersonnel = { memberPendingAssign = member },
                        onDelete = { memberPendingDelete = member }
                    )
                }
            }
        }

        if (isFullScreenPage) {
            Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
        }
    }
}

@Composable
private fun WorkspaceMemberCard(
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
                shape = RoundedCornerShape(20.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 20.dp
            )
            .testTag("workspace_member_card_${member.memberUid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Identity Row with Initials Avatar + Status Pill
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
                            .size(42.dp)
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
                            fontSize = 14.sp,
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

            // Compact Single-Line Device + Last Active Metadata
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

            // Clean Personnel Profile Binding Strip
            Surface(
                onClick = { if (!isLoading) onAssignPersonnel() },
                shape = RoundedCornerShape(13.dp),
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

            // Clean Tonal Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.status == WorkspaceMemberStatus.PENDING) {
                    Button(
                        onClick = onApprove,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_approve_member_${member.memberUid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("workspace_approve_btn", currentLang),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        onClick = { if (!isLoading) onToggleRevoke() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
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

@Composable
private fun WorkspaceQrExpandedDialog(
    workspaceConfig: WorkspaceActivationConfig,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 400.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 16.dp
                    )
                    .testTag("workspace_qr_fullscreen_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.get("workspace_qr_content_desc", currentLang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("cancel", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    ActivationQrCodeImage(
                        keyCode = workspaceConfig.keyCode,
                        size = 230.dp,
                        contentDescription = AppStrings.get("workspace_qr_content_desc", currentLang)
                    )

                    Text(
                        text = workspaceConfig.keyCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp,
                        color = accentCyan
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onCopy,
                            shape = RoundedCornerShape(14.dp),
                            color = accentCyan.copy(alpha = if (effectiveDark) 0.16f else 0.11f),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = accentCyan,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = AppStrings.get("workspace_copy_key", currentLang),
                                    color = accentCyan,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = onShare,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentCyan),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("workspace_share_key", currentLang),
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceRotateKeyDialog(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean,
    currentKeyCode: String,
    onKeepExisting: () -> Unit,
    onRevokeAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 440.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 16.dp
                    )
                    .testTag("workspace_rotate_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = null,
                                tint = CoralRedAccent
                            )
                            Text(
                                text = AppStrings.get("workspace_rotate_dialog_title", currentLang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("cancel", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    Text(
                        text = "${AppStrings.get("workspace_rotate_dialog_desc", currentLang)} ($currentKeyCode)",
                        fontSize = 13.sp,
                        color = textSecondary,
                        lineHeight = 19.sp
                    )

                    Button(
                        onClick = onKeepExisting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_rotate_keep_btn")
                    ) {
                        Text(
                            text = AppStrings.get("workspace_rotate_keep_btn", currentLang),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onRevokeAll,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_rotate_revoke_btn")
                    ) {
                        Text(
                            text = AppStrings.get("workspace_rotate_revoke_btn", currentLang),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberPersonnelAssignmentDialog(
    member: WorkspaceMember,
    allPersonnel: List<Personnel>,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean,
    onSelectPersonnel: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 440.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 16.dp
                    )
                    .testTag("workspace_assign_persona_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("workspace_assign_dialog_title", currentLang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = member.displayName.ifBlank { member.email },
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("cancel", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    if (member.boundPersonnelId > 0L) {
                        OutlinedButtonCompat(
                            onClick = { onSelectPersonnel(0L) },
                            borderColor = AmberWarning.copy(alpha = 0.7f),
                            testTag = "workspace_unbind_persona_btn"
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = AppStrings.get("workspace_unbind_persona_btn", currentLang),
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(allPersonnel, key = { it.id }) { person ->
                            val selected = member.boundPersonnelId == person.id
                            Surface(
                                onClick = { onSelectPersonnel(person.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accentCyan.copy(alpha = 0.16f) else accentCyan.copy(alpha = 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accentCyan else textSecondary.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = person.getLocalizedName(currentLang),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = textPrimary
                                        )
                                        Text(
                                            text = "${formatRank(person.rank, currentLang)} • ${person.registrationNumber}",
                                            fontSize = 11.5.sp,
                                            color = textSecondary
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldSuccess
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
}

@Composable
private fun OutlinedButtonCompat(
    onClick: () -> Unit,
    borderColor: Color,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}
