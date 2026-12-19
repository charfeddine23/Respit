package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Locale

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

    var currentSubPageName by rememberSaveable { mutableStateOf(WorkspaceKeySubPage.HOME.name) }
    var bindReturnPageName by rememberSaveable { mutableStateOf(WorkspaceKeySubPage.MEMBERS.name) }
    var bindTargetMemberUid by rememberSaveable { mutableStateOf<String?>(null) }
    var memberPendingDelete by remember { mutableStateOf<WorkspaceMember?>(null) }

    val currentSubPage = remember(currentSubPageName) {
        runCatching { WorkspaceKeySubPage.valueOf(currentSubPageName) }
            .getOrDefault(WorkspaceKeySubPage.HOME)
    }
    val bindReturnPage = remember(bindReturnPageName) {
        runCatching { WorkspaceKeySubPage.valueOf(bindReturnPageName) }
            .getOrDefault(WorkspaceKeySubPage.MEMBERS)
    }

    val navigateTo: (WorkspaceKeySubPage) -> Unit = { target ->
        currentSubPageName = target.name
    }

    val navigateSubPageBack: () -> Unit = {
        when (currentSubPage) {
            WorkspaceKeySubPage.BIND_PERSONNEL -> {
                bindTargetMemberUid = null
                navigateTo(bindReturnPage)
            }
            WorkspaceKeySubPage.ROTATE_KEY -> navigateTo(WorkspaceKeySubPage.QR_AND_KEY)
            WorkspaceKeySubPage.HOME -> onBack()
            else -> navigateTo(WorkspaceKeySubPage.HOME)
        }
    }

    BackHandler(enabled = currentSubPage != WorkspaceKeySubPage.HOME) {
        navigateSubPageBack()
    }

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

    val scrollState = rememberScrollState()
    val pendingMembers = remember(members) { members.filter { it.status == WorkspaceMemberStatus.PENDING } }
    val managedMembers = remember(members) { members.filter { it.status != WorkspaceMemberStatus.PENDING } }
    val bindTargetMember = remember(members, bindTargetMemberUid) {
        bindTargetMemberUid?.let { uid -> members.firstOrNull { it.memberUid == uid } }
    }

    LaunchedEffect(currentSubPage, bindTargetMember) {
        if (currentSubPage == WorkspaceKeySubPage.BIND_PERSONNEL && bindTargetMember == null) {
            navigateTo(bindReturnPage)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = if (embeddedInHub) 10.dp else 16.dp)
            .testTag("settings_workspace_access_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!embeddedInHub && isFullScreenPage && topBarClearance > 0.dp) {
            Spacer(modifier = Modifier.height(topBarClearance))
        }

        if (!embeddedInHub && currentSubPage == WorkspaceKeySubPage.HOME) {
            WorkspaceStandaloneTopBar(
                isDark = effectiveDark,
                accentCyan = accentCyan,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                currentLang = currentLang,
                onBack = onBack
            )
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
            WorkspaceInitializingCard(
                isDark = effectiveDark,
                accentCyan = accentCyan,
                textSecondary = textSecondary,
                currentLang = currentLang
            )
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
            val remainingExpiryMillis = workspaceConfig.expiresAtMillis - System.currentTimeMillis()
            val selectedExpiryHours = when {
                workspaceConfig.expiresAtMillis <= 0L -> 0L
                remainingExpiryMillis <= 25L * 3600_000L -> 24L
                remainingExpiryMillis <= 169L * 3600_000L -> 168L
                else -> 720L
            }
            val joinStateShort = if (workspaceConfig.paused) {
                AppStrings.get("workspace_status_paused", currentLang)
            } else {
                AppStrings.get("workspace_controls_open", currentLang)
            }
            val joinStateTint = if (workspaceConfig.paused) AmberWarning else EmeraldSuccess

            AnimatedContent(
                targetState = currentSubPage,
                transitionSpec = {
                    val isForward = targetState.ordinal >= initialState.ordinal
                    val enterSlide = slideInHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) { width -> if (isForward) width / 5 else -width / 5 } + fadeIn()
                    val exitSlide = slideOutHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) { width -> if (isForward) -width / 6 else width / 6 } + fadeOut()
                    enterSlide togetherWith exitSlide
                },
                label = "workspace_subpage_transition"
            ) { page ->
                when (page) {
                    WorkspaceKeySubPage.HOME -> {
                        WorkspaceKeyHomePage(
                            workspaceConfig = workspaceConfig,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            accentCyan = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            statusLabel = statusLabel,
                            statusColor = statusColor,
                            controlsBadgeText = joinStateShort,
                            controlsBadgeTint = joinStateTint,
                            membersCount = managedMembers.size,
                            pendingCount = pendingMembers.size,
                            onCopy = { copyKeyToClipboard(workspaceConfig.keyCode) },
                            onShare = { shareWorkspaceKey(workspaceConfig.keyCode) },
                            onOpenQrPage = { navigateTo(WorkspaceKeySubPage.QR_AND_KEY) },
                            onOpenControlsPage = { navigateTo(WorkspaceKeySubPage.CONTROLS) },
                            onOpenMembersPage = { navigateTo(WorkspaceKeySubPage.MEMBERS) },
                            onOpenPendingPage = { navigateTo(WorkspaceKeySubPage.PENDING_REQUESTS) }
                        )
                    }

                    WorkspaceKeySubPage.QR_AND_KEY -> {
                        WorkspaceQrKeyDetailPage(
                            workspaceConfig = workspaceConfig,
                            isLoading = isLoading,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            accentCyan = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            statusLabel = statusLabel,
                            statusColor = statusColor,
                            capDisplay = capDisplay,
                            compactDateFormatter = compactDateFormatter,
                            onBack = navigateSubPageBack,
                            onCopy = { copyKeyToClipboard(workspaceConfig.keyCode) },
                            onShare = { shareWorkspaceKey(workspaceConfig.keyCode) },
                            onOpenRotatePage = { navigateTo(WorkspaceKeySubPage.ROTATE_KEY) }
                        )
                    }

                    WorkspaceKeySubPage.ROTATE_KEY -> {
                        WorkspaceRotateKeyPage(
                            currentKeyCode = workspaceConfig.keyCode,
                            isLoading = isLoading,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            accentCyan = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onBack = navigateSubPageBack,
                            onKeepExisting = {
                                onRotateKey(false)
                                navigateTo(WorkspaceKeySubPage.QR_AND_KEY)
                            },
                            onRevokeAll = {
                                onRotateKey(true)
                                navigateTo(WorkspaceKeySubPage.QR_AND_KEY)
                            }
                        )
                    }

                    WorkspaceKeySubPage.CONTROLS -> {
                        WorkspaceKeyControlsPage(
                            workspaceConfig = workspaceConfig,
                            isLoading = isLoading,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            accentCyan = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            capDisplay = capDisplay,
                            selectedExpiryHours = selectedExpiryHours,
                            dateFormatter = dateFormatter,
                            onBack = navigateSubPageBack,
                            onTogglePaused = onTogglePaused,
                            onToggleRequireApproval = onToggleRequireApproval,
                            onSetExpiryHours = onSetExpiryHours,
                            onSetMaxMembers = onSetMaxMembers
                        )
                    }

                    WorkspaceKeySubPage.MEMBERS -> {
                        WorkspaceMembersListPage(
                            managedMembers = managedMembers,
                            allPersonnel = allPersonnel,
                            isLoading = isLoading,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            accentCyan = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            dateFormatter = compactDateFormatter,
                            onBack = navigateSubPageBack,
                            onApproveMember = onApproveMember,
                            onRevokeMember = onRevokeMember,
                            onOpenBindPersonnel = { member ->
                                bindTargetMemberUid = member.memberUid
                                bindReturnPageName = WorkspaceKeySubPage.MEMBERS.name
                                navigateTo(WorkspaceKeySubPage.BIND_PERSONNEL)
                            },
                            onRequestDeleteMember = { memberPendingDelete = it }
                        )
                    }

                    WorkspaceKeySubPage.PENDING_REQUESTS -> {
                        WorkspacePendingRequestsPage(
                            pendingMembers = pendingMembers,
                            allPersonnel = allPersonnel,
                            isLoading = isLoading,
                            currentLang = currentLang,
                            isDark = effectiveDark,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            dateFormatter = compactDateFormatter,
                            onBack = navigateSubPageBack,
                            onApproveMember = onApproveMember,
                            onRevokeMember = onRevokeMember,
                            onOpenBindPersonnel = { member ->
                                bindTargetMemberUid = member.memberUid
                                bindReturnPageName = WorkspaceKeySubPage.PENDING_REQUESTS.name
                                navigateTo(WorkspaceKeySubPage.BIND_PERSONNEL)
                            },
                            onRequestDeleteMember = { memberPendingDelete = it }
                        )
                    }

                    WorkspaceKeySubPage.BIND_PERSONNEL -> {
                        val member = bindTargetMember
                        if (member != null) {
                            val claimedByOtherMemberIds = remember(members, member.memberUid) {
                                members
                                    .filter {
                                        it.memberUid != member.memberUid &&
                                            it.status != WorkspaceMemberStatus.REVOKED &&
                                            it.boundPersonnelId > 0L
                                    }
                                    .map { it.boundPersonnelId }
                                    .toSet()
                            }
                            WorkspaceBindPersonnelPage(
                                member = member,
                                allPersonnel = allPersonnel,
                                excludedPersonnelIds = claimedByOtherMemberIds,
                                currentLang = currentLang,
                                isDark = effectiveDark,
                                accentCyan = accentCyan,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onBack = navigateSubPageBack,
                                onSelectPersonnel = { selectedId ->
                                    onAssignMemberPersonnel(member.memberUid, selectedId)
                                    bindTargetMemberUid = null
                                    navigateTo(bindReturnPage)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isFullScreenPage) {
            Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
        }
    }
}

@Composable
private fun WorkspaceKeyHomePage(
    workspaceConfig: WorkspaceActivationConfig,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    statusLabel: String,
    statusColor: Color,
    controlsBadgeText: String,
    controlsBadgeTint: Color,
    membersCount: Int,
    pendingCount: Int,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenQrPage: () -> Unit,
    onOpenControlsPage: () -> Unit,
    onOpenMembersPage: () -> Unit,
    onOpenPendingPage: () -> Unit
) {
    val shareContentColor = contrastOnAccent(accentCyan)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal Luxury Hero Key Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(26.dp),
                    elevation = 6.dp,
                    isDark = isDark,
                    cornerRadius = 26.dp
                )
                .testTag("workspace_key_hero_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = RoyalBlueAccent.copy(alpha = if (isDark) 0.18f else 0.11f)
                    ) {
                        Text(
                            text = "Epoch #${workspaceConfig.keyEpoch}",
                            color = RoyalBlueAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = workspaceConfig.keyCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.2.sp,
                        color = accentCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("workspace_key_code_text")
                    )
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
                            tint = shareContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("workspace_share_key", currentLang),
                            color = shareContentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4 Clean Navigation Buttons to Dedicated Sub-Pages
        WorkspaceLuxuryNavRow(
            title = AppStrings.get("workspace_nav_qr_key_title", currentLang),
            icon = Icons.Default.QrCode2,
            accentColor = accentCyan,
            isDark = isDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            testTag = "workspace_nav_qr_key",
            onClick = onOpenQrPage
        )

        WorkspaceLuxuryNavRow(
            title = AppStrings.get("workspace_controls_title", currentLang),
            icon = Icons.Default.Tune,
            accentColor = RoyalBlueAccent,
            isDark = isDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            testTag = "workspace_nav_controls",
            badgeText = controlsBadgeText,
            badgeTint = controlsBadgeTint,
            onClick = onOpenControlsPage
        )

        WorkspaceLuxuryNavRow(
            title = AppStrings.get("workspace_members_section", currentLang),
            icon = Icons.Default.Group,
            accentColor = EmeraldSuccess,
            isDark = isDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            testTag = "workspace_nav_members",
            badgeText = "$membersCount",
            badgeTint = EmeraldSuccess,
            onClick = onOpenMembersPage
        )

        WorkspaceLuxuryNavRow(
            title = AppStrings.get("workspace_pending_section", currentLang),
            icon = Icons.Default.HourglassTop,
            accentColor = AmberWarning,
            isDark = isDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            testTag = "workspace_nav_pending",
            badgeText = "$pendingCount",
            badgeTint = AmberWarning,
            onClick = onOpenPendingPage
        )
    }
}

@Composable
private fun WorkspaceStandaloneTopBar(
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    currentLang: AppLanguage,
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
                        isDark = isDark,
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
                        isDark = isDark,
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

@Composable
private fun WorkspaceInitializingCard(
    isDark: Boolean,
    accentCyan: Color,
    textSecondary: Color,
    currentLang: AppLanguage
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
}
