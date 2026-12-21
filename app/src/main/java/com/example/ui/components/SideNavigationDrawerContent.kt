package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.example.data.AppThemeMode
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.Personnel
import com.example.ui.DashboardStats
import com.example.ui.UndoAction
import com.example.ui.screens.LiquidGlassLabScreen
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Locale


@Composable
fun SideNavigationDrawerContent(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    lastUndo: UndoAction?,
    stats: DashboardStats,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUndo: () -> Unit,
    onCheckNotifications: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit = {},
    onOpenBackup: () -> Unit,
    onOpenRoomDatabase: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenDeveloper: () -> Unit,
    onResetSampleData: () -> Unit,
    currentThemeMode: AppThemeMode = if (isDarkMode) AppThemeMode.DARK else AppThemeMode.LIGHT,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    selectedThemeEngineId: String = "",
    onSelectThemeEngine: (String) -> Unit = {},
    dutyThreshold: Int = 45,
    onSaveThreshold: (Int) -> Unit = {},
    isBiometricEnabled: Boolean = false,
    onToggleBiometric: (Boolean) -> Unit = {},
    isNoScreenshotEnabled: Boolean = true,
    onToggleNoScreenshot: (Boolean) -> Unit = {},
    onLockNow: () -> Unit = {},
    isDynamicAnimationsEnabled: Boolean = true,
    onToggleDynamicAnimations: (Boolean) -> Unit = {},
    isLivingLuxuryMode: Boolean = false,
    onToggleLivingLuxuryMode: (Boolean) -> Unit = {},
    isFitToScreenEnabled: Boolean = false,
    onToggleFitToScreen: (Boolean) -> Unit = {},
    trashedCount: Int = 0,
    onOpenTrashBin: () -> Unit = {},
    isDriveSyncEnabled: Boolean = false,
    onToggleDriveSync: (Boolean) -> Unit = {},
    lastDriveBackupTime: Long = 0L,
    onBackupToDrive: () -> Unit = {},
    onRestoreFromDrive: () -> Unit = {},
    drawerIsOpen: Boolean = true,
    onCheckUpdate: () -> Unit = {},
    availableUpdateVersion: String? = null,
    isFullScreenPage: Boolean = false,
    isReadOnly: Boolean = false,
    signedInUserEmail: String? = null,
    selectedUserPersonnel: Personnel? = null,
    onChangeUserPersona: (() -> Unit)? = null,
    onSwitchRole: () -> Unit = {},
    cloudSyncState: CloudSyncStatusSnapshot = CloudSyncStatusSnapshot(),
    onTriggerCloudSync: () -> Unit = {},
    userNotificationHour: Int = 20,
    userNotificationMinute: Int = 0,
    onSaveUserNotificationSchedule: (Int, Int) -> Unit = { _, _ -> },
    userAccessLogs: List<UserAccessLogEntry> = emptyList(),
    isUserAccessLogsLoading: Boolean = false,
    onRefreshUserAccessLogs: () -> Unit = {},
    onClearUserAccessLogs: () -> Unit = {},
    liquidGlassOptics: LiquidGlassOpticsConfig = LiquidGlassOpticsConfig.Default,
    onUpdateLiquidGlassOptics: ((LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig) -> Unit = {},
    onResetLiquidGlassOptics: () -> Unit = {},
    openWorkspaceSignal: Int = 0,
    workspaceConfig: WorkspaceActivationConfig? = null,
    workspaceMembers: List<WorkspaceMember> = emptyList(),
    workspacePersonnelList: List<Personnel> = emptyList(),
    isWorkspaceActionLoading: Boolean = false,
    userWorkspaceKeyCode: String = "",
    isUserPersonaLocked: Boolean = false,
    onEnsureWorkspaceInitialized: () -> Unit = {},
    onToggleWorkspacePaused: () -> Unit = {},
    onToggleWorkspaceRequireApproval: () -> Unit = {},
    onSetWorkspaceExpiryHours: (Long) -> Unit = {},
    onSetWorkspaceMaxMembers: (Int) -> Unit = {},
    onRotateWorkspaceKey: (Boolean) -> Unit = {},
    onApproveWorkspaceMember: (String) -> Unit = {},
    onRevokeWorkspaceMember: (String) -> Unit = {},
    onRemoveWorkspaceMember: (String) -> Unit = {},
    onAssignWorkspaceMemberPersonnel: (String, Long) -> Unit = { _, _ -> },
    onLeaveWorkspace: (() -> Unit)? = null,
    isSuperAdmin: Boolean = false,
    pendingAdminRequestsCount: Int = 0,
    onOpenSuperAdminConsole: (() -> Unit)? = null,
    openSuperAdminSignal: Int = 0,
    adminAccessRequests: List<AdminAccessRequest> = emptyList(),
    adminActivationCodes: List<AdminActivationCodeEntry> = emptyList(),
    approvedAdmins: List<ApprovedAdminRecord> = emptyList(),
    isSuperAdminConsoleLoading: Boolean = false,
    isSuperAdminActionLoading: Boolean = false,
    onApproveAdminRequest: (String, (AdminActivationCodeEntry) -> Unit) -> Unit = { _, _ -> },
    onRejectOrDeleteAdminRequest: (String, Boolean) -> Unit = { _, _ -> },
    onIssueManualAdminCode: (String, String, (AdminActivationCodeEntry) -> Unit) -> Unit = { _, _, _ -> },
    onSetSubAdminStatus: (String, String, AdminAccountStatus) -> Unit = { _, _, _ -> },
    onRotateSubAdminCode: (String, String, String, String, (AdminActivationCodeEntry) -> Unit) -> Unit = { _, _, _, _, _ -> },
    errorReports: List<ErrorReportEntry> = emptyList(),
    onSetErrorGroupStatus: (List<String>, ErrorReportStatus) -> Unit = { _, _ -> },
    onDeleteErrorGroup: (List<String>) -> Unit = {},
    onClearResolvedErrors: () -> Unit = {},
    openAccountHubDirect: Boolean = false,
    onConsumeOpenAccountHub: () -> Unit = {},
    resetHomeSignal: Int = 0,
    signedInUserPhotoUrl: String? = null,
    signedInDisplayName: String? = null,
    accountEffectiveDaysSinceDuty: Long = 0L,
    accountLeaveRecordsCount: Int = 0,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var currentRoute by rememberSaveable { mutableStateOf(SettingsRoute.HOME) }
    var selectedAccessRoleTab by rememberSaveable { mutableStateOf(AccessRoleHubTab.OVERVIEW) }
    var showThemeEngineDialog by remember { mutableStateOf(false) }
    var showClearLogsConfirmDialog by remember { mutableStateOf(false) }
    val activeThemePreset = LocalThemePreset.current
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val accentCyan = activeThemePreset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val dividerColor = if (effectiveDark) Color(0x28475569) else Color(0x30CBD5E1)
    val openErrorsCount = remember(errorReports) {
        errorReports.filter { it.status == ErrorReportStatus.OPEN }
            .map { it.fingerprint.ifBlank { it.docId } }
            .toSet()
            .size
    }

    if (showThemeEngineDialog) {
        ThemeEnginePickerDialog(
            selectedThemeId = selectedThemeEngineId,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onSelectTheme = { presetId -> onSelectThemeEngine(presetId) },
            onResetDefault = { onSelectThemeEngine("") },
            onDismiss = { showThemeEngineDialog = false }
        )
    }

    if (showClearLogsConfirmDialog && !isReadOnly) {
        LiquidGlassConfirmDialog(
            title = AppStrings.get("user_access_log_clear_title", currentLang),
            message = AppStrings.get("user_access_log_clear_desc", currentLang),
            confirmText = AppStrings.get("delete", currentLang),
            cancelText = AppStrings.get("cancel", currentLang),
            icon = Icons.Default.DeleteSweep,
            accentColor = CoralRedAccent,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            dialogTestTag = "clear_user_access_logs_dialog",
            confirmTestTag = "confirm_clear_user_access_logs",
            cancelTestTag = "cancel_clear_user_access_logs",
            onConfirm = {
                onClearUserAccessLogs()
                showClearLogsConfirmDialog = false
                Toast.makeText(
                    context,
                    AppStrings.get("user_access_log_cleared_toast", currentLang),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showClearLogsConfirmDialog = false }
        )
    }

    LaunchedEffect(drawerIsOpen) {
        if (!drawerIsOpen && currentRoute != SettingsRoute.HOME) {
            currentRoute = SettingsRoute.HOME
            selectedAccessRoleTab = AccessRoleHubTab.OVERVIEW
        }
    }

    LaunchedEffect(openWorkspaceSignal, isReadOnly) {
        if (openWorkspaceSignal > 0 && !isReadOnly) {
            onEnsureWorkspaceInitialized()
            selectedAccessRoleTab = AccessRoleHubTab.WORKSPACE_KEY
            currentRoute = SettingsRoute.ACCESS_ROLE
        }
    }

    LaunchedEffect(openSuperAdminSignal, isReadOnly, isSuperAdmin) {
        if (openSuperAdminSignal > 0 && !isReadOnly && isSuperAdmin) {
            selectedAccessRoleTab = AccessRoleHubTab.SUPER_ADMIN
            currentRoute = SettingsRoute.ACCESS_ROLE
        }
    }

    LaunchedEffect(isReadOnly) {
        if (isReadOnly && selectedAccessRoleTab != AccessRoleHubTab.OVERVIEW) {
            selectedAccessRoleTab = AccessRoleHubTab.OVERVIEW
        }
    }

    LaunchedEffect(isSuperAdmin, isReadOnly) {
        if ((!isSuperAdmin || isReadOnly) && currentRoute == SettingsRoute.ERRORS) {
            currentRoute = SettingsRoute.HOME
        }
    }

    LaunchedEffect(openAccountHubDirect, drawerIsOpen) {
        if (openAccountHubDirect && drawerIsOpen) {
            selectedAccessRoleTab = AccessRoleHubTab.OVERVIEW
            currentRoute = SettingsRoute.ACCESS_ROLE
            onConsumeOpenAccountHub()
        }
    }

    LaunchedEffect(resetHomeSignal) {
        if (resetHomeSignal > 0 && !openAccountHubDirect) {
            currentRoute = SettingsRoute.HOME
            selectedAccessRoleTab = AccessRoleHubTab.OVERVIEW
        }
    }

    BackHandler(enabled = drawerIsOpen && currentRoute != SettingsRoute.HOME) {
        currentRoute = if (currentRoute == SettingsRoute.LIQUID_GLASS_LAB) {
            SettingsRoute.APPEARANCE
        } else {
            SettingsRoute.HOME
        }
    }

    AnimatedContent(
        targetState = currentRoute,
        transitionSpec = {
            if (targetState != SettingsRoute.HOME) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "settingsScreenRouteTransition",
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .background(
                if (isFullScreenPage) Color.Transparent
                else activeThemePreset?.backgroundMid
                    ?: if (isDarkMode) DarkNavyBg else Color(0xFFF6F7FB)
            )
            .then(if (isFullScreenPage) Modifier else Modifier.statusBarsPadding())
            .testTag("side_navigation_drawer")
    ) { route ->
        when (route) {
            SettingsRoute.HOME -> {
                SettingsHomePage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    effectiveDark = effectiveDark,
                    activeThemePreset = activeThemePreset,
                    accentCyan = accentCyan,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    isReadOnly = isReadOnly,
                    isSuperAdmin = isSuperAdmin,
                    isUserPersonaLocked = isUserPersonaLocked,
                    openErrorsCount = openErrorsCount,
                    lastUndo = lastUndo,
                    stats = stats,
                    haptic = haptic,
                    onUndo = onUndo,
                    onOpenTrashBin = onOpenTrashBin,
                    onCheckUpdate = onCheckUpdate,
                    onOpenDeveloper = onOpenDeveloper,
                    onChangeUserPersona = onChangeUserPersona,
                    onSelectAccessRoleTab = { selectedAccessRoleTab = it },
                    onNavigateTo = { currentRoute = it }
                )
            }

            SettingsRoute.LANGUAGE -> {
                SettingsLanguagePage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    activeThemePreset = activeThemePreset,
                    accentCyan = accentCyan,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    haptic = haptic,
                    onSelectLanguage = onSelectLanguage,
                    onBack = { currentRoute = SettingsRoute.HOME }
                )
            }

            SettingsRoute.APPEARANCE -> {
                SettingsAppearancePage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    effectiveDark = effectiveDark,
                    activeThemePreset = activeThemePreset,
                    accentCyan = accentCyan,
                    dividerColor = dividerColor,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    context = context,
                    haptic = haptic,
                    currentThemeMode = currentThemeMode,
                    selectedThemeEngineId = selectedThemeEngineId,
                    isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                    isLivingLuxuryMode = isLivingLuxuryMode,
                    isFitToScreenEnabled = isFitToScreenEnabled,
                    liquidGlassOptics = liquidGlassOptics,
                    onSelectThemeMode = onSelectThemeMode,
                    onToggleTheme = onToggleTheme,
                    onToggleDynamicAnimations = onToggleDynamicAnimations,
                    onToggleLivingLuxuryMode = onToggleLivingLuxuryMode,
                    onToggleFitToScreen = onToggleFitToScreen,
                    onUpdateLiquidGlassOptics = onUpdateLiquidGlassOptics,
                    onOpenThemeEngineDialog = { showThemeEngineDialog = true },
                    onOpenLiquidGlassLab = { currentRoute = SettingsRoute.LIQUID_GLASS_LAB },
                    onBack = { currentRoute = SettingsRoute.HOME }
                )
            }

            SettingsRoute.LIQUID_GLASS_LAB -> {
                LiquidGlassLabScreen(
                    config = liquidGlassOptics,
                    onUpdateConfig = onUpdateLiquidGlassOptics,
                    onResetConfig = onResetLiquidGlassOptics,
                    isDarkMode = isDarkMode,
                    currentLang = currentLang,
                    onBack = { currentRoute = SettingsRoute.APPEARANCE },
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance
                )
            }


            SettingsRoute.SECURITY -> {
                SettingsSecurityPage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    accentCyan = accentCyan,
                    dividerColor = dividerColor,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    context = context,
                    haptic = haptic,
                    isBiometricEnabled = isBiometricEnabled,
                    isNoScreenshotEnabled = isNoScreenshotEnabled,
                    onToggleBiometric = onToggleBiometric,
                    onToggleNoScreenshot = onToggleNoScreenshot,
                    onLockNow = onLockNow,
                    onBack = { currentRoute = SettingsRoute.HOME }
                )
            }

            SettingsRoute.NOTIFICATIONS -> {
                SettingsNotificationsPage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    effectiveDark = effectiveDark,
                    accentCyan = accentCyan,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    context = context,
                    haptic = haptic,
                    isReadOnly = isReadOnly,
                    dutyThreshold = dutyThreshold,
                    userNotificationHour = userNotificationHour,
                    userNotificationMinute = userNotificationMinute,
                    onSaveThreshold = onSaveThreshold,
                    onSaveUserNotificationSchedule = onSaveUserNotificationSchedule,
                    onCheckNotifications = onCheckNotifications,
                    onBack = { currentRoute = SettingsRoute.HOME }
                )
            }

            SettingsRoute.ACCESS_ROLE -> {
                AccessRoleHubContent(
                    activeTab = selectedAccessRoleTab,
                    onSelectTab = { selectedAccessRoleTab = it },
                    isReadOnly = isReadOnly,
                    isSuperAdmin = isSuperAdmin,
                    signedInUserEmail = signedInUserEmail,
                    selectedUserPersonnel = selectedUserPersonnel,
                    userWorkspaceKeyCode = userWorkspaceKeyCode,
                    cloudSyncState = cloudSyncState,
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    isNoScreenshotEnabled = isNoScreenshotEnabled,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    onBack = { currentRoute = SettingsRoute.HOME },
                    onSwitchRole = onSwitchRole,
                    onLeaveWorkspace = onLeaveWorkspace,
                    workspaceConfig = workspaceConfig,
                    workspaceMembers = workspaceMembers,
                    workspacePersonnelList = workspacePersonnelList,
                    isWorkspaceActionLoading = isWorkspaceActionLoading,
                    onEnsureWorkspaceInitialized = onEnsureWorkspaceInitialized,
                    onToggleWorkspacePaused = onToggleWorkspacePaused,
                    onToggleWorkspaceRequireApproval = onToggleWorkspaceRequireApproval,
                    onSetWorkspaceExpiryHours = onSetWorkspaceExpiryHours,
                    onSetWorkspaceMaxMembers = onSetWorkspaceMaxMembers,
                    onRotateWorkspaceKey = onRotateWorkspaceKey,
                    onApproveWorkspaceMember = onApproveWorkspaceMember,
                    onRevokeWorkspaceMember = onRevokeWorkspaceMember,
                    onRemoveWorkspaceMember = onRemoveWorkspaceMember,
                    onAssignWorkspaceMemberPersonnel = onAssignWorkspaceMemberPersonnel,
                    userAccessLogs = userAccessLogs,
                    isUserAccessLogsLoading = isUserAccessLogsLoading,
                    onRefreshUserAccessLogs = onRefreshUserAccessLogs,
                    onRequestClearUserAccessLogs = { showClearLogsConfirmDialog = true },
                    adminAccessRequests = adminAccessRequests,
                    adminActivationCodes = adminActivationCodes,
                    approvedAdmins = approvedAdmins,
                    isSuperAdminConsoleLoading = isSuperAdminConsoleLoading,
                    isSuperAdminActionLoading = isSuperAdminActionLoading,
                    onApproveAdminRequest = onApproveAdminRequest,
                    onRejectOrDeleteAdminRequest = onRejectOrDeleteAdminRequest,
                    onIssueManualAdminCode = onIssueManualAdminCode,
                    onSetSubAdminStatus = onSetSubAdminStatus,
                    onRotateSubAdminCode = onRotateSubAdminCode,
                    accountPhotoUrl = signedInUserPhotoUrl,
                    accountDisplayName = signedInDisplayName,
                    effectiveDaysSinceDuty = accountEffectiveDaysSinceDuty,
                    leaveRecordsCount = accountLeaveRecordsCount,
                    isBiometricEnabled = isBiometricEnabled,
                    dutyThresholdDays = dutyThreshold,
                    isDriveSyncEnabled = isDriveSyncEnabled,
                    lastDriveBackupTime = lastDriveBackupTime,
                    isUserPersonaLocked = isUserPersonaLocked,
                    onTriggerCloudSync = onTriggerCloudSync,
                    onChangeUserPersona = onChangeUserPersona,
                    errorReports = errorReports,
                    onSetErrorGroupStatus = onSetErrorGroupStatus,
                    onDeleteErrorGroup = onDeleteErrorGroup,
                    onClearResolvedErrors = onClearResolvedErrors
                )
            }


            SettingsRoute.BACKUP_RESTORE -> {
                SettingsBackupRestorePage(
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    effectiveDark = effectiveDark,
                    activeThemePreset = activeThemePreset,
                    accentCyan = accentCyan,
                    isFullScreenPage = isFullScreenPage,
                    topBarClearance = topBarClearance,
                    bottomDockClearance = bottomDockClearance,
                    haptic = haptic,
                    sdf = sdf,
                    isReadOnly = isReadOnly,
                    signedInUserEmail = signedInUserEmail,
                    cloudSyncState = cloudSyncState,
                    isDriveSyncEnabled = isDriveSyncEnabled,
                    lastDriveBackupTime = lastDriveBackupTime,
                    onTriggerCloudSync = onTriggerCloudSync,
                    onExportPdf = onExportPdf,
                    onExportExcel = onExportExcel,
                    onOpenBackup = onOpenBackup,
                    onToggleDriveSync = onToggleDriveSync,
                    onBackupToDrive = onBackupToDrive,
                    onRestoreFromDrive = onRestoreFromDrive,
                    onOpenRoomDatabase = onOpenRoomDatabase,
                    onResetSampleData = onResetSampleData,
                    onBack = { currentRoute = SettingsRoute.HOME }
                )
            }

            SettingsRoute.ERRORS -> {
                val errorsTextPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
                val errorsTextSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .testTag("settings_errors_page")
                ) {
                    Spacer(
                        modifier = Modifier.height(
                            if (isFullScreenPage && topBarClearance > 0.dp) topBarClearance else 16.dp
                        )
                    )
                    SettingsSubPageHeader(
                        title = AppStrings.get("super_admin_errors_tab", currentLang),
                        subtitle = AppStrings.get("settings_errors_subtitle", currentLang),
                        icon = Icons.Default.BugReport,
                        accentColor = RedDanger,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SuperAdminErrorReportsTabContent(
                        errorReports = errorReports,
                        isActionLoading = isSuperAdminActionLoading,
                        currentLang = currentLang,
                        effectiveDark = effectiveDark,
                        textPrimary = errorsTextPrimary,
                        textSecondary = errorsTextSecondary,
                        bottomClearance = if (isFullScreenPage) maxOf(bottomDockClearance, 96.dp) else 16.dp,
                        onSetGroupStatus = onSetErrorGroupStatus,
                        onDeleteGroup = onDeleteErrorGroup,
                        onClearResolved = onClearResolvedErrors,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}
