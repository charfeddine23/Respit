package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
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
import java.util.Date
import java.util.Locale

enum class AccessRoleHubTab {
    OVERVIEW,
    WORKSPACE_KEY,
    USER_LOGS,
    SUPER_ADMIN
}

@Composable
fun AccessRoleHubContent(
    activeTab: AccessRoleHubTab,
    onSelectTab: (AccessRoleHubTab) -> Unit,
    isReadOnly: Boolean,
    isSuperAdmin: Boolean,
    signedInUserEmail: String?,
    selectedUserPersonnel: Personnel?,
    userWorkspaceKeyCode: String,
    cloudSyncState: CloudSyncStatusSnapshot,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    onBack: () -> Unit,
    onSwitchRole: () -> Unit,
    onLeaveWorkspace: (() -> Unit)?,
    workspaceConfig: WorkspaceActivationConfig?,
    workspaceMembers: List<WorkspaceMember>,
    workspacePersonnelList: List<Personnel>,
    isWorkspaceActionLoading: Boolean,
    onEnsureWorkspaceInitialized: () -> Unit,
    onToggleWorkspacePaused: () -> Unit,
    onToggleWorkspaceRequireApproval: () -> Unit,
    onSetWorkspaceExpiryHours: (Long) -> Unit,
    onSetWorkspaceMaxMembers: (Int) -> Unit,
    onRotateWorkspaceKey: (Boolean) -> Unit,
    onApproveWorkspaceMember: (String) -> Unit,
    onRevokeWorkspaceMember: (String) -> Unit,
    onRemoveWorkspaceMember: (String) -> Unit,
    onAssignWorkspaceMemberPersonnel: (String, Long) -> Unit,
    userAccessLogs: List<UserAccessLogEntry>,
    isUserAccessLogsLoading: Boolean,
    onRefreshUserAccessLogs: () -> Unit,
    onRequestClearUserAccessLogs: () -> Unit,
    adminAccessRequests: List<AdminAccessRequest>,
    adminActivationCodes: List<AdminActivationCodeEntry>,
    approvedAdmins: List<ApprovedAdminRecord>,
    isSuperAdminConsoleLoading: Boolean,
    isSuperAdminActionLoading: Boolean,
    onApproveAdminRequest: (String, (AdminActivationCodeEntry) -> Unit) -> Unit,
    onRejectOrDeleteAdminRequest: (String, Boolean) -> Unit,
    onIssueManualAdminCode: (String, String, (AdminActivationCodeEntry) -> Unit) -> Unit,
    onSetSubAdminStatus: (String, String, AdminAccountStatus) -> Unit,
    onRotateSubAdminCode: (String, String, String, String, (AdminActivationCodeEntry) -> Unit) -> Unit,
    accountPhotoUrl: String? = null,
    accountDisplayName: String? = null,
    effectiveDaysSinceDuty: Long = 0L,
    leaveRecordsCount: Int = 0,
    isBiometricEnabled: Boolean = false,
    dutyThresholdDays: Int = 45,
    isDriveSyncEnabled: Boolean = false,
    lastDriveBackupTime: Long = 0L,
    isUserPersonaLocked: Boolean = false,
    onTriggerCloudSync: () -> Unit = {},
    onChangeUserPersona: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val activeThemePreset = LocalThemePreset.current
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val accentCyan = activeThemePreset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val roleAccent = when {
        isReadOnly -> EmeraldSuccess
        isSuperAdmin -> PurpleAccent
        else -> RoyalBlueAccent
    }
    val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val dividerColor = if (effectiveDark) Color(0x28475569) else Color(0x30CBD5E1)

    val effectiveTab = remember(activeTab, isReadOnly, isSuperAdmin) {
        when {
            isReadOnly -> AccessRoleHubTab.OVERVIEW
            activeTab == AccessRoleHubTab.SUPER_ADMIN && !isSuperAdmin -> AccessRoleHubTab.OVERVIEW
            else -> activeTab
        }
    }

    val pendingJoinCount = remember(workspaceMembers) {
        workspaceMembers.count { it.status == WorkspaceMemberStatus.PENDING }
    }
    val approvedMembersCount = remember(workspaceMembers) {
        workspaceMembers.count { it.status == WorkspaceMemberStatus.APPROVED }
    }
    val pendingAdminRequestsCount = remember(adminAccessRequests) {
        adminAccessRequests.count { it.status == AdminAccountStatus.PENDING }
    }

    val bottomViewportClearance = if (isFullScreenPage) {
        maxOf(bottomDockClearance, 96.dp)
    } else {
        0.dp
    }
    val bottomScrollSpacer = 16.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_access_role_page")
    ) {
        if ((isFullScreenPage && topBarClearance > 0.dp) || !isReadOnly) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (isFullScreenPage) 12.dp else 16.dp,
                        bottom = if (!isReadOnly) 6.dp else 0.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isFullScreenPage && topBarClearance > 0.dp) {
                    Spacer(modifier = Modifier.height(topBarClearance))
                }

                // Integrated Segmented Hub Tabs (Admin & Super Admin only)
            if (!isReadOnly) {
                val tabScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(tabScrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccessRoleHubTabChip(
                        label = AppStrings.get("access_role_tab_overview", currentLang),
                        icon = Icons.Default.VerifiedUser,
                        badgeCount = 0,
                        badgeColor = roleAccent,
                        selected = effectiveTab == AccessRoleHubTab.OVERVIEW,
                        accent = roleAccent,
                        effectiveDark = effectiveDark,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        haptic = haptic,
                        onClick = { onSelectTab(AccessRoleHubTab.OVERVIEW) },
                        modifier = Modifier.testTag("access_role_tab_overview")
                    )

                    AccessRoleHubTabChip(
                        label = AppStrings.get("access_role_tab_workspace", currentLang),
                        icon = Icons.Default.Key,
                        badgeCount = pendingJoinCount,
                        badgeColor = AmberWarning,
                        selected = effectiveTab == AccessRoleHubTab.WORKSPACE_KEY,
                        accent = EmeraldSuccess,
                        effectiveDark = effectiveDark,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        haptic = haptic,
                        onClick = {
                            onEnsureWorkspaceInitialized()
                            onSelectTab(AccessRoleHubTab.WORKSPACE_KEY)
                        },
                        modifier = Modifier.testTag("access_role_tab_workspace")
                    )

                    AccessRoleHubTabChip(
                        label = AppStrings.get("access_role_tab_logs", currentLang),
                        icon = Icons.Default.History,
                        badgeCount = userAccessLogs.size,
                        badgeColor = RoyalBlueAccent,
                        selected = effectiveTab == AccessRoleHubTab.USER_LOGS,
                        accent = RoyalBlueAccent,
                        effectiveDark = effectiveDark,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        haptic = haptic,
                        onClick = {
                            onRefreshUserAccessLogs()
                            onSelectTab(AccessRoleHubTab.USER_LOGS)
                        },
                        modifier = Modifier.testTag("access_role_tab_logs")
                    )

                    if (isSuperAdmin) {
                        AccessRoleHubTabChip(
                            label = AppStrings.get("access_role_tab_super_admin", currentLang),
                            icon = Icons.Default.AdminPanelSettings,
                            badgeCount = pendingAdminRequestsCount,
                            badgeColor = AmberWarning,
                            selected = effectiveTab == AccessRoleHubTab.SUPER_ADMIN,
                            accent = PurpleAccent,
                            effectiveDark = effectiveDark,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            haptic = haptic,
                            onClick = { onSelectTab(AccessRoleHubTab.SUPER_ADMIN) },
                            modifier = Modifier.testTag("access_role_tab_super_admin")
                        )
                    }
                }
                }
            }
        }

        // Hub Body
        AnimatedContent(
            targetState = effectiveTab,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "accessRoleHubTabContent",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = bottomViewportClearance)
        ) { tab ->
            when (tab) {
                AccessRoleHubTab.OVERVIEW -> {
                    AccessRoleOverviewTab(
                        isReadOnly = isReadOnly,
                        isSuperAdmin = isSuperAdmin,
                        signedInUserEmail = signedInUserEmail,
                        accountPhotoUrl = accountPhotoUrl,
                        accountDisplayName = accountDisplayName,
                        selectedUserPersonnel = selectedUserPersonnel,
                        effectiveDaysSinceDuty = effectiveDaysSinceDuty,
                        leaveRecordsCount = leaveRecordsCount,
                        userWorkspaceKeyCode = userWorkspaceKeyCode,
                        cloudSyncState = cloudSyncState,
                        workspaceConfig = workspaceConfig,
                        isBiometricEnabled = isBiometricEnabled,
                        isNoScreenshotEnabled = isNoScreenshotEnabled,
                        dutyThresholdDays = dutyThresholdDays,
                        isDriveSyncEnabled = isDriveSyncEnabled,
                        lastDriveBackupTime = lastDriveBackupTime,
                        isUserPersonaLocked = isUserPersonaLocked,
                        pendingJoinCount = pendingJoinCount,
                        approvedMembersCount = approvedMembersCount,
                        userAccessLogs = userAccessLogs,
                        pendingAdminRequestsCount = pendingAdminRequestsCount,
                        approvedAdminsCount = approvedAdmins.size,
                        unclaimedCodesCount = remember(adminActivationCodes, approvedAdmins) {
                            val claimed = approvedAdmins.map { it.activationCode }.toSet()
                            adminActivationCodes.count { it.code !in claimed }
                        },
                        currentLang = currentLang,
                        isDarkMode = isDarkMode,
                        effectiveDark = effectiveDark,
                        roleAccent = roleAccent,
                        accentCyan = accentCyan,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        dividerColor = dividerColor,
                        bottomScrollSpacer = bottomScrollSpacer,
                        haptic = haptic,
                        onOpenWorkspaceTab = {
                            onEnsureWorkspaceInitialized()
                            onSelectTab(AccessRoleHubTab.WORKSPACE_KEY)
                        },
                        onOpenLogsTab = {
                            onRefreshUserAccessLogs()
                            onSelectTab(AccessRoleHubTab.USER_LOGS)
                        },
                        onOpenSuperAdminTab = {
                            onSelectTab(AccessRoleHubTab.SUPER_ADMIN)
                        },
                        onTriggerCloudSync = onTriggerCloudSync,
                        onChangeUserPersona = onChangeUserPersona,
                        onLeaveWorkspace = onLeaveWorkspace,
                        onSwitchRole = onSwitchRole
                    )
                }

                AccessRoleHubTab.WORKSPACE_KEY -> {
                    WorkspaceKeyManagementContent(
                        workspaceConfig = workspaceConfig,
                        members = workspaceMembers,
                        allPersonnel = workspacePersonnelList,
                        isLoading = isWorkspaceActionLoading,
                        currentLang = currentLang,
                        isDarkMode = isDarkMode,
                        isNoScreenshotEnabled = isNoScreenshotEnabled,
                        topBarClearance = 0.dp,
                        bottomDockClearance = 0.dp,
                        isFullScreenPage = false,
                        embeddedInHub = true,
                        onBack = { onSelectTab(AccessRoleHubTab.OVERVIEW) },
                        onEnsureInitialized = onEnsureWorkspaceInitialized,
                        onTogglePaused = onToggleWorkspacePaused,
                        onToggleRequireApproval = onToggleWorkspaceRequireApproval,
                        onSetExpiryHours = onSetWorkspaceExpiryHours,
                        onSetMaxMembers = onSetWorkspaceMaxMembers,
                        onRotateKey = onRotateWorkspaceKey,
                        onApproveMember = onApproveWorkspaceMember,
                        onRevokeMember = onRevokeWorkspaceMember,
                        onRemoveMember = onRemoveWorkspaceMember,
                        onAssignMemberPersonnel = onAssignWorkspaceMemberPersonnel
                    )
                }

                AccessRoleHubTab.USER_LOGS -> {
                    AccessRoleUserLogsTab(
                        userAccessLogs = userAccessLogs,
                        isLoading = isUserAccessLogsLoading,
                        currentLang = currentLang,
                        isDarkMode = isDarkMode,
                        effectiveDark = effectiveDark,
                        accentCyan = accentCyan,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        dividerColor = dividerColor,
                        bottomScrollSpacer = bottomScrollSpacer,
                        haptic = haptic,
                        onRefresh = onRefreshUserAccessLogs,
                        onRequestClear = onRequestClearUserAccessLogs
                    )
                }

                AccessRoleHubTab.SUPER_ADMIN -> {
                    SuperAdminConsolePanel(
                        requests = adminAccessRequests,
                        activationCodes = adminActivationCodes,
                        approvedAdmins = approvedAdmins,
                        isConsoleLoading = isSuperAdminConsoleLoading,
                        isActionLoading = isSuperAdminActionLoading,
                        currentLang = currentLang,
                        isDarkMode = isDarkMode,
                        isNoScreenshotEnabled = isNoScreenshotEnabled,
                        showDialogHeader = false,
                        bottomClearance = bottomScrollSpacer,
                        onApproveRequest = onApproveAdminRequest,
                        onRejectOrDeleteRequest = onRejectOrDeleteAdminRequest,
                        onIssueManualCode = onIssueManualAdminCode,
                        onSetSubAdminStatus = onSetSubAdminStatus,
                        onRotateCode = onRotateSubAdminCode,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessRoleOverviewTab(
    isReadOnly: Boolean,
    isSuperAdmin: Boolean,
    signedInUserEmail: String?,
    accountPhotoUrl: String?,
    accountDisplayName: String?,
    selectedUserPersonnel: Personnel?,
    effectiveDaysSinceDuty: Long,
    leaveRecordsCount: Int,
    userWorkspaceKeyCode: String,
    cloudSyncState: CloudSyncStatusSnapshot,
    workspaceConfig: WorkspaceActivationConfig?,
    isBiometricEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    dutyThresholdDays: Int,
    isDriveSyncEnabled: Boolean,
    lastDriveBackupTime: Long,
    isUserPersonaLocked: Boolean,
    pendingJoinCount: Int,
    approvedMembersCount: Int,
    userAccessLogs: List<UserAccessLogEntry>,
    pendingAdminRequestsCount: Int,
    approvedAdminsCount: Int,
    unclaimedCodesCount: Int,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    roleAccent: Color,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    dividerColor: Color,
    bottomScrollSpacer: Dp,
    haptic: HapticFeedback,
    onOpenWorkspaceTab: () -> Unit,
    onOpenLogsTab: () -> Unit,
    onOpenSuperAdminTab: () -> Unit,
    onTriggerCloudSync: () -> Unit,
    onChangeUserPersona: (() -> Unit)?,
    onLeaveWorkspace: (() -> Unit)?,
    onSwitchRole: () -> Unit
) {
    val overviewScroll = rememberScrollState()
    val resolvedEmailDisplay = signedInUserEmail?.takeIf { it.isNotBlank() }
        ?: cloudSyncState.signedInEmail?.takeIf { it.isNotBlank() }
        ?: if (!isReadOnly) AppStrings.get("access_role_local_guest_account", currentLang) else null
    val resolvedDisplayName = accountDisplayName?.trim()?.takeIf { it.isNotBlank() }
        ?: if (isReadOnly) {
            if (selectedUserPersonnel != null) {
                "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}"
            } else {
                AppStrings.get("role_user_badge", currentLang)
            }
        } else {
            AppStrings.get("greeting_admin_label", currentLang)
        }
    val accountIdentityDisplay = if (isReadOnly) {
        if (selectedUserPersonnel != null) {
            "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}"
        } else {
            resolvedDisplayName
        }
    } else {
        accountDisplayName?.trim()?.takeIf { it.isNotBlank() }
            ?: resolvedEmailDisplay
            ?: resolvedDisplayName
    }
    val accountTypeTitle = AppStrings.get(
        if (isReadOnly) "role_user_title" else "role_admin_title",
        currentLang
    )
    val accountBadge = AppStrings.get(
        if (isReadOnly) "role_user_badge" else "role_admin_badge",
        currentLang
    )
    val accountPermissionsDesc = AppStrings.get(
        if (isReadOnly) "role_user_desc" else "role_admin_desc",
        currentLang
    )
    val activeWorkspaceKey = if (isReadOnly) userWorkspaceKeyCode else workspaceConfig?.keyCode.orEmpty()
    val locale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }
    val dateTimeFormatter = remember(locale) { SimpleDateFormat("dd MMM yyyy • HH:mm", locale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(overviewScroll)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Account Identity & Role Glass Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 7.dp,
                    borderAlpha = 0.92f,
                    isDark = effectiveDark,
                    cornerRadius = 24.dp
                )
                .testTag("access_role_account_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_profile_hero_card")
            ) {
                // Gradient Top Banner with Google Avatar & Badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    roleAccent.copy(alpha = if (effectiveDark) 0.34f else 0.18f),
                                    accentCyan.copy(alpha = if (effectiveDark) 0.18f else 0.08f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GoogleAccountAvatar(
                            photoUrl = accountPhotoUrl,
                            contentDescription = resolvedDisplayName,
                            fallbackIcon = when {
                                isReadOnly -> Icons.Default.Person
                                isSuperAdmin -> Icons.Default.Security
                                else -> Icons.Default.AdminPanelSettings
                            },
                            fallbackIconTint = Color.White,
                            fallbackIconSize = 30.dp,
                            backgroundBrush = Brush.linearGradient(
                                listOf(
                                    roleAccent,
                                    if (isReadOnly) accentCyan else PurpleAccent
                                )
                            ),
                            modifier = Modifier
                                .size(60.dp)
                                .border(
                                    width = 1.5.dp,
                                    color = Color.White.copy(alpha = 0.55f),
                                    shape = CircleShape
                                )
                        )

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = AppStrings.get("access_role_account_section", currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = roleAccent
                            )
                            Text(
                                text = accountIdentityDisplay,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("access_role_account_email_text")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = roleAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f),
                                    border = BorderStroke(1.dp, roleAccent.copy(alpha = 0.40f)),
                                    modifier = Modifier.testTag("account_role_badge")
                                ) {
                                    Text(
                                        text = accountBadge,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = roleAccent,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                            .testTag("access_role_type_badge")
                                    )
                                }
                                if (!isReadOnly && isSuperAdmin) {
                                    Surface(
                                        shape = CircleShape,
                                        color = PurpleAccent.copy(alpha = if (effectiveDark) 0.26f else 0.14f),
                                        border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.42f)),
                                        modifier = Modifier.testTag("account_super_admin_badge")
                                    ) {
                                        Text(
                                            text = AppStrings.get("super_admin_badge", currentLang),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (effectiveDark) Color(0xFFD8B4FE) else PurpleAccent,
                                            modifier = Modifier
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                                .testTag("access_role_super_admin_badge")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Read-only notice + Identity Metadata Rows
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isReadOnly) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_readonly_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.14f else 0.09f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("role_readonly_notice", currentLang),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    Text(
                        text = AppStrings.get("account_identity_section", currentLang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary
                    )

                    HubInfoRow(
                        icon = Icons.Default.Person,
                        label = AppStrings.get("account_display_name_label", currentLang),
                        value = resolvedDisplayName,
                        accent = accentCyan,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        valueTestTag = "account_display_name_value"
                    )

                    if (!resolvedEmailDisplay.isNullOrBlank()) {
                        HubInfoRow(
                            icon = Icons.Default.Email,
                            label = AppStrings.get("account_email_label", currentLang),
                            value = resolvedEmailDisplay,
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            valueTestTag = "account_email_value"
                        )
                    }

                    if (activeWorkspaceKey.isNotBlank()) {
                        HubInfoRow(
                            icon = Icons.Default.Key,
                            label = AppStrings.get("account_workspace_key_label", currentLang),
                            value = activeWorkspaceKey,
                            accent = EmeraldSuccess,
                            valueColor = EmeraldSuccess,
                            isMonospace = true,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            valueTestTag = "account_workspace_key_value"
                        )
                    }

                    HubInfoRow(
                        icon = Icons.Default.VerifiedUser,
                        label = AppStrings.get("access_role_account_type_label", currentLang),
                        value = accountTypeTitle,
                        accent = roleAccent,
                        valueColor = roleAccent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        valueTestTag = "access_role_account_type_text"
                    )

                    HorizontalDivider(color = dividerColor)

                    // Permissions Scope + Capability Indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(roleAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = roleAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = AppStrings.get("access_role_permissions_label", currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary
                            )
                            Text(
                                text = accountPermissionsDesc,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = textPrimary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CapabilityBadgeChip(
                                    icon = if (isReadOnly) Icons.Default.Lock else Icons.Default.CheckCircle,
                                    label = AppStrings.get(
                                        if (isReadOnly) "access_role_cap_readonly" else "access_role_cap_edit_records",
                                        currentLang
                                    ),
                                    accent = if (isReadOnly) EmeraldSuccess else RoyalBlueAccent,
                                    effectiveDark = effectiveDark
                                )
                                CapabilityBadgeChip(
                                    icon = Icons.Default.CloudDone,
                                    label = AppStrings.get("access_role_cap_cloud_sync", currentLang),
                                    accent = accentCyan,
                                    effectiveDark = effectiveDark
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Linked Personnel Profile Card
        if (selectedUserPersonnel != null || (isReadOnly && onChangeUserPersona != null)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 5.dp,
                        isDark = effectiveDark,
                        cornerRadius = 24.dp
                    )
                    .testTag("account_linked_member_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = AppStrings.get("account_linked_member_section", currentLang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )

                    if (selectedUserPersonnel != null) {
                        val isEligible = selectedUserPersonnel.isReturnedToDuty &&
                            effectiveDaysSinceDuty >= dutyThresholdDays
                        val statusKey = when {
                            selectedUserPersonnel.status == LeaveStatus.AT_HOME -> "badge_at_home"
                            selectedUserPersonnel.status == LeaveStatus.RETURNING_TODAY -> "badge_returning_today"
                            selectedUserPersonnel.status == LeaveStatus.OVERDUE -> "badge_overdue"
                            selectedUserPersonnel.status == LeaveStatus.ON_DUTY && isEligible -> "badge_eligible"
                            selectedUserPersonnel.status == LeaveStatus.ON_DUTY -> "badge_on_duty"
                            else -> "badge_upcoming"
                        }

                        HubInfoRow(
                            icon = Icons.Default.Person,
                            label = AppStrings.get("account_display_name_label", currentLang),
                            value = selectedUserPersonnel.getLocalizedName(currentLang),
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                        HubInfoRow(
                            icon = Icons.Default.MilitaryTech,
                            label = AppStrings.get("rank_label", currentLang),
                            value = formatRank(selectedUserPersonnel.rank, currentLang),
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                        HubInfoRow(
                            icon = Icons.Default.Badge,
                            label = AppStrings.get("reg_number_label", currentLang),
                            value = selectedUserPersonnel.registrationNumber,
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                        if (selectedUserPersonnel.wilaya.isNotBlank()) {
                            HubInfoRow(
                                icon = Icons.Default.LocationOn,
                                label = AppStrings.get("wilaya_label", currentLang).trimEnd(':'),
                                value = formatWilaya(selectedUserPersonnel.wilaya, currentLang, includeCode = true),
                                accent = accentCyan,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }
                        HubInfoRow(
                            icon = Icons.Default.Schedule,
                            label = AppStrings.get("personnel_leave_section_title", currentLang),
                            value = AppStrings.get(statusKey, currentLang),
                            accent = EmeraldSuccess,
                            valueColor = EmeraldSuccess,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                        HubInfoRow(
                            icon = Icons.Default.EventAvailable,
                            label = AppStrings.get("days_since_duty_short", currentLang),
                            value = "$effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                        HubInfoRow(
                            icon = Icons.Default.EventAvailable,
                            label = AppStrings.get("personnel_leaves_count_label", currentLang),
                            value = "$leaveRecordsCount",
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    } else {
                        Text(
                            text = AppStrings.get("user_select_persona_none", currentLang),
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                    }

                    if (isReadOnly && isUserPersonaLocked) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_persona_locked_badge"),
                            shape = RoundedCornerShape(12.dp),
                            color = accentCyan.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("account_persona_locked_badge", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentCyan
                                )
                            }
                        }
                    }

                    if (isReadOnly && !isUserPersonaLocked && onChangeUserPersona != null) {
                        HubActionButton(
                            text = AppStrings.get("account_switch_persona_btn", currentLang),
                            icon = Icons.Default.SwapHoriz,
                            accentColor = roleAccent,
                            isFilled = false,
                            effectiveDark = effectiveDark,
                            haptic = haptic,
                            onClick = onChangeUserPersona,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("account_change_persona_btn")
                        )
                    }
                }
            }
        }

        // 3. Cloud Sync & Security Summary Card
        val syncIcon = when (cloudSyncState.phase) {
            CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
            CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
            CloudSyncPhase.OFFLINE_PENDING,
            CloudSyncPhase.ERROR,
            CloudSyncPhase.IDLE,
            CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
        }
        val syncTint = when (cloudSyncState.phase) {
            CloudSyncPhase.SYNCED -> EmeraldSuccess
            CloudSyncPhase.SYNCING -> accentCyan
            CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
            CloudSyncPhase.ERROR -> RedDanger
            CloudSyncPhase.IDLE,
            CloudSyncPhase.LOCAL_ONLY_GUEST -> textSecondary
        }
        val syncLabel = when (cloudSyncState.phase) {
            CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_synced", currentLang)
            CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_syncing", currentLang)
            CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_offline", currentLang)
            CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_error", currentLang)
            CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_guest", currentLang)
            CloudSyncPhase.IDLE -> AppStrings.get("cloud_sync_title", currentLang)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 5.dp,
                    isDark = effectiveDark,
                    cornerRadius = 24.dp
                )
                .testTag("account_sync_security_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = AppStrings.get("account_sync_section", currentLang),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )

                HubInfoRow(
                    icon = syncIcon,
                    label = AppStrings.get("cloud_sync_title", currentLang),
                    value = syncLabel,
                    accent = syncTint,
                    valueColor = syncTint,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )

                if (!isReadOnly && cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                    val lastSyncFormatted = if (cloudSyncState.lastSyncTimeMillis > 0L) {
                        dateTimeFormatter.format(Date(cloudSyncState.lastSyncTimeMillis))
                    } else {
                        "—"
                    }
                    HubInfoRow(
                        icon = Icons.Default.Schedule,
                        label = AppStrings.get("account_last_sync_label", currentLang),
                        value = lastSyncFormatted,
                        accent = syncTint,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )

                    if (cloudSyncState.syncedPersonnelCount > 0 ||
                        cloudSyncState.syncedLeavesCount > 0 ||
                        cloudSyncState.syncedPermanenceCount > 0
                    ) {
                        HubInfoRow(
                            icon = Icons.Default.CloudDone,
                            label = AppStrings.get("cloud_sync_badge_synced", currentLang),
                            value = String.format(
                                locale,
                                AppStrings.get("cloud_sync_counts_fmt", currentLang),
                                cloudSyncState.syncedPersonnelCount,
                                cloudSyncState.syncedLeavesCount,
                                cloudSyncState.syncedPermanenceCount
                            ),
                            accent = syncTint,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }

                    HubActionButton(
                        text = AppStrings.get("account_sync_now_btn", currentLang),
                        icon = Icons.Default.Refresh,
                        accentColor = accentCyan,
                        isFilled = false,
                        effectiveDark = effectiveDark,
                        haptic = haptic,
                        onClick = onTriggerCloudSync,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("account_sync_now_btn")
                    )
                }

                HorizontalDivider(color = dividerColor)

                HubInfoRow(
                    icon = Icons.Default.Fingerprint,
                    label = AppStrings.get("account_security_biometric", currentLang),
                    value = AppStrings.get(
                        if (isBiometricEnabled) "account_status_enabled" else "account_status_disabled",
                        currentLang
                    ),
                    accent = if (isBiometricEnabled) EmeraldSuccess else textSecondary,
                    valueColor = if (isBiometricEnabled) EmeraldSuccess else textSecondary,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )

                HubInfoRow(
                    icon = Icons.Default.ScreenshotMonitor,
                    label = AppStrings.get("account_security_screenshot", currentLang),
                    value = AppStrings.get(
                        if (isNoScreenshotEnabled) "account_status_enabled" else "account_status_disabled",
                        currentLang
                    ),
                    accent = if (isNoScreenshotEnabled) EmeraldSuccess else textSecondary,
                    valueColor = if (isNoScreenshotEnabled) EmeraldSuccess else textSecondary,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )

                HubInfoRow(
                    icon = Icons.Default.EventAvailable,
                    label = AppStrings.get("eligibility_target_short", currentLang),
                    value = "$dutyThresholdDays ${AppStrings.get("days", currentLang)}",
                    accent = accentCyan,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary
                )

                if (!isReadOnly && lastDriveBackupTime > 0L) {
                    HubInfoRow(
                        icon = Icons.Default.CloudDone,
                        label = AppStrings.get("export_data", currentLang),
                        value = if (isDriveSyncEnabled) {
                            dateTimeFormatter.format(Date(lastDriveBackupTime))
                        } else {
                            AppStrings.get("account_status_disabled", currentLang)
                        },
                        accent = if (isDriveSyncEnabled) EmeraldSuccess else textSecondary,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                }
            }
        }

        // Log Out Action Only
        HubActionButton(
            text = AppStrings.get("logout_btn", currentLang),
            icon = Icons.AutoMirrored.Filled.Logout,
            accentColor = RedDanger,
            isFilled = true,
            effectiveDark = effectiveDark,
            haptic = haptic,
            onClick = onSwitchRole,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("access_role_logout_btn")
        )

        Spacer(modifier = Modifier.height(bottomScrollSpacer))
    }
}

@Composable
private fun AccessRoleUserLogsTab(
    userAccessLogs: List<UserAccessLogEntry>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    dividerColor: Color,
    bottomScrollSpacer: Dp,
    haptic: HapticFeedback,
    onRefresh: () -> Unit,
    onRequestClear: () -> Unit
) {
    val logsScroll = rememberScrollState()
    val logDateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(logsScroll)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("settings_user_access_log_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Banner + Controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    isDark = effectiveDark,
                    cornerRadius = 18.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            isDark = effectiveDark,
                            accent = RoyalBlueAccent,
                            secondaryAccent = accentCyan,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = RoyalBlueAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.get("user_access_log_title", currentLang),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppStrings.get("user_access_log_sub", currentLang),
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HubActionButton(
                text = AppStrings.get("user_access_log_refresh", currentLang),
                icon = Icons.Default.Refresh,
                accentColor = accentCyan,
                isFilled = false,
                effectiveDark = effectiveDark,
                haptic = haptic,
                onClick = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("user_access_log_refresh_btn")
            )
            HubActionButton(
                text = AppStrings.get("delete", currentLang),
                icon = Icons.Default.DeleteSweep,
                accentColor = CoralRedAccent,
                isFilled = false,
                effectiveDark = effectiveDark,
                haptic = haptic,
                onClick = {
                    if (userAccessLogs.isNotEmpty()) {
                        onRequestClear()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("user_access_log_clear_btn")
            )
        }

        if (isLoading && userAccessLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = accentCyan)
            }
        } else if (userAccessLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(20.dp),
                        elevation = 4.dp,
                        isDark = effectiveDark,
                        cornerRadius = 20.dp
                    )
                    .padding(24.dp)
                    .testTag("user_access_log_empty"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = RoyalBlueAccent.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = AppStrings.get("user_access_log_empty", currentLang),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                }
            }
        } else {
            userAccessLogs.forEach { entry ->
                val eventLabel = when (entry.eventType) {
                    "PERSONA_SELECTED" -> AppStrings.get("access_event_selected", currentLang)
                    "PERSONA_SWITCHED" -> AppStrings.get("access_event_switched", currentLang)
                    else -> AppStrings.get("access_event_login", currentLang)
                }
                val eventTint = when (entry.eventType) {
                    "PERSONA_SELECTED" -> EmeraldSuccess
                    "PERSONA_SWITCHED" -> AmberWarning
                    else -> RoyalBlueAccent
                }
                val displayName = if (currentLang == AppLanguage.ARABIC) {
                    entry.personnelName.ifBlank { entry.personnelNameLatin }
                } else {
                    entry.personnelNameLatin.ifBlank { entry.personnelName }
                }.ifBlank { "#${entry.personnelId}" }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(18.dp),
                            elevation = 4.dp,
                            isDark = effectiveDark,
                            cornerRadius = 18.dp
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                            .testTag("user_access_log_item_${entry.docId}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(eventTint.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = eventTint,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkMode) Color.White else SlateTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.rank.isNotBlank()) {
                                        Text(
                                            text = formatRank(entry.rank, currentLang),
                                            fontSize = 10.5.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = eventTint.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, eventTint.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = eventLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = eventTint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = dividerColor)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.deviceInfo.ifBlank { entry.email }.ifBlank { "-" },
                                fontSize = 10.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (entry.timestampMillis > 0L) logDateFormat.format(Date(entry.timestampMillis)) else "-",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentCyan
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(bottomScrollSpacer))
    }
}

@Composable
private fun AccessRoleHubTabChip(
    label: String,
    icon: ImageVector,
    badgeCount: Int,
    badgeColor: Color,
    selected: Boolean,
    accent: Color,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .liquidGlassPanel(
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                isDark = effectiveDark,
                accent = accent,
                secondaryAccent = accent,
                isSelected = selected,
                softTintWhenSelected = true
            )
            .clickable(role = Role.Tab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) textPrimary else textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount > 0) {
            Surface(shape = CircleShape, color = badgeColor) {
                Text(
                    text = if (badgeCount > 99) "99+" else "$badgeCount",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun HubInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    valueColor: Color = textPrimary,
    isMonospace: Boolean = false,
    valueTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = textSecondary
            )
            if (isMonospace) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = value,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = valueColor,
                        modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
                    )
                }
            } else {
                Text(
                    text = value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = valueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
                )
            }
        }
    }
}

@Composable
private fun CapabilityBadgeChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    effectiveDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HubActionButton(
    text: String,
    icon: ImageVector,
    accentColor: Color,
    isFilled: Boolean,
    effectiveDark: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "hubActionBtnScale"
    )
    val labelColor = if (isFilled) contrastOnAccent(accentColor) else accentColor

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                isDark = effectiveDark,
                accent = accentColor,
                secondaryAccent = accentColor,
                isSelected = true,
                softTintWhenSelected = !isFilled
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = labelColor, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
