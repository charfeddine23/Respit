package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.AppThemeMode
import com.example.data.LiquidGlassOpticsConfig
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.DashboardStats
import com.example.ui.UndoAction
import com.example.ui.screens.LiquidGlassLabScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.ThemeEngine
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsRoute {
    HOME,
    ACCESS_ROLE,
    LANGUAGE,
    APPEARANCE,
    LIQUID_GLASS_LAB,
    SECURITY,
    NOTIFICATIONS,
    WORKSPACE_ACCESS,
    USER_ACCESS_LOG,
    BACKUP_RESTORE
}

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
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var currentRoute by rememberSaveable { mutableStateOf(SettingsRoute.HOME) }
    var showThemeEngineDialog by remember { mutableStateOf(false) }
    var showClearLogsConfirmDialog by remember { mutableStateOf(false) }
    val activeThemePreset = LocalThemePreset.current
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val accentCyan = activeThemePreset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val dividerColor = if (effectiveDark) Color(0x28475569) else Color(0x30CBD5E1)

    if (showThemeEngineDialog) {
        ThemeEnginePickerDialog(
            selectedThemeId = selectedThemeEngineId,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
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
        }
    }

    LaunchedEffect(openWorkspaceSignal, isReadOnly) {
        if (openWorkspaceSignal > 0 && !isReadOnly) {
            onEnsureWorkspaceInitialized()
            currentRoute = SettingsRoute.WORKSPACE_ACCESS
        }
    }

    LaunchedEffect(isReadOnly, currentRoute) {
        if (isReadOnly && (currentRoute == SettingsRoute.USER_ACCESS_LOG || currentRoute == SettingsRoute.WORKSPACE_ACCESS)) {
            currentRoute = SettingsRoute.HOME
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
                val homeScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(homeScroll)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    // SECTION 1: App Identity Header Card
                    val headerPrimary = accentCyan
                    val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = if (isFullScreenPage) 60.dp else 82.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(if (isFullScreenPage) 20.dp else 24.dp),
                                elevation = if (isFullScreenPage) 4.dp else 6.dp,
                                borderAlpha = 0.92f,
                                isDark = effectiveDark,
                                cornerRadius = if (isFullScreenPage) 20.dp else 24.dp
                            )
                            .testTag("drawer_header_language_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isFullScreenPage) 10.dp else 14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isFullScreenPage) 42.dp else 56.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(if (isFullScreenPage) 13.dp else 16.dp),
                                        cornerRadius = if (isFullScreenPage) 13.dp else 16.dp,
                                        isDark = effectiveDark,
                                        accent = headerPrimary,
                                        secondaryAccent = RoyalBlueAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.app_logo),
                                    contentDescription = AppStrings.get("app_icon_desc", currentLang),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(
                                        if (effectiveDark) Color.White else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.size(
                                        width = if (isFullScreenPage) 30.dp else 44.dp,
                                        height = if (isFullScreenPage) 28.dp else 38.dp
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.width(if (isFullScreenPage) 10.dp else 12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                val isArabicTitle = currentLang == AppLanguage.ARABIC
                                Text(
                                    text = AppStrings.get("app_title", currentLang),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = if (isArabicTitle) KufiArabicBrandFontFamily else FontFamily.Default,
                                        fontSize = if (isFullScreenPage) {
                                            if (isArabicTitle) 17.sp else 15.5.sp
                                        } else {
                                            if (isArabicTitle) 21.sp else 17.sp
                                        },
                                        lineHeight = if (isFullScreenPage) 21.sp else if (isArabicTitle) 26.sp else 22.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = AppStrings.get("app_subtitle", currentLang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = headerPrimary,
                                    fontSize = 11.sp,
                                    maxLines = if (isFullScreenPage) 1 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Role Status & Account Details Navigation Card
                    val roleBadgeText = AppStrings.get(
                        if (isReadOnly) "role_user_badge" else "role_admin_badge",
                        currentLang
                    )
                    DrawerNavigationItem(
                        icon = if (isReadOnly) Icons.Default.Person else Icons.Default.AdminPanelSettings,
                        iconTint = if (isReadOnly) EmeraldSuccess else RoyalBlueAccent,
                        title = AppStrings.get("role_switch_title", currentLang),
                        subtitle = if (isReadOnly && selectedUserPersonnel != null) {
                            "$roleBadgeText • ${selectedUserPersonnel.getLocalizedName(currentLang)}"
                        } else {
                            roleBadgeText
                        },
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.ACCESS_ROLE },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        testTag = "settings_nav_switch_role"
                    )

                    if (isReadOnly && !isUserPersonaLocked && onChangeUserPersona != null) {
                        val personaSubtitle = if (selectedUserPersonnel != null) {
                            "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}"
                        } else {
                            AppStrings.get("user_select_persona_none", currentLang)
                        }
                        DrawerNavigationItem(
                            icon = Icons.Default.Person,
                            iconTint = accentCyan,
                            title = AppStrings.get("user_select_persona_change_title", currentLang),
                            subtitle = personaSubtitle,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onChangeUserPersona,
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            testTag = "settings_nav_user_persona"
                        )
                    }

                    // Conditional Undo pill only when an undo action exists and not read-only
                    AnimatedVisibility(
                        visible = !isReadOnly && lastUndo != null,
                        enter = fadeIn(tween(200)) + expandVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 380f,
                                visibilityThreshold = IntSize.VisibilityThreshold
                            )
                        ),
                        exit = fadeOut(tween(140)) + shrinkVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 440f,
                                visibilityThreshold = IntSize.VisibilityThreshold
                            )
                        )
                    ) {
                        DrawerNavigationItem(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            iconTint = AmberWarning,
                            title = AppStrings.get("undo_btn", currentLang),
                            subtitle = lastUndo?.getDescription(currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onUndo,
                            testTag = "drawer_undo_item"
                        )
                    }

                    // SECTION 2: Appearance & Language
                    LiquidGlassSectionHighlight(
                        title = AppStrings.get("settings_sec_appearance", currentLang),
                        icon = Icons.Default.Palette,
                        accent = headerPrimary,
                        isDark = effectiveDark
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.Language,
                        iconTint = accentCyan,
                        title = AppStrings.get("settings_cat_language", currentLang),
                        subtitle = currentLang.displayName,
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.LANGUAGE },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = RoundedCornerShape(50.dp),
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = accentCyan,
                                        secondaryAccent = accentCyan,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = currentLang.name.take(2),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        testTag = "settings_nav_language"
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.Palette,
                        iconTint = headerPrimary,
                        title = AppStrings.get("settings_cat_appearance", currentLang),
                        subtitle = AppStrings.get("settings_cat_appearance_sub", currentLang),
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.APPEARANCE },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        testTag = "settings_nav_appearance"
                    )

                    // SECTION 3: Security, Alerts & Data Management
                    LiquidGlassSectionHighlight(
                        title = AppStrings.get("settings_sec_security", currentLang),
                        icon = Icons.Default.Shield,
                        accent = EmeraldSuccess,
                        isDark = effectiveDark
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.Shield,
                        iconTint = EmeraldSuccess,
                        title = AppStrings.get("settings_cat_security", currentLang),
                        subtitle = AppStrings.get("settings_cat_security_sub", currentLang),
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.SECURITY },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isBiometricEnabled || isNoScreenshotEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldSuccess)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        testTag = "settings_nav_security"
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.NotificationsActive,
                        iconTint = headerPrimary,
                        title = AppStrings.get("settings_cat_notifications", currentLang),
                        subtitle = AppStrings.get("settings_cat_notifications_sub", currentLang),
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.NOTIFICATIONS },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = RoundedCornerShape(50.dp),
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = headerPrimary,
                                        secondaryAccent = headerPrimary,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = "$dutyThreshold ${AppStrings.get("days", currentLang)}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = headerPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        testTag = "settings_nav_notifications"
                    )

                    if (!isReadOnly) {
                        val pendingJoinCount = remember(workspaceMembers) {
                            workspaceMembers.count { it.status == WorkspaceMemberStatus.PENDING }
                        }
                        val workspaceKeySummary = workspaceConfig?.keyCode?.takeIf { it.isNotBlank() }
                            ?: AppStrings.get("workspace_key_management_sub", currentLang)
                        DrawerNavigationItem(
                            icon = Icons.Default.Key,
                            iconTint = EmeraldSuccess,
                            title = AppStrings.get("workspace_key_management_title", currentLang),
                            subtitle = if (pendingJoinCount > 0) {
                                "$workspaceKeySummary • ${String.format(Locale.getDefault(), AppStrings.get("workspace_drawer_pending_fmt", currentLang), pendingJoinCount)}"
                            } else {
                                workspaceKeySummary
                            },
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = {
                                onEnsureWorkspaceInitialized()
                                currentRoute = SettingsRoute.WORKSPACE_ACCESS
                            },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (pendingJoinCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = AmberWarning
                                        ) {
                                            Text(
                                                text = if (pendingJoinCount > 99) "99+" else "$pendingJoinCount",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            testTag = "settings_nav_workspace_access"
                        )
                    }

                    if (!isReadOnly && isSuperAdmin && onOpenSuperAdminConsole != null) {
                        DrawerNavigationItem(
                            icon = Icons.Default.AdminPanelSettings,
                            iconTint = Color(0xFF7C3AED),
                            title = AppStrings.get("super_admin_manage_btn", currentLang),
                            subtitle = AppStrings.get("super_admin_console_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onOpenSuperAdminConsole,
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (pendingAdminRequestsCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = AmberWarning
                                        ) {
                                            Text(
                                                text = if (pendingAdminRequestsCount > 99) "99+" else "$pendingAdminRequestsCount",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            testTag = "settings_nav_super_admin_console"
                        )
                    }

                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.History,
                            iconTint = RoyalBlueAccent,
                            title = AppStrings.get("user_access_log_title", currentLang),
                            subtitle = AppStrings.get("user_access_log_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = {
                                onRefreshUserAccessLogs()
                                currentRoute = SettingsRoute.USER_ACCESS_LOG
                            },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (userAccessLogs.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier.liquidGlassPanel(
                                                shape = RoundedCornerShape(50.dp),
                                                cornerRadius = 50.dp,
                                                isDark = effectiveDark,
                                                accent = RoyalBlueAccent,
                                                secondaryAccent = RoyalBlueAccent,
                                                isSelected = true,
                                                softTintWhenSelected = true
                                            )
                                        ) {
                                            Text(
                                                text = if (userAccessLogs.size > 99) "99+" else "${userAccessLogs.size}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = RoyalBlueAccent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            testTag = "settings_nav_user_access_log"
                        )
                    }

                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.DeleteSweep,
                            iconTint = CoralRedAccent,
                            title = AppStrings.get("trash_bin_title", currentLang),
                            subtitle = AppStrings.get("trash_bin_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onOpenTrashBin,
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (trashedCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = CoralRedAccent
                                        ) {
                                            Text(
                                                text = if (trashedCount > 99) "99+" else "$trashedCount",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            testTag = "settings_nav_trash_bin"
                        )
                    }

                    DrawerNavigationItem(
                        icon = Icons.Default.CloudSync,
                        iconTint = RoyalBlueAccent,
                        title = AppStrings.get("settings_cat_backup", currentLang),
                        subtitle = AppStrings.get("settings_cat_backup_sub", currentLang),
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = { currentRoute = SettingsRoute.BACKUP_RESTORE },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        testTag = "settings_nav_backup_restore"
                    )

                    // SECTION 4: Updates & About
                    LiquidGlassSectionHighlight(
                        title = AppStrings.get("settings_sec_about", currentLang),
                        icon = Icons.Default.Info,
                        accent = accentCyan,
                        isDark = effectiveDark
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.RocketLaunch,
                        iconTint = accentCyan,
                        title = AppStrings.get("update_menu_title", currentLang),
                        subtitle = if (availableUpdateVersion != null) {
                            "${AppStrings.get("update_available_sub", currentLang)} • v$availableUpdateVersion"
                        } else {
                            "${AppStrings.get("update_menu_sub", currentLang)} (v${BuildConfig.VERSION_NAME})"
                        },
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = onCheckUpdate,
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (availableUpdateVersion != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldSuccess)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        testTag = "drawer_update_item"
                    )

                    DrawerNavigationItem(
                        icon = Icons.Default.Info,
                        iconTint = RoyalBlueAccent,
                        title = AppStrings.get("developer_info", currentLang),
                        subtitle = "Developed by Charfeddine Ka",
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = onOpenDeveloper,
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        testTag = "drawer_developer_item"
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Compact Liquid Glass Unit Overview Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(20.dp),
                                elevation = 4.dp,
                                isDark = effectiveDark,
                                cornerRadius = 20.dp
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(headerPrimary)
                            )
                            Text(
                                text = AppStrings.get("drawer_quick_stats", currentLang),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SidebarStatBadge(AppStrings.get("stat_total", currentLang), "${stats.total}", headerPrimary, isDarkMode, Modifier.weight(1f))
                            SidebarStatBadge(AppStrings.get("stat_on_leave", currentLang), "${stats.atHome}", RoyalBlueAccent, isDarkMode, Modifier.weight(1f))
                            SidebarStatBadge(AppStrings.get("stat_returning_today", currentLang), "${stats.returningToday}", AmberWarning, isDarkMode, Modifier.weight(1f))
                            SidebarStatBadge(AppStrings.get("stat_overdue", currentLang), "${stats.overdue}", Color(0xFFDC2626), isDarkMode, Modifier.weight(1f))
                        }
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }

            SettingsRoute.LANGUAGE -> {
                val langScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(langScroll)
                        .padding(16.dp)
                        .testTag("settings_language_page"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("language", currentLang),
                        subtitle = AppStrings.get("select_language", currentLang),
                        icon = Icons.Default.Language,
                        accentColor = accentCyan,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    val languageChoices = listOf(
                        Triple(
                            AppLanguage.ARABIC,
                            AppStrings.get("lang_ar_title", currentLang),
                            AppStrings.get("lang_ar_sub", currentLang)
                        ),
                        Triple(
                            AppLanguage.TAMAZIGHT,
                            AppStrings.get("lang_tzm_title", currentLang),
                            AppStrings.get("lang_tzm_sub", currentLang)
                        ),
                        Triple(
                            AppLanguage.FRENCH,
                            AppStrings.get("lang_fr_title", currentLang),
                            AppStrings.get("lang_fr_sub", currentLang)
                        ),
                        Triple(
                            AppLanguage.ENGLISH,
                            AppStrings.get("lang_en_title", currentLang),
                            AppStrings.get("lang_en_sub", currentLang)
                        )
                    )

                    languageChoices.forEach { (lang, title, subtitle) ->
                        val isSelected = currentLang == lang
                        val badgeCode = when (lang) {
                            AppLanguage.ARABIC -> "AR"
                            AppLanguage.TAMAZIGHT -> "ⵜⵎ"
                            AppLanguage.FRENCH -> "FR"
                            AppLanguage.ENGLISH -> "EN"
                        }
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectLanguage(lang)
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 60.dp)
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    isDark = activeThemePreset?.isDark ?: isDarkMode,
                                    accent = accentCyan,
                                    secondaryAccent = RoyalBlueAccent,
                                    isSelected = isSelected,
                                    softTintWhenSelected = true
                                )
                                .testTag("lang_option_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(13.dp),
                                            cornerRadius = 13.dp,
                                            isDark = activeThemePreset?.isDark ?: isDarkMode,
                                            accent = accentCyan,
                                            secondaryAccent = RoyalBlueAccent,
                                            isSelected = isSelected,
                                            softTintWhenSelected = !isSelected
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = badgeCode,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isSelected) Color.White else accentCyan
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = activeThemePreset?.textPrimary ?: if (isDarkMode) Color.White else SlateTextPrimary
                                    )
                                    Text(
                                        text = subtitle,
                                        fontSize = 11.sp,
                                        color = activeThemePreset?.textSecondary ?: if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = AppStrings.get("theme_engine_active", currentLang),
                                        tint = accentCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }

            SettingsRoute.APPEARANCE -> {
                val appScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(appScroll)
                        .padding(16.dp)
                        .testTag("settings_appearance_page"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("settings_cat_appearance", currentLang),
                        subtitle = AppStrings.get("settings_cat_appearance_sub", currentLang),
                        icon = Icons.Default.Palette,
                        accentColor = accentCyan,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    // 2.1 Dark Mode Toggle + Display Theme Switcher
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        TactileSwitchSettingRow(
                            icon = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            iconTint = if (isDarkMode) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                            title = if (isDarkMode) AppStrings.get("theme_dark", currentLang) else AppStrings.get("theme_light", currentLang),
                            subtitle = if (isDarkMode) AppStrings.get("drawer_dark_active", currentLang) else AppStrings.get("drawer_light_active", currentLang),
                            checked = isDarkMode,
                            trackColor = MaterialTheme.colorScheme.primary,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            rowTag = "drawer_theme_toggle",
                            onToggle = { onToggleTheme() }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = dividerColor)
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = AppStrings.get("theme_title", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkMode) Color(0xFFE2E8F0) else Color(0xFF1E293B),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TactileSegmentedOption(
                                label = AppStrings.get("theme_light_btn", currentLang),
                                icon = Icons.Default.LightMode,
                                selected = currentThemeMode == AppThemeMode.LIGHT,
                                accentColor = AmberWarning,
                                isDarkMode = isDarkMode,
                                haptic = haptic,
                                onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("appearance_theme_light_btn")
                            )
                            TactileSegmentedOption(
                                label = AppStrings.get("theme_dark_btn", currentLang),
                                icon = Icons.Default.DarkMode,
                                selected = currentThemeMode == AppThemeMode.DARK,
                                accentColor = accentCyan,
                                isDarkMode = isDarkMode,
                                haptic = haptic,
                                onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("appearance_theme_dark_btn")
                            )
                        }
                    }

                    // 2.2 Theme Engine
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        val engineAccent = activeThemePreset?.primary ?: accentCyan
                        val engineInteraction = remember { MutableInteractionSource() }
                        val enginePressed by engineInteraction.collectIsPressedAsState()
                        val engineScale by animateFloatAsState(
                            targetValue = if (enginePressed) 0.97f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "themeEngineRowScale"
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showThemeEngineDialog = true
                            },
                            interactionSource = engineInteraction,
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .graphicsLayer {
                                    scaleX = engineScale
                                    scaleY = engineScale
                                }
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    isDark = isDarkMode,
                                    accent = engineAccent,
                                    secondaryAccent = activeThemePreset?.secondary ?: RoyalBlueAccent,
                                    isSelected = true,
                                    softTintWhenSelected = true
                                )
                                .testTag("drawer_theme_engine_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(11.dp),
                                            cornerRadius = 11.dp,
                                            isDark = isDarkMode,
                                            accent = engineAccent,
                                            secondaryAccent = activeThemePreset?.secondary ?: RoyalBlueAccent,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = engineAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = AppStrings.get("theme_engine_title", currentLang),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = activeThemePreset?.textPrimary
                                                ?: if (isDarkMode) Color.White else Color(0xFF0F172A)
                                        )
                                        Box(
                                            modifier = Modifier.liquidGlassPanel(
                                                shape = RoundedCornerShape(50.dp),
                                                cornerRadius = 50.dp,
                                                isDark = isDarkMode,
                                                accent = engineAccent,
                                                secondaryAccent = engineAccent,
                                                isSelected = true,
                                                softTintWhenSelected = true
                                            )
                                        ) {
                                            Text(
                                                text = "${ThemeEngine.allThemes.size}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = engineAccent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    val previewPreset = ThemeEngine.findById(selectedThemeEngineId)
                                    Text(
                                        text = previewPreset?.name ?: AppStrings.get("theme_engine_sub", currentLang),
                                        fontSize = 10.5.sp,
                                        color = if (previewPreset != null) engineAccent
                                        else (activeThemePreset?.textSecondary ?: if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)),
                                        fontWeight = if (previewPreset != null) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (previewPreset != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            previewPreset.previewSwatches.forEach { swatch ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(swatch)
                                                )
                                            }
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = engineAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // 2.3 Dynamic Animations & Living Breathing Luxury
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        TactileSwitchSettingRow(
                            icon = Icons.Default.Speed,
                            iconTint = accentCyan,
                            title = AppStrings.get("dynamic_animations_title", currentLang),
                            subtitle = AppStrings.get(
                                if (isDynamicAnimationsEnabled) "dynamic_animations_active" else "dynamic_animations_disabled",
                                currentLang
                            ),
                            subtitleColor = if (isDynamicAnimationsEnabled) EmeraldSuccess else AmberWarning,
                            checked = isDynamicAnimationsEnabled,
                            trackColor = accentCyan,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            switchTag = "drawer_dynamic_animations_toggle",
                            onToggle = { enabled ->
                                onToggleDynamicAnimations(enabled)
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (enabled) "dynamic_animations_active" else "dynamic_animations_disabled",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                        Text(
                            text = AppStrings.get("dynamic_animations_desc", currentLang),
                            fontSize = 10.5.sp,
                            lineHeight = 14.5.sp,
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = dividerColor)
                        Spacer(modifier = Modifier.height(4.dp))

                        val luxuryAccent = activeThemePreset?.primary ?: AmberWarning
                        TactileSwitchSettingRow(
                            icon = Icons.Default.AutoAwesome,
                            iconTint = luxuryAccent,
                            title = AppStrings.get("living_luxury_title", currentLang),
                            subtitle = AppStrings.get(
                                if (isLivingLuxuryMode) "living_luxury_active" else "living_luxury_inactive",
                                currentLang
                            ),
                            subtitleColor = if (isLivingLuxuryMode) luxuryAccent else null,
                            checked = isLivingLuxuryMode,
                            trackColor = luxuryAccent,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            switchTag = "drawer_living_luxury_toggle",
                            onToggle = { enabled ->
                                onToggleLivingLuxuryMode(enabled)
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (enabled) "living_luxury_enabled_toast" else "living_luxury_disabled_toast",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )

                        HorizontalDivider(color = dividerColor)
                        Spacer(modifier = Modifier.height(4.dp))

                        TactileSwitchSettingRow(
                            icon = Icons.Default.Fullscreen,
                            iconTint = RoyalBlueAccent,
                            title = AppStrings.get("fit_to_screen_title", currentLang),
                            subtitle = AppStrings.get(
                                if (isFitToScreenEnabled) "fit_to_screen_active" else "fit_to_screen_inactive",
                                currentLang
                            ),
                            subtitleColor = if (isFitToScreenEnabled) EmeraldSuccess else null,
                            checked = isFitToScreenEnabled,
                            trackColor = RoyalBlueAccent,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            switchTag = "drawer_fit_to_screen_toggle",
                            onToggle = { enabled ->
                                onToggleFitToScreen(enabled)
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (enabled) "fit_to_screen_enabled_toast" else "fit_to_screen_disabled_toast",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    // 2.4 Liquid Glass Lab (AGSL) Entry & Activation Toggle
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        TactileSwitchSettingRow(
                            icon = Icons.Default.AutoAwesome,
                            iconTint = RoyalBlueAccent,
                            title = AppStrings.get("full_app_glass_title", currentLang),
                            subtitle = AppStrings.get(
                                if (liquidGlassOptics.isFullAppGlassEnabled) "full_app_glass_active_sub" else "full_app_glass_inactive_sub",
                                currentLang
                            ),
                            subtitleColor = if (liquidGlassOptics.isFullAppGlassEnabled) RoyalBlueAccent else null,
                            checked = liquidGlassOptics.isFullAppGlassEnabled,
                            trackColor = RoyalBlueAccent,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            rowTag = "appearance_liquid_glass_agsl_row",
                            switchTag = "appearance_liquid_glass_agsl_switch",
                            onToggle = { enabled ->
                                onUpdateLiquidGlassOptics { it.copy(isFullAppGlassEnabled = enabled) }
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (enabled) "full_app_glass_enabled_toast" else "full_app_glass_disabled_toast",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = dividerColor)
                        Spacer(modifier = Modifier.height(6.dp))

                        DrawerNavigationItem(
                            icon = Icons.Default.Tune,
                            iconTint = RoyalBlueAccent,
                            title = AppStrings.get("liquid_glass_lab_title", currentLang),
                            subtitle = AppStrings.get("liquid_glass_lab_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = { currentRoute = SettingsRoute.LIQUID_GLASS_LAB },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.liquidGlassPanel(
                                            shape = RoundedCornerShape(50.dp),
                                            cornerRadius = 50.dp,
                                            isDark = effectiveDark,
                                            accent = RoyalBlueAccent,
                                            secondaryAccent = accentCyan,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                    ) {
                                        Text(
                                            text = "AGSL",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = RoyalBlueAccent,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            testTag = "appearance_liquid_glass_lab_button"
                        )
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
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
                val secScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(secScroll)
                        .padding(16.dp)
                        .testTag("settings_security_page"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("settings_cat_security", currentLang),
                        subtitle = AppStrings.get("settings_cat_security_sub", currentLang),
                        icon = Icons.Default.Shield,
                        accentColor = Color(0xFF10B981),
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        TactileSwitchSettingRow(
                            icon = Icons.Default.Fingerprint,
                            iconTint = accentCyan,
                            title = AppStrings.get("biometric_lock_title", currentLang),
                            subtitle = AppStrings.get(
                                if (isBiometricEnabled) "biometric_lock_active_sub" else "biometric_lock_inactive_sub",
                                currentLang
                            ),
                            subtitleColor = if (isBiometricEnabled) Color(0xFF10B981) else null,
                            checked = isBiometricEnabled,
                            trackColor = accentCyan,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            switchTag = "drawer_biometric_lock_toggle",
                            onToggle = { isChecked ->
                                onToggleBiometric(isChecked)
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (isChecked) "biometric_lock_enabled_toast" else "biometric_lock_disabled_toast",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )

                        AnimatedVisibility(
                            visible = isBiometricEnabled,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 380f,
                                    visibilityThreshold = IntSize.VisibilityThreshold
                                )
                            ) + fadeIn(tween(200)),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 440f,
                                    visibilityThreshold = IntSize.VisibilityThreshold
                                )
                            ) + fadeOut(tween(140))
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(6.dp))
                                TactileActionPillButton(
                                    text = AppStrings.get("lock_now_btn", currentLang),
                                    icon = Icons.Default.Lock,
                                    accentColor = accentCyan,
                                    isFilled = false,
                                    isDarkMode = isDarkMode,
                                    haptic = haptic,
                                    onClick = onLockNow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("drawer_lock_now_button")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        HorizontalDivider(color = dividerColor)
                        Spacer(modifier = Modifier.height(4.dp))

                        TactileSwitchSettingRow(
                            icon = Icons.Default.VisibilityOff,
                            iconTint = Color(0xFF10B981),
                            title = AppStrings.get("no_screenshot_title", currentLang),
                            subtitle = AppStrings.get(
                                if (isNoScreenshotEnabled) "no_screenshot_active_sub" else "no_screenshot_inactive_sub",
                                currentLang
                            ),
                            subtitleColor = if (isNoScreenshotEnabled) Color(0xFF10B981) else null,
                            checked = isNoScreenshotEnabled,
                            enabled = true,
                            trackColor = Color(0xFF10B981),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            switchTag = "drawer_no_screenshot_toggle",
                            onToggle = { isChecked ->
                                onToggleNoScreenshot(isChecked)
                                Toast.makeText(
                                    context,
                                    AppStrings.get(
                                        if (isChecked) "no_screenshot_enabled_toast" else "no_screenshot_disabled_toast",
                                        currentLang
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }

            SettingsRoute.NOTIFICATIONS -> {
                val notifScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(notifScroll)
                        .padding(16.dp)
                        .testTag("settings_notifications_page"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("settings_cat_notifications", currentLang),
                        subtitle = AppStrings.get("settings_cat_notifications_sub", currentLang),
                        icon = Icons.Default.NotificationsActive,
                        accentColor = accentCyan,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    // 4.1 Check / Scan Notifications
                    DrawerNavigationItem(
                        icon = Icons.Default.NotificationsActive,
                        iconTint = accentCyan,
                        title = AppStrings.get("check_notifications", currentLang),
                        subtitle = AppStrings.get("drawer_notif_sub", currentLang),
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = onCheckNotifications,
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        testTag = "drawer_notifications_item"
                    )

                    // 4.2 Leave Eligibility Threshold (Days) Slider & Quick Presets (Isolated per role profile)
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EventAvailable,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = AppStrings.get("duty_threshold_title", currentLang),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = accentCyan.copy(alpha = if (isDarkMode) 0.20f else 0.12f),
                                border = BorderStroke(1.dp, accentCyan.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "$dutyThreshold ${AppStrings.get("days", currentLang)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = AppStrings.get("duty_threshold_desc", currentLang),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )

                        Slider(
                            value = dutyThreshold.toFloat(),
                            onValueChange = { newVal ->
                                if (isReadOnly) return@Slider
                                val rounded = newVal.toInt()
                                if (rounded != dutyThreshold) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSaveThreshold(rounded)
                            },
                            enabled = !isReadOnly,
                            valueRange = 10f..180f,
                            steps = 33,
                            colors = SliderDefaults.colors(
                                thumbColor = accentCyan,
                                activeTrackColor = accentCyan,
                                inactiveTrackColor = if (isDarkMode) Color(0x33475569) else Color(0xFFE2E8F0)
                            ),
                            modifier = Modifier.testTag("threshold_slider")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(30, 45, 60, 90).forEach { preset ->
                                val selected = dutyThreshold == preset
                                FilterChip(
                                    selected = selected,
                                    enabled = !isReadOnly,
                                    onClick = {
                                        if (isReadOnly) return@FilterChip
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSaveThreshold(preset)
                                    },
                                    label = {
                                        Text(
                                            text = "$preset",
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("threshold_preset_$preset"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = if (isDarkMode) Color(0x33334155) else Color(0xFFF1F5F9),
                                        selectedContainerColor = accentCyan,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        if (isReadOnly) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = AppStrings.get("duty_threshold_readonly_note", currentLang),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = accentCyan,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("duty_threshold_readonly_note")
                            )
                        }
                    }

                    // 4.3 Daily User Notification Time (Admin-editable, read-only for User)
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_user_notif_time_card"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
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
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = RoyalBlueAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = AppStrings.get("user_notif_schedule_title", currentLang),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = RoyalBlueAccent.copy(alpha = if (isDarkMode) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, RoyalBlueAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.testTag("user_notif_time_badge")
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", userNotificationHour, userNotificationMinute),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RoyalBlueAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = AppStrings.get("user_notif_schedule_desc", currentLang),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )

                        if (!isReadOnly) {
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Hour Adjuster
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(14.dp),
                                            cornerRadius = 14.dp,
                                            isDark = effectiveDark,
                                            accent = RoyalBlueAccent,
                                            secondaryAccent = accentCyan
                                        )
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = AppStrings.get("user_notif_hour_label", currentLang),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val nextHour = (userNotificationHour + 23) % 24
                                                    onSaveUserNotificationSchedule(nextHour, userNotificationMinute)
                                                },
                                                shape = CircleShape,
                                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("notif_hour_minus")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Remove,
                                                        contentDescription = AppStrings.get("user_notif_hour_label", currentLang),
                                                        tint = RoyalBlueAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = String.format(Locale.US, "%02d", userNotificationHour),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                                            )
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val nextHour = (userNotificationHour + 1) % 24
                                                    onSaveUserNotificationSchedule(nextHour, userNotificationMinute)
                                                },
                                                shape = CircleShape,
                                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("notif_hour_plus")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = AppStrings.get("user_notif_hour_label", currentLang),
                                                        tint = RoyalBlueAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Minute Adjuster
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(14.dp),
                                            cornerRadius = 14.dp,
                                            isDark = effectiveDark,
                                            accent = RoyalBlueAccent,
                                            secondaryAccent = accentCyan
                                        )
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = AppStrings.get("user_notif_minute_label", currentLang),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val nextMinute = (userNotificationMinute + 55) % 60
                                                    onSaveUserNotificationSchedule(userNotificationHour, nextMinute)
                                                },
                                                shape = CircleShape,
                                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("notif_minute_minus")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Remove,
                                                        contentDescription = AppStrings.get("user_notif_minute_label", currentLang),
                                                        tint = RoyalBlueAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = String.format(Locale.US, "%02d", userNotificationMinute),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                                            )
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val nextMinute = (userNotificationMinute + 5) % 60
                                                    onSaveUserNotificationSchedule(userNotificationHour, nextMinute)
                                                },
                                                shape = CircleShape,
                                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("notif_minute_plus")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = AppStrings.get("user_notif_minute_label", currentLang),
                                                        tint = RoyalBlueAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(19, 20, 21, 22).forEach { presetHour ->
                                    val selected = userNotificationHour == presetHour && userNotificationMinute == 0
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSaveUserNotificationSchedule(presetHour, 0)
                                            Toast.makeText(
                                                context,
                                                AppStrings.get("user_notif_saved_toast", currentLang),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        label = {
                                            Text(
                                                text = "$presetHour:00",
                                                fontSize = 10.5.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("notif_preset_${presetHour}_00"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = if (isDarkMode) Color(0x33334155) else Color(0xFFF1F5F9),
                                            selectedContainerColor = RoyalBlueAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            if (userNotificationHour != 20 || userNotificationMinute != 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TactileActionPillButton(
                                    text = AppStrings.get("user_notif_reset_default", currentLang),
                                    icon = Icons.Default.RestartAlt,
                                    accentColor = RoyalBlueAccent,
                                    isFilled = false,
                                    isDarkMode = isDarkMode,
                                    haptic = haptic,
                                    onClick = {
                                        onSaveUserNotificationSchedule(20, 0)
                                        Toast.makeText(
                                            context,
                                            AppStrings.get("user_notif_saved_toast", currentLang),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notif_reset_default_btn")
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = String.format(
                                    Locale.US,
                                    AppStrings.get("user_notif_schedule_readonly_note", currentLang),
                                    userNotificationHour,
                                    userNotificationMinute
                                ),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = RoyalBlueAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("user_notif_schedule_readonly_note")
                            )
                        }
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }

            SettingsRoute.WORKSPACE_ACCESS -> {
                if (isReadOnly) {
                    Box(modifier = Modifier.fillMaxWidth())
                } else {
                    WorkspaceKeyManagementContent(
                        workspaceConfig = workspaceConfig,
                        members = workspaceMembers,
                        allPersonnel = workspacePersonnelList,
                        isLoading = isWorkspaceActionLoading,
                        currentLang = currentLang,
                        isDarkMode = isDarkMode,
                        isNoScreenshotEnabled = isNoScreenshotEnabled,
                        topBarClearance = topBarClearance,
                        bottomDockClearance = bottomDockClearance,
                        isFullScreenPage = isFullScreenPage,
                        onBack = { currentRoute = SettingsRoute.HOME },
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
            }

            SettingsRoute.USER_ACCESS_LOG -> {
                if (isReadOnly) {
                    Box(modifier = Modifier.fillMaxWidth())
                } else {
                    val logsScroll = rememberScrollState()
                    val logDateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth()
                            .verticalScroll(logsScroll)
                            .padding(16.dp)
                            .testTag("settings_user_access_log_page"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isFullScreenPage && topBarClearance > 0.dp) {
                            Spacer(modifier = Modifier.height(topBarClearance))
                        }
                        SettingsSubPageHeader(
                            title = AppStrings.get("user_access_log_title", currentLang),
                            subtitle = AppStrings.get("user_access_log_sub", currentLang),
                            icon = Icons.Default.History,
                            accentColor = RoyalBlueAccent,
                            isDarkMode = isDarkMode,
                            backContentDesc = AppStrings.get("back", currentLang),
                            haptic = haptic,
                            onBack = { currentRoute = SettingsRoute.HOME }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TactileActionPillButton(
                                text = AppStrings.get("user_access_log_refresh", currentLang),
                                icon = Icons.Default.Refresh,
                                accentColor = accentCyan,
                                isFilled = false,
                                isDarkMode = isDarkMode,
                                haptic = haptic,
                                onClick = onRefreshUserAccessLogs,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("user_access_log_refresh_btn")
                            )
                            TactileActionPillButton(
                                text = AppStrings.get("delete", currentLang),
                                icon = Icons.Default.DeleteSweep,
                                accentColor = CoralRedAccent,
                                isFilled = false,
                                isDarkMode = isDarkMode,
                                haptic = haptic,
                                onClick = {
                                    if (userAccessLogs.isNotEmpty()) {
                                        showClearLogsConfirmDialog = true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("user_access_log_clear_btn")
                            )
                        }

                        if (isUserAccessLogsLoading && userAccessLogs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accentCyan)
                            }
                        } else if (userAccessLogs.isEmpty()) {
                            CleanSettingsCard(isDarkMode = isDarkMode) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp)
                                        .testTag("user_access_log_empty"),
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
                                        color = if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary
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

                                CleanSettingsCard(isDarkMode = isDarkMode) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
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
                                                            color = if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50.dp),
                                                color = eventTint.copy(alpha = if (isDarkMode) 0.22f else 0.12f),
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
                                                color = if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary,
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

                        if (isFullScreenPage) {
                            Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                        }
                    }
                }
            }

            SettingsRoute.ACCESS_ROLE -> {
                val roleScroll = rememberScrollState()
                val roleAccent = if (isReadOnly) EmeraldSuccess else RoyalBlueAccent
                val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
                val textSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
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

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(roleScroll)
                        .padding(16.dp)
                        .testTag("settings_access_role_page"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("role_switch_title", currentLang),
                        subtitle = accountTypeTitle,
                        icon = if (isReadOnly) Icons.Default.Person else Icons.Default.AdminPanelSettings,
                        accentColor = roleAccent,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("access_role_account_card"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = roleAccent,
                                            secondaryAccent = accentCyan,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isReadOnly) Icons.Default.Person else Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = roleAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = AppStrings.get("access_role_account_section", currentLang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = roleAccent
                                    )
                                    Text(
                                        text = accountIdentityDisplay,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("access_role_account_email_text")
                                    )
                                }

                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = CircleShape,
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = roleAccent,
                                        secondaryAccent = accentCyan,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = accountBadge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = roleAccent,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .testTag("access_role_type_badge")
                                    )
                                }
                            }

                            HorizontalDivider(color = dividerColor)

                            // Personal Google Email / Admin Email row
                            if (!resolvedEmailDisplay.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AppStrings.get("access_role_account_email_label", currentLang),
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                        Text(
                                            text = resolvedEmailDisplay,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }

                            if (isReadOnly && userWorkspaceKeyCode.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AppStrings.get("account_workspace_key_label", currentLang),
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                        Text(
                                            text = userWorkspaceKeyCode,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldSuccess
                                        )
                                    }
                                }
                            }

                            // Account Type row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = roleAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = AppStrings.get("access_role_account_type_label", currentLang),
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                    Text(
                                        text = accountTypeTitle,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = roleAccent,
                                        modifier = Modifier.testTag("access_role_account_type_text")
                                    )
                                }
                            }

                            if (isReadOnly && selectedUserPersonnel != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AppStrings.get("user_select_persona_change_title", currentLang),
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                        Text(
                                            text = "${formatRank(selectedUserPersonnel.rank, currentLang)} / ${selectedUserPersonnel.getLocalizedName(currentLang)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = dividerColor)

                            // Permissions description
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = roleAccent,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = AppStrings.get("access_role_permissions_label", currentLang),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = accountPermissionsDesc,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (isReadOnly && onLeaveWorkspace != null) {
                        TactileActionPillButton(
                            text = AppStrings.get("account_leave_workspace_btn", currentLang),
                            icon = Icons.Default.LinkOff,
                            accentColor = AmberWarning,
                            isFilled = false,
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onLeaveWorkspace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("access_role_leave_workspace_btn")
                        )
                    }

                    // Prominent Log Out Button ("تسجيل الخروج")
                    TactileActionPillButton(
                        text = AppStrings.get("logout_btn", currentLang),
                        icon = Icons.AutoMirrored.Filled.Logout,
                        accentColor = RedDanger,
                        isFilled = true,
                        isDarkMode = isDarkMode,
                        haptic = haptic,
                        onClick = onSwitchRole,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("access_role_logout_btn")
                    )

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }

            SettingsRoute.BACKUP_RESTORE -> {
                val backupScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(backupScroll)
                        .padding(16.dp)
                        .testTag("settings_backup_restore_page"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isFullScreenPage && topBarClearance > 0.dp) {
                        Spacer(modifier = Modifier.height(topBarClearance))
                    }
                    SettingsSubPageHeader(
                        title = AppStrings.get("settings_cat_backup", currentLang),
                        subtitle = AppStrings.get("settings_cat_backup_sub", currentLang),
                        icon = Icons.Default.CloudSync,
                        accentColor = accentCyan,
                        isDarkMode = isDarkMode,
                        backContentDesc = AppStrings.get("back", currentLang),
                        haptic = haptic,
                        onBack = { currentRoute = SettingsRoute.HOME }
                    )

                    // Automatic Cloud Sync Status Card (Available to Admin & User)
                    CleanSettingsCard(isDarkMode = isDarkMode) {
                        val syncAccent = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> EmeraldSuccess
                            CloudSyncPhase.SYNCING -> accentCyan
                            CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                            CloudSyncPhase.ERROR -> CoralRedAccent
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                        }
                        val syncIcon = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                            CloudSyncPhase.SYNCING -> Icons.Default.Sync
                            CloudSyncPhase.OFFLINE_PENDING,
                            CloudSyncPhase.ERROR,
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                        }
                        val syncStatusHeadline = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> AppStrings.get(
                                if (isReadOnly) "cloud_sync_readonly_note" else "cloud_sync_synced",
                                currentLang
                            )
                            CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_syncing", currentLang)
                            CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_offline", currentLang)
                            CloudSyncPhase.ERROR -> cloudSyncState.errorMessage?.takeIf { it.isNotBlank() }
                                ?: AppStrings.get("cloud_sync_error", currentLang)
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_guest", currentLang)
                        }
                        val syncBadgeLabel = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_badge_synced", currentLang)
                            CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_badge_syncing", currentLang)
                            CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_badge_offline", currentLang)
                            CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_badge_error", currentLang)
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_badge_guest", currentLang)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_sync_status_card"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(12.dp),
                                                cornerRadius = 12.dp,
                                                isDark = effectiveDark,
                                                accent = syncAccent,
                                                secondaryAccent = RoyalBlueAccent,
                                                isSelected = true,
                                                softTintWhenSelected = true
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = syncIcon,
                                            contentDescription = null,
                                            tint = syncAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AppStrings.get("cloud_sync_title", currentLang),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = syncStatusHeadline,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = syncAccent,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = CircleShape,
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = syncAccent,
                                        secondaryAccent = syncAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = syncBadgeLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = syncAccent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = AppStrings.get("cloud_sync_sub", currentLang),
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                color = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                            )

                            if (cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                                val syncAccountEmail = cloudSyncState.signedInEmail?.takeIf { it.isNotBlank() }
                                    ?: signedInUserEmail?.takeIf { it.isNotBlank() }
                                if (!syncAccountEmail.isNullOrBlank()) {
                                    Text(
                                        text = syncAccountEmail,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        AppStrings.get("cloud_sync_counts_fmt", currentLang),
                                        cloudSyncState.syncedPersonnelCount,
                                        cloudSyncState.syncedLeavesCount,
                                        cloudSyncState.syncedPermanenceCount
                                    ),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activeThemePreset?.textPrimary ?: if (effectiveDark) Color(0xFFE2E8F0) else SlateTextPrimary
                                )

                                Text(
                                    text = "${AppStrings.get("cloud_sync_last", currentLang)} ${
                                        if (cloudSyncState.lastSyncTimeMillis > 0L) sdf.format(Date(cloudSyncState.lastSyncTimeMillis))
                                        else AppStrings.get("drive_never", currentLang)
                                    }",
                                    fontSize = 10.5.sp,
                                    color = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                                )

                                TactileActionPillButton(
                                    text = AppStrings.get("cloud_sync_now_btn", currentLang),
                                    icon = Icons.Default.CloudSync,
                                    accentColor = syncAccent,
                                    isFilled = true,
                                    isDarkMode = isDarkMode,
                                    haptic = haptic,
                                    onClick = onTriggerCloudSync,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cloud_sync_now_btn")
                                )
                            }
                        }
                    }

                    // 6.1 Backup & Data (JSON/CSV) - Admin only
                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.Share,
                            iconTint = accentCyan,
                            title = AppStrings.get("export_data", currentLang),
                            subtitle = AppStrings.get("drawer_data_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onOpenBackup,
                            testTag = "drawer_backup_item"
                        )
                    }

                    // 6.2 Export PDF Report (Admin only)
                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.PictureAsPdf,
                            iconTint = Color(0xFFDC2626),
                            title = AppStrings.get("export_pdf", currentLang),
                            subtitle = AppStrings.get("drawer_pdf_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onExportPdf,
                            testTag = "drawer_pdf_item"
                        )
                    }

                    // 6.3 Export Database to Excel (.xlsx) (Admin only)
                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.TableView,
                            iconTint = EmeraldSuccess,
                            title = AppStrings.get("room_export_xlsx_btn", currentLang),
                            subtitle = AppStrings.get("excel_export_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onExportExcel,
                            testTag = "drawer_excel_item"
                        )
                    }

                    // 6.4 Google Drive Backup Card (Admin only)
                    if (!isReadOnly) {
                        CleanSettingsCard(isDarkMode = isDarkMode) {
                            TactileSwitchSettingRow(
                                icon = Icons.Default.CloudSync,
                                iconTint = RoyalBlueAccent,
                                title = AppStrings.get("drive_backup_title", currentLang),
                                subtitle = "${AppStrings.get("drive_last_backup", currentLang)} ${if (lastDriveBackupTime > 0L) sdf.format(Date(lastDriveBackupTime)) else AppStrings.get("drive_never", currentLang)}",
                                checked = isDriveSyncEnabled,
                                trackColor = RoyalBlueAccent,
                                isDarkMode = isDarkMode,
                                haptic = haptic,
                                switchTag = "drawer_drive_sync_toggle",
                                onToggle = { onToggleDriveSync(it) }
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TactileActionPillButton(
                                    text = AppStrings.get("drive_backup_btn", currentLang),
                                    icon = Icons.Default.CloudUpload,
                                    accentColor = RoyalBlueAccent,
                                    isFilled = true,
                                    isDarkMode = isDarkMode,
                                    haptic = haptic,
                                    onClick = onBackupToDrive,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("drawer_drive_backup_btn")
                                )
                                TactileActionPillButton(
                                    text = AppStrings.get("drive_restore_btn", currentLang),
                                    icon = Icons.Default.CloudDownload,
                                    accentColor = RoyalBlueAccent,
                                    isFilled = false,
                                    isDarkMode = isDarkMode,
                                    haptic = haptic,
                                    onClick = onRestoreFromDrive,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("drawer_drive_restore_btn")
                                )
                            }
                        }
                    }

                    // 6.5 Room DB Management (Admin only)
                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.Storage,
                            iconTint = accentCyan,
                            title = AppStrings.get("nav_database", currentLang),
                            subtitle = AppStrings.get("room_db_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onOpenRoomDatabase,
                            testTag = "drawer_room_db_item"
                        )
                    }

                    // 6.6 Restore Demo Data (Admin only)
                    if (!isReadOnly) {
                        DrawerNavigationItem(
                            icon = Icons.Default.Refresh,
                            iconTint = AmberWarning,
                            title = AppStrings.get("drawer_reset_title", currentLang),
                            subtitle = AppStrings.get("drawer_reset_sub", currentLang),
                            isDarkMode = isDarkMode,
                            haptic = haptic,
                            onClick = onResetSampleData,
                            testTag = "drawer_reset_item"
                        )
                    }

                    if (isFullScreenPage) {
                        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSubPageHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isDarkMode: Boolean,
    backContentDesc: String,
    haptic: HapticFeedback,
    onBack: () -> Unit
) {
    val activeThemePreset = LocalThemePreset.current
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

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
        }
    }
}

@Composable
private fun CleanSettingsCard(
    isDarkMode: Boolean,
    content: @Composable () -> Unit
) {
    val activeThemePreset = LocalThemePreset.current
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val isLivingLuxury = LocalLivingLuxuryMode.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(20.dp),
                elevation = if (isLivingLuxury) 6.dp else 4.dp,
                borderAlpha = if (isLivingLuxury) 0.95f else 0.85f,
                isDark = effectiveDark,
                cornerRadius = 20.dp
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun TactileSegmentedOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    isDarkMode: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "segmentScale"
    )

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
                isSelected = selected,
                softTintWhenSelected = true
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) accentColor else (preset?.textPrimary ?: if (effectiveDark) Color(0xFFCBD5E1) else SlateTextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TactileSwitchSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    subtitleColor: Color? = null,
    checked: Boolean,
    enabled: Boolean = true,
    trackColor: Color,
    isDarkMode: Boolean,
    haptic: HapticFeedback,
    rowTag: String? = null,
    switchTag: String? = null,
    onToggle: (Boolean) -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "switchRowScale"
    )

    Surface(
        onClick = {
            if (!enabled) return@Surface
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggle(!checked)
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled && isPressed) iconTint.copy(alpha = if (effectiveDark) 0.14f else 0.09f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.72f
            }
            .then(if (rowTag != null) Modifier.testTag(rowTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(11.dp),
                            cornerRadius = 11.dp,
                            isDark = effectiveDark,
                            accent = iconTint,
                            secondaryAccent = iconTint,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = subtitleColor ?: preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
                    )
                }
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = { newValue ->
                    if (!enabled) return@Switch
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle(newValue)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = trackColor
                ),
                modifier = if (switchTag != null) Modifier.testTag(switchTag) else Modifier
            )
        }
    }
}

@Composable
private fun TactileActionPillButton(
    text: String,
    icon: ImageVector,
    accentColor: Color,
    isFilled: Boolean,
    isDarkMode: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "actionPillScale"
    )
    val labelColor = when {
        isFilled -> contrastOnAccent(accentColor)
        else -> accentColor
    }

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
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = labelColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerNavigationItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    isDarkMode: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String
) {
    val activeThemePreset = LocalThemePreset.current
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "drawerItemScale"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassPanel(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                isDark = effectiveDark,
                accent = iconTint,
                secondaryAccent = RoyalBlueAccent,
                isSelected = isPressed,
                softTintWhenSelected = true
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(11.dp),
                        cornerRadius = 11.dp,
                        isDark = effectiveDark,
                        accent = iconTint,
                        secondaryAccent = iconTint,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(6.dp))
                trailingContent()
            }
        }
    }
}

@Composable
private fun SidebarStatBadge(
    label: String,
    value: String,
    color: Color,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    Box(
        modifier = modifier
            .liquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                isDark = effectiveDark,
                accent = color,
                secondaryAccent = color,
                isSelected = true,
                softTintWhenSelected = true
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = color)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = preset?.textPrimary ?: if (effectiveDark) Color(0xFFE2E8F0) else SlateTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
