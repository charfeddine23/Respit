package com.example

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.auth.UserAuthHelper
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.ErrorReportEntry
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.data.AppThemeMode
import com.example.data.DutyReferenceInfo
import com.example.data.LeaveRecord
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.Personnel
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.UndoAction
import com.example.ui.components.AppNavPage
import com.example.ui.components.SideNavigationDrawerContent
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateState
import com.example.util.ExcelXlsxExporter

@Composable
internal fun MainAppSettingsSection(
    context: Context,
    viewModel: PersonnelViewModel,
    fileLaunchers: MainAppFileLaunchers,
    contentMaxWidth: Dp,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isReadOnlyUser: Boolean,
    isUserPersonaLockedState: Boolean,
    selectedNavPage: AppNavPage,
    lastUndo: UndoAction?,
    stats: DashboardStats,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    selectedUserPersonnel: Personnel?,
    adminOwnPersonnel: Personnel?,
    firebaseUserEmail: String?,
    firebaseUserPhotoUrl: String?,
    signedInUserEmail: String?,
    currentThemeMode: AppThemeMode,
    selectedThemeEngineId: String,
    dutyThreshold: Int,
    isBiometricEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isLivingLuxuryMode: Boolean,
    isFitToScreenEnabled: Boolean,
    trashedCount: Int,
    isDriveSyncEnabled: Boolean,
    lastDriveBackupTime: Long,
    appUpdateState: AppUpdateState,
    cloudSyncState: CloudSyncStatusSnapshot,
    userNotificationHour: Int,
    userNotificationMinute: Int,
    userAccessLogs: List<UserAccessLogEntry>,
    isUserAccessLogsLoading: Boolean,
    liquidGlassOptics: LiquidGlassOpticsConfig,
    openWorkspaceSignal: Int,
    workspaceConfig: WorkspaceActivationConfig?,
    workspaceMembers: List<WorkspaceMember>,
    isWorkspaceActionLoading: Boolean,
    userActivationKeyCode: String,
    isSuperAdmin: Boolean,
    pendingAdminRequestsCount: Int,
    openSuperAdminSignal: Int,
    adminAccessRequests: List<AdminAccessRequest>,
    adminActivationCodes: List<AdminActivationCodeEntry>,
    approvedAdmins: List<ApprovedAdminRecord>,
    isSuperAdminConsoleLoading: Boolean,
    isSuperAdminActionLoading: Boolean,
    errorReports: List<ErrorReportEntry>,
    pendingOpenAccountHub: Boolean,
    resetSettingsHomeSignal: Int,
    onConsumeOpenAccountHub: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenExportDialog: () -> Unit,
    onOpenRoomDatabase: () -> Unit,
    onOpenDeveloperDialog: () -> Unit,
    onOpenResetConfirmDialog: () -> Unit,
    onOpenTrashBinDialog: () -> Unit,
    onOpenPersonaPicker: () -> Unit,
    onSwitchRole: () -> Unit
) {
    val activeAccountPersonnel = if (isReadOnlyUser) selectedUserPersonnel else adminOwnPersonnel
    val accountDisplayName = if (isReadOnlyUser) {
        selectedUserPersonnel?.getLocalizedName(currentLang)
            ?: AppStrings.get("role_user_badge", currentLang)
    } else {
        UserAuthHelper.currentSignedInDisplayName()
            ?: AppStrings.get("greeting_admin_label", currentLang)
    }
    val accountLeavesCount = remember(
        activeAccountPersonnel?.id,
        activeAccountPersonnel?.registrationNumber,
        allLeavesList
    ) {
        activeAccountPersonnel?.let { Personnel.findLeavesForPersonnel(it, allLeavesList).size } ?: 0
    }
    val accountDaysSinceDuty = activeAccountPersonnel?.let { person ->
        dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
    } ?: 0L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = contentMaxWidth)
    ) {
        SideNavigationDrawerContent(
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            lastUndo = lastUndo,
            stats = stats,
            onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
            onUndo = {
                if (!isReadOnlyUser) {
                    viewModel.undo()
                    Toast.makeText(context, AppStrings.get("undo_success", currentLang), Toast.LENGTH_SHORT).show()
                }
            },
            onCheckNotifications = onOpenNotifications,
            onExportPdf = { if (!isReadOnlyUser) viewModel.exportPdf(context) },
            onExportExcel = {
                if (!isReadOnlyUser) {
                    fileLaunchers.excelExportLauncher.launch(ExcelXlsxExporter.defaultFileName())
                }
            },
            onOpenBackup = { if (!isReadOnlyUser) onOpenExportDialog() },
            onOpenRoomDatabase = { if (!isReadOnlyUser) onOpenRoomDatabase() },
            onToggleTheme = { viewModel.toggleTheme() },
            onOpenDeveloper = onOpenDeveloperDialog,
            onResetSampleData = { if (!isReadOnlyUser) onOpenResetConfirmDialog() },
            currentThemeMode = currentThemeMode,
            onSelectThemeMode = { viewModel.setThemeMode(it) },
            selectedThemeEngineId = selectedThemeEngineId,
            onSelectThemeEngine = { viewModel.setThemeEngine(it) },
            dutyThreshold = dutyThreshold,
            onSaveThreshold = { if (!isReadOnlyUser) viewModel.setDutyThreshold(it) },
            isBiometricEnabled = isBiometricEnabled,
            onToggleBiometric = { viewModel.setBiometricLock(it) },
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onToggleNoScreenshot = { viewModel.setNoScreenshotEnabled(it) },
            onLockNow = { viewModel.lockApp() },
            isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
            onToggleDynamicAnimations = { viewModel.setDynamicAnimationsEnabled(it) },
            isLivingLuxuryMode = isLivingLuxuryMode,
            onToggleLivingLuxuryMode = { viewModel.setLivingLuxuryMode(it) },
            isFitToScreenEnabled = isFitToScreenEnabled,
            onToggleFitToScreen = { viewModel.setFitToScreenEnabled(it) },
            trashedCount = trashedCount,
            onOpenTrashBin = { if (!isReadOnlyUser) onOpenTrashBinDialog() },
            isDriveSyncEnabled = isDriveSyncEnabled,
            onToggleDriveSync = { if (!isReadOnlyUser) viewModel.setDriveSyncEnabled(it) },
            lastDriveBackupTime = lastDriveBackupTime,
            onBackupToDrive = {
                if (!isReadOnlyUser) {
                    fileLaunchers.driveBackupLauncher.launch("respite_pulse_backup_${System.currentTimeMillis()}.json")
                }
            },
            onRestoreFromDrive = {
                if (!isReadOnlyUser) {
                    fileLaunchers.driveRestoreLauncher.launch(arrayOf("application/json", "text/*"))
                }
            },
            drawerIsOpen = (selectedNavPage == AppNavPage.SETTINGS),
            onCheckUpdate = { viewModel.checkForAppUpdate(manual = true) },
            availableUpdateVersion = (appUpdateState as? AppUpdateState.UpdateAvailable)?.versionName,
            isFullScreenPage = true,
            isReadOnly = isReadOnlyUser,
            signedInUserEmail = firebaseUserEmail ?: signedInUserEmail,
            selectedUserPersonnel = activeAccountPersonnel,
            onChangeUserPersona = if (!isReadOnlyUser || !isUserPersonaLockedState) onOpenPersonaPicker else null,
            onSwitchRole = onSwitchRole,
            cloudSyncState = cloudSyncState,
            onTriggerCloudSync = { viewModel.triggerManualCloudSync() },
            userNotificationHour = userNotificationHour,
            userNotificationMinute = userNotificationMinute,
            onSaveUserNotificationSchedule = { hour, minute ->
                if (!isReadOnlyUser) viewModel.setUserNotificationSchedule(hour, minute)
            },
            userAccessLogs = userAccessLogs,
            isUserAccessLogsLoading = isUserAccessLogsLoading,
            onRefreshUserAccessLogs = { viewModel.refreshUserAccessLogs() },
            onClearUserAccessLogs = { viewModel.clearUserAccessLogs() },
            liquidGlassOptics = liquidGlassOptics,
            onUpdateLiquidGlassOptics = { transform -> viewModel.updateLiquidGlassOptics(transform) },
            onResetLiquidGlassOptics = { viewModel.resetLiquidGlassOptics() },
            openWorkspaceSignal = openWorkspaceSignal,
            workspaceConfig = workspaceConfig,
            workspaceMembers = workspaceMembers,
            workspacePersonnelList = allPersonnelList,
            isWorkspaceActionLoading = isWorkspaceActionLoading,
            userWorkspaceKeyCode = userActivationKeyCode,
            isUserPersonaLocked = isUserPersonaLockedState,
            onEnsureWorkspaceInitialized = { viewModel.ensureWorkspaceInitializedNow() },
            onToggleWorkspacePaused = { viewModel.toggleWorkspaceKeyPaused() },
            onToggleWorkspaceRequireApproval = { viewModel.toggleWorkspaceRequireApproval() },
            onSetWorkspaceExpiryHours = { viewModel.setWorkspaceKeyExpiryHours(it) },
            onSetWorkspaceMaxMembers = { viewModel.setWorkspaceMaxMembers(it) },
            onRotateWorkspaceKey = { viewModel.rotateWorkspaceActivationKey(it) },
            onApproveWorkspaceMember = { viewModel.approveWorkspaceMember(it) },
            onRevokeWorkspaceMember = { viewModel.revokeWorkspaceMember(it) },
            onRemoveWorkspaceMember = { viewModel.removeWorkspaceMember(it) },
            onAssignWorkspaceMemberPersonnel = { uid, pid -> viewModel.assignWorkspaceMemberPersonnel(uid, pid) },
            onLeaveWorkspace = if (isReadOnlyUser) {
                { viewModel.leaveCurrentWorkspaceAsUser() }
            } else null,
            isSuperAdmin = isSuperAdmin,
            pendingAdminRequestsCount = pendingAdminRequestsCount,
            openSuperAdminSignal = openSuperAdminSignal,
            adminAccessRequests = adminAccessRequests,
            adminActivationCodes = adminActivationCodes,
            approvedAdmins = approvedAdmins,
            isSuperAdminConsoleLoading = isSuperAdminConsoleLoading,
            isSuperAdminActionLoading = isSuperAdminActionLoading,
            onApproveAdminRequest = { uid, onIssued -> viewModel.approveAdminAccessRequest(uid, onIssued) },
            onRejectOrDeleteAdminRequest = { uid, deleteEntirely -> viewModel.deleteOrRejectAdminRequest(uid, deleteEntirely) },
            onIssueManualAdminCode = { email, title, onIssued -> viewModel.issueManualAdminCode(email, title, onIssued) },
            onSetSubAdminStatus = { uid, code, status -> viewModel.setSubAdminStatus(uid, code, status) },
            onRotateSubAdminCode = { uid, oldCode, email, title, onRotated -> viewModel.rotateSubAdminCode(uid, oldCode, email, title, onRotated) },
            errorReports = errorReports,
            onSetErrorGroupStatus = { docIds, status -> viewModel.setErrorReportGroupStatus(docIds, status) },
            onDeleteErrorGroup = { docIds -> viewModel.deleteErrorReportGroup(docIds) },
            onClearResolvedErrors = { viewModel.clearResolvedErrorReports() },
            openAccountHubDirect = pendingOpenAccountHub,
            onConsumeOpenAccountHub = onConsumeOpenAccountHub,
            resetHomeSignal = resetSettingsHomeSignal,
            signedInUserPhotoUrl = firebaseUserPhotoUrl,
            signedInDisplayName = accountDisplayName,
            accountEffectiveDaysSinceDuty = accountDaysSinceDuty,
            accountLeaveRecordsCount = accountLeavesCount,
            topBarClearance = topBarClearance,
            bottomDockClearance = bottomDockClearance
        )
    }
}
