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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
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
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalLivingLuxuryMode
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
    onRotateSubAdminCode: (String, String, String, String, (AdminActivationCodeEntry) -> Unit) -> Unit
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isFullScreenPage && topBarClearance > 0.dp) {
                Spacer(modifier = Modifier.height(topBarClearance))
            }

            // Hub Header
            AccessRoleHubHeader(
                title = AppStrings.get("role_switch_title", currentLang),
                subtitle = if (isReadOnly) {
                    AppStrings.get("role_user_title", currentLang)
                } else {
                    AppStrings.get("access_role_hub_sub_admin", currentLang)
                },
                badgeText = AppStrings.get(
                    if (isReadOnly) "role_user_badge" else if (isSuperAdmin) "super_admin_badge" else "role_admin_badge",
                    currentLang
                ),
                icon = when {
                    isReadOnly -> Icons.Default.Person
                    isSuperAdmin -> Icons.Default.Security
                    else -> Icons.Default.AdminPanelSettings
                },
                accentColor = roleAccent,
                effectiveDark = effectiveDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                backContentDesc = AppStrings.get("back", currentLang),
                haptic = haptic,
                onBack = onBack
            )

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
                        selectedUserPersonnel = selectedUserPersonnel,
                        userWorkspaceKeyCode = userWorkspaceKeyCode,
                        cloudSyncState = cloudSyncState,
                        workspaceConfig = workspaceConfig,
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
    selectedUserPersonnel: Personnel?,
    userWorkspaceKeyCode: String,
    cloudSyncState: CloudSyncStatusSnapshot,
    workspaceConfig: WorkspaceActivationConfig?,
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
    onLeaveWorkspace: (() -> Unit)?,
    onSwitchRole: () -> Unit
) {
    val overviewScroll = rememberScrollState()
    val resolvedEmailDisplay = signedInUserEmail?.takeIf { it.isNotBlank() }
        ?: cloudSyncState.signedInEmail?.takeIf { it.isNotBlank() }
        ?: if (!isReadOnly) AppStrings.get("access_role_local_guest_account", currentLang) else null
    val accountIdentityDisplay = if (isReadOnly) {
        if (selectedUserPersonnel != null) {
            "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}"
        } else {
            resolvedEmailDisplay ?: AppStrings.get("role_user_title", currentLang)
        }
    } else {
        resolvedEmailDisplay ?: AppStrings.get("access_role_local_guest_account", currentLang)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(overviewScroll)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Role & Identity Glass Card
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
            Column(modifier = Modifier.fillMaxWidth()) {
                // Gradient Top Banner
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            roleAccent,
                                            if (isReadOnly) accentCyan else PurpleAccent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isReadOnly -> Icons.Default.Person
                                    isSuperAdmin -> Icons.Default.Security
                                    else -> Icons.Default.AdminPanelSettings
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = AppStrings.get("access_role_account_section", currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = roleAccent
                            )
                            Text(
                                text = accountIdentityDisplay,
                                fontSize = 15.5.sp,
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
                                    border = BorderStroke(1.dp, roleAccent.copy(alpha = 0.40f))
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
                                        border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.42f))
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

                // Identity Metadata Rows
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!resolvedEmailDisplay.isNullOrBlank()) {
                        HubInfoRow(
                            icon = Icons.Default.Email,
                            label = AppStrings.get("access_role_account_email_label", currentLang),
                            value = resolvedEmailDisplay,
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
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

                    if (activeWorkspaceKey.isNotBlank()) {
                        HubInfoRow(
                            icon = Icons.Default.Key,
                            label = AppStrings.get("account_workspace_key_label", currentLang),
                            value = activeWorkspaceKey,
                            accent = EmeraldSuccess,
                            valueColor = EmeraldSuccess,
                            isMonospace = true,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }

                    if (isReadOnly && selectedUserPersonnel != null) {
                        HubInfoRow(
                            icon = Icons.Default.Person,
                            label = AppStrings.get("user_select_persona_change_title", currentLang),
                            value = "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}",
                            accent = accentCyan,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }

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

        // 2. Integrated Access & Security Hub Cards (Admin & Super Admin only)
        if (!isReadOnly) {
            Text(
                text = AppStrings.get("access_role_hub_tools_title", currentLang),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = roleAccent,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )

            // Quick Stat Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HubMetricMiniCard(
                    value = "$approvedMembersCount",
                    label = AppStrings.get("access_role_stat_active_members", currentLang),
                    accent = EmeraldSuccess,
                    effectiveDark = effectiveDark,
                    modifier = Modifier.weight(1f)
                )
                HubMetricMiniCard(
                    value = "${userAccessLogs.size}",
                    label = AppStrings.get("access_role_stat_log_events", currentLang),
                    accent = RoyalBlueAccent,
                    effectiveDark = effectiveDark,
                    modifier = Modifier.weight(1f)
                )
                if (isSuperAdmin) {
                    HubMetricMiniCard(
                        value = "$approvedAdminsCount",
                        label = AppStrings.get("access_role_stat_sub_admins", currentLang),
                        accent = PurpleAccent,
                        effectiveDark = effectiveDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Card A: Activation Key & Members
            HubModuleLaunchCard(
                icon = Icons.Default.Key,
                title = AppStrings.get("workspace_key_management_title", currentLang),
                subtitle = if (activeWorkspaceKey.isNotBlank()) {
                    "$activeWorkspaceKey • ${AppStrings.get("access_role_open_panel_hint", currentLang)}"
                } else {
                    AppStrings.get("workspace_key_management_sub", currentLang)
                },
                accent = EmeraldSuccess,
                badgeText = if (pendingJoinCount > 0) {
                    "$pendingJoinCount ${AppStrings.get("access_role_stat_pending_requests", currentLang)}"
                } else null,
                badgeColor = AmberWarning,
                effectiveDark = effectiveDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                haptic = haptic,
                onClick = onOpenWorkspaceTab,
                testTag = "access_role_quick_workspace_card"
            )

            // Card B: User Access Log
            val latestLogName = userAccessLogs.firstOrNull()?.let { latest ->
                if (currentLang == AppLanguage.ARABIC) {
                    latest.personnelName.ifBlank { latest.personnelNameLatin }
                } else {
                    latest.personnelNameLatin.ifBlank { latest.personnelName }
                }
            }?.takeIf { it.isNotBlank() }

            HubModuleLaunchCard(
                icon = Icons.Default.History,
                title = AppStrings.get("user_access_log_title", currentLang),
                subtitle = latestLogName?.let {
                    "$it • ${AppStrings.get("access_role_open_panel_hint", currentLang)}"
                } ?: AppStrings.get("user_access_log_sub", currentLang),
                accent = RoyalBlueAccent,
                badgeText = if (userAccessLogs.isNotEmpty()) "${userAccessLogs.size}" else null,
                badgeColor = RoyalBlueAccent,
                effectiveDark = effectiveDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                haptic = haptic,
                onClick = onOpenLogsTab,
                testTag = "access_role_quick_logs_card"
            )

            // Card C: Super Admin Console (Strictly Super Admin only)
            if (isSuperAdmin) {
                val totalAdminEntries = approvedAdminsCount + unclaimedCodesCount
                HubModuleLaunchCard(
                    icon = Icons.Default.AdminPanelSettings,
                    title = AppStrings.get("super_admin_manage_btn", currentLang),
                    subtitle = AppStrings.get("super_admin_console_sub", currentLang),
                    accent = PurpleAccent,
                    badgeText = when {
                        pendingAdminRequestsCount > 0 -> "$pendingAdminRequestsCount ${AppStrings.get("access_role_stat_pending_requests", currentLang)}"
                        totalAdminEntries > 0 -> "$totalAdminEntries"
                        else -> null
                    },
                    badgeColor = if (pendingAdminRequestsCount > 0) AmberWarning else PurpleAccent,
                    effectiveDark = effectiveDark,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    haptic = haptic,
                    onClick = onOpenSuperAdminTab,
                    testTag = "access_role_quick_super_admin_card"
                )
            }
        }

        // 3. Session & Workspace Actions
        if (isReadOnly && onLeaveWorkspace != null) {
            HubActionButton(
                text = AppStrings.get("account_leave_workspace_btn", currentLang),
                icon = Icons.Default.LinkOff,
                accentColor = AmberWarning,
                isFilled = false,
                effectiveDark = effectiveDark,
                haptic = haptic,
                onClick = onLeaveWorkspace,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("access_role_leave_workspace_btn")
            )
        }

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
private fun AccessRoleHubHeader(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    backContentDesc: String,
    haptic: HapticFeedback,
    onBack: () -> Unit
) {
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
                        accent = accentColor,
                        secondaryAccent = RoyalBlueAccent
                    )
                    .testTag("settings_subpage_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDesc,
                        tint = accentColor,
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
                        accent = accentColor,
                        secondaryAccent = RoyalBlueAccent,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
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
private fun HubMetricMiniCard(
    value: String,
    label: String,
    accent: Color,
    effectiveDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .liquidGlassPanel(
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                isDark = effectiveDark,
                accent = accent,
                secondaryAccent = accent,
                isSelected = true,
                softTintWhenSelected = true
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = accent
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (effectiveDark) Color(0xFFE2E8F0) else SlateTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HubModuleLaunchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    badgeText: String?,
    badgeColor: Color,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    testTag: String
) {
    val isLivingLuxury = LocalLivingLuxuryMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "hubModuleCardScale"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(
                shape = RoundedCornerShape(20.dp),
                elevation = if (isLivingLuxury) 6.dp else 4.dp,
                borderAlpha = 0.90f,
                isDark = effectiveDark,
                cornerRadius = 20.dp
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = accent,
                        secondaryAccent = RoyalBlueAccent,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(shape = CircleShape, color = badgeColor) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(20.dp)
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
