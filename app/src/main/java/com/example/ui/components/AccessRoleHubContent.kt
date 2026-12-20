package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportStatus
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings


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
    onChangeUserPersona: (() -> Unit)? = null,
    errorReports: List<ErrorReportEntry> = emptyList(),
    onSetErrorGroupStatus: (List<String>, ErrorReportStatus) -> Unit = { _, _ -> },
    onDeleteErrorGroup: (List<String>) -> Unit = {},
    onClearResolvedErrors: () -> Unit = {}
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
    val openErrorReportsCount = remember(errorReports) {
        errorReports.filter { it.status == ErrorReportStatus.OPEN }
            .map { it.fingerprint.ifBlank { it.docId } }
            .toSet()
            .size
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
                        top = if (isFullScreenPage) 0.dp else 16.dp,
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
                            badgeCount = pendingAdminRequestsCount + openErrorReportsCount,
                            badgeColor = if (openErrorReportsCount > 0) RedDanger else AmberWarning,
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
                        errorReports = errorReports,
                        onSetErrorGroupStatus = onSetErrorGroupStatus,
                        onDeleteErrorGroup = onDeleteErrorGroup,
                        onClearResolvedErrors = onClearResolvedErrors,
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
internal fun HubActionButton(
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
