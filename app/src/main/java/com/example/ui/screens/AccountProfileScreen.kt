package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccountHeroIndigo = Color(0xFF5B3DF5)

@Composable
fun AccountProfileScreen(
    isReadOnly: Boolean,
    displayName: String,
    signedInEmail: String?,
    selectedPersonnel: Personnel?,
    effectiveDaysSinceDuty: Long,
    leaveRecordsCount: Int,
    cloudSyncState: CloudSyncStatusSnapshot,
    isDriveSyncEnabled: Boolean,
    lastDriveBackupTime: Long,
    isBiometricEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    dutyThresholdDays: Int,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    workspaceKeyCode: String = "",
    isPersonaLocked: Boolean = false,
    onOpenWorkspaceManagement: (() -> Unit)? = null,
    onLeaveWorkspace: (() -> Unit)? = null,
    isSuperAdmin: Boolean = false,
    pendingAdminRequestsCount: Int = 0,
    onOpenSuperAdminConsole: (() -> Unit)? = null,
    topClearance: Dp = 0.dp,
    bottomClearance: Dp = 0.dp,
    onBack: () -> Unit,
    onTriggerSync: () -> Unit,
    onChangeUserPersona: (() -> Unit)? = null,
    onSwitchRole: () -> Unit
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else AccountHeroIndigo
    val roleAccent = if (isReadOnly) EmeraldSuccess else AccountHeroIndigo

    val density = LocalDensity.current
    val statusTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val resolvedTopPadding = maxOf(topClearance, statusTopDp) + 12.dp
    val resolvedBottomPadding = maxOf(bottomClearance, navBottomDp) + 28.dp

    val resolvedDisplayName = displayName.trim().ifBlank {
        AppStrings.get(if (isReadOnly) "role_user_badge" else "greeting_admin_label", currentLang)
    }

    val locale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }
    val dateTimeFormatter = remember(locale) { SimpleDateFormat("dd MMM yyyy • HH:mm", locale) }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("account_profile_screen"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = resolvedTopPadding,
                    bottom = resolvedBottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 24.dp,
                                    isDark = effectiveDark,
                                    accent = primaryAccent
                                )
                                .clickable(role = Role.Button) { onBack() }
                                .testTag("account_profile_back_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = AppStrings.get("personnel_detail_back_desc", currentLang),
                                tint = textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("account_profile_title", currentLang),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = AppStrings.get(
                                    if (isReadOnly) "role_user_title" else "role_admin_title",
                                    currentLang
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Hero Identity Card
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = LiquidGlassDefaults.CardShape,
                                isDark = effectiveDark
                            )
                            .testTag("account_profile_hero_card"),
                        shape = LiquidGlassDefaults.CardShape,
                        color = Color.Transparent,
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                AccountHeroIndigo,
                                                Color(0xFF7C3AED)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isReadOnly) Icons.Default.Person else Icons.Default.AdminPanelSettings,
                                    contentDescription = resolvedDisplayName,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Text(
                                text = resolvedDisplayName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("account_display_name_value")
                            )

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(roleAccent.copy(alpha = if (effectiveDark) 0.20f else 0.12f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .testTag("account_role_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = roleAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = AppStrings.get(
                                            if (isReadOnly) "role_user_badge" else "role_admin_badge",
                                            currentLang
                                        ),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = roleAccent
                                    )
                                }
                            }

                            if (!isReadOnly && isSuperAdmin) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF7C3AED).copy(alpha = if (effectiveDark) 0.22f else 0.12f))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .testTag("account_super_admin_badge")
                                ) {
                                    Text(
                                        text = AppStrings.get("super_admin_badge", currentLang),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (effectiveDark) Color(0xFFD8B4FE) else Color(0xFF7C3AED)
                                    )
                                }
                            }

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

                            HorizontalDivider(
                                color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = 0.08f)
                            )

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("account_identity_section", currentLang),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary
                                )

                                AccountInfoRow(
                                    icon = Icons.Default.Person,
                                    label = AppStrings.get("account_display_name_label", currentLang),
                                    value = resolvedDisplayName,
                                    accent = primaryAccent,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary
                                )

                                val resolvedEmail = signedInEmail?.takeIf { it.isNotBlank() }
                                    ?: if (!isReadOnly) AppStrings.get("access_role_local_guest_account", currentLang) else null
                                if (resolvedEmail != null) {
                                    AccountInfoRow(
                                        icon = Icons.Default.Email,
                                        label = AppStrings.get("account_email_label", currentLang),
                                        value = resolvedEmail,
                                        accent = primaryAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        valueTestTag = "account_email_value"
                                    )
                                }

                                if (workspaceKeyCode.isNotBlank()) {
                                    AccountInfoRow(
                                        icon = Icons.Default.Key,
                                        label = AppStrings.get("account_workspace_key_label", currentLang),
                                        value = workspaceKeyCode,
                                        accent = roleAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        valueTestTag = "account_workspace_key_value"
                                    )
                                }

                                AccountInfoRow(
                                    icon = Icons.Default.Shield,
                                    label = AppStrings.get("access_role_account_type_label", currentLang),
                                    value = AppStrings.get(
                                        if (isReadOnly) "role_user_title" else "role_admin_title",
                                        currentLang
                                    ),
                                    accent = roleAccent,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary
                                )

                                AccountInfoRow(
                                    icon = Icons.Default.VerifiedUser,
                                    label = AppStrings.get("access_role_permissions_label", currentLang),
                                    value = AppStrings.get(
                                        if (isReadOnly) "role_user_desc" else "role_admin_desc",
                                        currentLang
                                    ),
                                    accent = roleAccent,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    valueMaxLines = 3
                                )

                                if (!isReadOnly && onOpenWorkspaceManagement != null) {
                                    LiquidGlassActionButton(
                                        text = AppStrings.get("workspace_manage_btn", currentLang),
                                        onClick = onOpenWorkspaceManagement,
                                        isDark = effectiveDark,
                                        primaryAccent = EmeraldSuccess,
                                        icon = Icons.Default.Key,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("account_manage_workspace_btn")
                                    )
                                }

                                if (!isReadOnly && isSuperAdmin && onOpenSuperAdminConsole != null) {
                                    val buttonText = if (pendingAdminRequestsCount > 0) {
                                        "${AppStrings.get("super_admin_manage_btn", currentLang)} ($pendingAdminRequestsCount)"
                                    } else {
                                        AppStrings.get("super_admin_manage_btn", currentLang)
                                    }
                                    LiquidGlassActionButton(
                                        text = buttonText,
                                        onClick = onOpenSuperAdminConsole,
                                        isDark = effectiveDark,
                                        primaryAccent = Color(0xFF7C3AED),
                                        icon = Icons.Default.AdminPanelSettings,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("account_super_admin_console_btn")
                                    )
                                }
                            }
                        }
                    }
                }

                // Linked Personnel Profile Card
                if (selectedPersonnel != null || (isReadOnly && onChangeUserPersona != null)) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(
                                    shape = LiquidGlassDefaults.CardShape,
                                    isDark = effectiveDark
                                )
                                .testTag("account_linked_member_card"),
                            shape = LiquidGlassDefaults.CardShape,
                            color = Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("account_linked_member_section", currentLang),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary
                                )

                                if (selectedPersonnel != null) {
                                    val isEligible = selectedPersonnel.isReturnedToDuty &&
                                        effectiveDaysSinceDuty >= dutyThresholdDays
                                    val statusKey = when {
                                        selectedPersonnel.status == LeaveStatus.AT_HOME -> "badge_at_home"
                                        selectedPersonnel.status == LeaveStatus.RETURNING_TODAY -> "badge_returning_today"
                                        selectedPersonnel.status == LeaveStatus.OVERDUE -> "badge_overdue"
                                        selectedPersonnel.status == LeaveStatus.ON_DUTY && isEligible -> "badge_eligible"
                                        selectedPersonnel.status == LeaveStatus.ON_DUTY -> "badge_on_duty"
                                        else -> "badge_upcoming"
                                    }

                                    AccountInfoRow(
                                        icon = Icons.Default.Person,
                                        label = AppStrings.get("account_display_name_label", currentLang),
                                        value = selectedPersonnel.getLocalizedName(currentLang),
                                        accent = primaryAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary
                                    )
                                    AccountInfoRow(
                                        icon = Icons.Default.MilitaryTech,
                                        label = AppStrings.get("rank_label", currentLang),
                                        value = formatRank(selectedPersonnel.rank, currentLang),
                                        accent = primaryAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary
                                    )
                                    AccountInfoRow(
                                        icon = Icons.Default.Badge,
                                        label = AppStrings.get("reg_number_label", currentLang),
                                        value = selectedPersonnel.registrationNumber,
                                        accent = primaryAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary
                                    )
                                    if (selectedPersonnel.wilaya.isNotBlank()) {
                                        AccountInfoRow(
                                            icon = Icons.Default.LocationOn,
                                            label = AppStrings.get("wilaya_label", currentLang).trimEnd(':'),
                                            value = formatWilaya(selectedPersonnel.wilaya, currentLang, includeCode = true),
                                            accent = primaryAccent,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary
                                        )
                                    }
                                    AccountInfoRow(
                                        icon = Icons.Default.Schedule,
                                        label = AppStrings.get("personnel_leave_section_title", currentLang),
                                        value = AppStrings.get(statusKey, currentLang),
                                        accent = EmeraldSuccess,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary
                                    )
                                    AccountInfoRow(
                                        icon = Icons.Default.EventAvailable,
                                        label = AppStrings.get("days_since_duty_short", currentLang),
                                        value = "$effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                                        accent = primaryAccent,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary
                                    )
                                    AccountInfoRow(
                                        icon = Icons.Default.EventAvailable,
                                        label = AppStrings.get("personnel_leaves_count_label", currentLang),
                                        value = "$leaveRecordsCount",
                                        accent = primaryAccent,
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

                                if (isReadOnly && isPersonaLocked) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("account_persona_locked_badge"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = primaryAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = AppStrings.get("account_persona_locked_badge", currentLang),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isReadOnly && !isPersonaLocked && onChangeUserPersona != null) {
                        item {
                            LiquidGlassActionButton(
                                text = AppStrings.get("account_switch_persona_btn", currentLang),
                                onClick = onChangeUserPersona,
                                isDark = effectiveDark,
                                primaryAccent = roleAccent,
                                icon = Icons.Default.SwapHoriz,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("account_change_persona_btn")
                            )
                        }
                    }
                }

                // Cloud Sync & Security Summary Card
                item {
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
                        CloudSyncPhase.SYNCING -> primaryAccent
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

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = LiquidGlassDefaults.CardShape,
                                isDark = effectiveDark
                            )
                            .testTag("account_sync_security_card"),
                        shape = LiquidGlassDefaults.CardShape,
                        color = Color.Transparent,
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Text(
                                text = AppStrings.get("account_sync_section", currentLang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )

                            AccountInfoRow(
                                icon = syncIcon,
                                label = AppStrings.get("cloud_sync_title", currentLang),
                                value = syncLabel,
                                accent = syncTint,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )

                            if (!isReadOnly && cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                                val lastSyncFormatted = if (cloudSyncState.lastSyncTimeMillis > 0L) {
                                    dateTimeFormatter.format(Date(cloudSyncState.lastSyncTimeMillis))
                                } else {
                                    "—"
                                }
                                AccountInfoRow(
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
                                    AccountInfoRow(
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

                                LiquidGlassActionButton(
                                    text = AppStrings.get("account_sync_now_btn", currentLang),
                                    onClick = onTriggerSync,
                                    isDark = effectiveDark,
                                    primaryAccent = primaryAccent,
                                    icon = Icons.Default.Refresh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("account_sync_now_btn")
                                )
                            }

                            HorizontalDivider(
                                color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = 0.08f)
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Fingerprint,
                                label = AppStrings.get("account_security_biometric", currentLang),
                                value = AppStrings.get(
                                    if (isBiometricEnabled) "account_status_enabled" else "account_status_disabled",
                                    currentLang
                                ),
                                accent = if (isBiometricEnabled) EmeraldSuccess else textSecondary,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )

                            val screenshotProtected = isNoScreenshotEnabled
                            AccountInfoRow(
                                icon = Icons.Default.ScreenshotMonitor,
                                label = AppStrings.get("account_security_screenshot", currentLang),
                                value = AppStrings.get(
                                    if (screenshotProtected) "account_status_enabled" else "account_status_disabled",
                                    currentLang
                                ),
                                accent = if (screenshotProtected) EmeraldSuccess else textSecondary,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )

                            AccountInfoRow(
                                icon = Icons.Default.EventAvailable,
                                label = AppStrings.get("eligibility_target_short", currentLang),
                                value = "$dutyThresholdDays ${AppStrings.get("days", currentLang)}",
                                accent = primaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )

                            if (!isReadOnly && lastDriveBackupTime > 0L) {
                                AccountInfoRow(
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
                }

                // Bottom Leave Workspace / Switch Role / Sign Out Actions
                if (isReadOnly && onLeaveWorkspace != null) {
                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        LiquidGlassActionButton(
                            text = AppStrings.get("account_leave_workspace_btn", currentLang),
                            onClick = onLeaveWorkspace,
                            isDark = effectiveDark,
                            primaryAccent = AmberWarning,
                            icon = Icons.Default.LinkOff,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("account_leave_workspace_btn")
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(2.dp))
                    LiquidGlassActionButton(
                        text = AppStrings.get("account_switch_role_btn", currentLang),
                        onClick = onSwitchRole,
                        isDark = effectiveDark,
                        primaryAccent = RedDanger,
                        icon = Icons.AutoMirrored.Filled.Logout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("account_switch_role_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    valueMaxLines: Int = 1,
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
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = valueMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
            )
        }
    }
}
