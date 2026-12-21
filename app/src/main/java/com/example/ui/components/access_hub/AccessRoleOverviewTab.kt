package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.UserAccessLogEntry
import com.example.cloud.WorkspaceActivationConfig
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
internal fun AccessRoleOverviewTab(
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
    val preset = LocalThemePreset.current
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
        when {
            isReadOnly -> "role_user_title"
            isSuperAdmin -> "super_admin_badge"
            else -> "role_admin_title"
        },
        currentLang
    )
    val locale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }
    val dateTimeFormatter = remember(locale) { SimpleDateFormat("MMM dd, yyyy", locale) }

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
    val syncShortBadge = when (cloudSyncState.phase) {
        CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_badge_synced", currentLang)
        CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_badge_syncing", currentLang)
        CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_badge_offline", currentLang)
        CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_badge_error", currentLang)
        CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_badge_guest", currentLang)
        CloudSyncPhase.IDLE -> AppStrings.get("cloud_sync_title", currentLang)
    }
    val syncLabel = when (cloudSyncState.phase) {
        CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_synced", currentLang)
        CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_syncing", currentLang)
        CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_offline", currentLang)
        CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_error", currentLang)
        CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_guest", currentLang)
        CloudSyncPhase.IDLE -> AppStrings.get("cloud_sync_title", currentLang)
    }
    val syncSubtext = if (!isReadOnly && cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST && cloudSyncState.lastSyncTimeMillis > 0L) {
        dateTimeFormatter.format(Date(cloudSyncState.lastSyncTimeMillis))
    } else {
        null
    }

    val bannerBrush = remember(effectiveDark, roleAccent, accentCyan, preset?.id) {
        val start = if (preset != null) roleAccent else Color(0xFF8B7FF7)
        val end = if (preset != null) accentCyan else Color(0xFFA095FA)
        Brush.horizontalGradient(
            listOf(
                start.copy(alpha = if (effectiveDark) 0.85f else 0.94f),
                end.copy(alpha = if (effectiveDark) 0.78f else 0.90f)
            )
        )
    }
    val sheetBg = if (effectiveDark) {
        (preset?.surfacePrimary ?: Color(0xFF121C2D))
    } else {
        Color.White
    }
    val sheetBorder = if (effectiveDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEAECEF)
    val rowSurfaceBg = if (effectiveDark) Color.White.copy(alpha = 0.04f) else Color.White
    val rowBorderColor = if (effectiveDark) Color.White.copy(alpha = 0.09f) else Color(0xFFE6E8EC)
    val headerTextColor = contrastOnAccent(if (preset != null) roleAccent else Color(0xFF8B7FF7))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(overviewScroll)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, sheetBorder, RoundedCornerShape(26.dp))
                .background(sheetBg)
                .testTag("access_role_account_card")
        ) {
            // Top Colored Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(bannerBrush)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = AppStrings.get("access_role_tab_overview", currentLang),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if ((!isReadOnly || !isUserPersonaLocked) && onChangeUserPersona != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onChangeUserPersona()
                                    }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = if (effectiveDark) 0.92f else 0.96f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = AppStrings.get(
                                                if (!isReadOnly) "admin_link_persona_btn" else "account_switch_persona_btn",
                                                currentLang
                                            ),
                                            tint = SlateTextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!isReadOnly && cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTriggerCloudSync()
                                    }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = if (effectiveDark) 0.92f else 0.96f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = AppStrings.get("account_sync_now_btn", currentLang),
                                            tint = SlateTextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwitchRole()
                                }
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = if (effectiveDark) 0.92f else 0.96f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = AppStrings.get("logout_btn", currentLang),
                                        tint = RedDanger,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Overlapping Curved White/Dark Sheet
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = sheetBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Side-by-Side Rounded-Square Photo & Identity
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_profile_hero_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GoogleAccountAvatar(
                            photoUrl = accountPhotoUrl,
                            contentDescription = resolvedDisplayName,
                            shape = RoundedCornerShape(18.dp),
                            fallbackIcon = when {
                                isReadOnly -> Icons.Default.Person
                                isSuperAdmin -> Icons.Default.Security
                                else -> Icons.Default.AdminPanelSettings
                            },
                            fallbackIconTint = Color.White,
                            fallbackIconSize = 32.dp,
                            backgroundBrush = Brush.linearGradient(
                                listOf(
                                    roleAccent,
                                    if (isReadOnly) accentCyan else PurpleAccent
                                )
                            ),
                            modifier = Modifier.size(74.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = accountIdentityDisplay,
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("account_display_name_value")
                            )

                            if (!resolvedEmailDisplay.isNullOrBlank()) {
                                Text(
                                    text = resolvedEmailDisplay,
                                    fontSize = 13.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("account_email_value")
                                )
                            } else if (selectedUserPersonnel != null && selectedUserPersonnel.registrationNumber.isNotBlank()) {
                                Text(
                                    text = "#${selectedUserPersonnel.registrationNumber}",
                                    fontSize = 13.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Single elevated Account Type badge (purple for Super Admin)
                            val badgeAccent = when {
                                isSuperAdmin -> PurpleAccent
                                isReadOnly -> EmeraldSuccess
                                else -> roleAccent
                            }
                            val badgeTextColor = when {
                                isSuperAdmin && effectiveDark -> Color(0xFFE9D5FF)
                                isSuperAdmin -> PurpleAccent
                                isReadOnly && effectiveDark -> Color(0xFF6EE7B7)
                                isReadOnly -> EmeraldSuccess
                                effectiveDark -> Color(0xFF93C5FD)
                                else -> roleAccent
                            }
                            Surface(
                                shape = CircleShape,
                                color = badgeAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                border = BorderStroke(
                                    0.8.dp,
                                    badgeAccent.copy(alpha = if (effectiveDark) 0.42f else 0.28f)
                                ),
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .testTag(if (isSuperAdmin) "account_super_admin_badge" else "account_role_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isSuperAdmin -> Icons.Default.Shield
                                            isReadOnly -> Icons.Default.Person
                                            else -> Icons.Default.VerifiedUser
                                        },
                                        contentDescription = null,
                                        tint = badgeTextColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = accountTypeTitle,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.15.sp,
                                        color = badgeTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("access_role_account_type_text")
                                    )
                                }
                            }
                        }
                    }

                    // 2. Clean Editorial Summary ("About" style)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = AppStrings.get("account_identity_section", currentLang),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        if (isReadOnly) {
                            Text(
                                text = AppStrings.get("role_readonly_notice", currentLang),
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = textSecondary,
                                modifier = Modifier.testTag("account_readonly_banner")
                            )
                        } else {
                            val workspaceLine = workspaceConfig?.workspaceTitle
                                ?.takeIf { it.isNotBlank() }
                                ?: AppStrings.get("cloud_sync_synced", currentLang)
                            Text(
                                text = workspaceLine,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = textSecondary
                            )
                        }
                    }

                    // 4. Clean Pastel-Icon Activity Rows ("Upcoming activities" style)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = AppStrings.get("account_sync_section", currentLang),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        // Row 1: Cloud Sync Status
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = rowSurfaceBg,
                            border = BorderStroke(1.dp, rowBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_sync_security_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(syncTint.copy(alpha = if (effectiveDark) 0.20f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = syncIcon,
                                        contentDescription = null,
                                        tint = syncTint,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = syncShortBadge,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!syncSubtext.isNullOrBlank()) {
                                            Text(
                                                text = syncSubtext,
                                                fontSize = 11.5.sp,
                                                color = textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Text(
                                        text = syncLabel,
                                        fontSize = 12.5.sp,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!isReadOnly && cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTriggerCloudSync()
                                            }
                                            .testTag("account_sync_now_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = AppStrings.get("account_sync_now_btn", currentLang),
                                            tint = textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Row 2: Compact Luxury Linked Personnel Strip
                        val canChangeLinkedPersona = (!isReadOnly || !isUserPersonaLocked) && onChangeUserPersona != null
                        if (selectedUserPersonnel != null || canChangeLinkedPersona) {
                            val isEligible = selectedUserPersonnel != null &&
                                selectedUserPersonnel.isReturnedToDuty &&
                                effectiveDaysSinceDuty >= dutyThresholdDays
                            val statusKey = when {
                                selectedUserPersonnel == null -> null
                                selectedUserPersonnel.status == LeaveStatus.AT_HOME -> "badge_at_home"
                                selectedUserPersonnel.status == LeaveStatus.RETURNING_TODAY -> "badge_returning_today"
                                selectedUserPersonnel.status == LeaveStatus.OVERDUE -> "badge_overdue"
                                selectedUserPersonnel.status == LeaveStatus.ON_DUTY && isEligible -> "badge_eligible"
                                selectedUserPersonnel.status == LeaveStatus.ON_DUTY -> "badge_on_duty"
                                else -> "badge_upcoming"
                            }
                            val statusAccent = when {
                                selectedUserPersonnel == null -> accentCyan
                                selectedUserPersonnel.status == LeaveStatus.OVERDUE -> RedDanger
                                selectedUserPersonnel.status == LeaveStatus.RETURNING_TODAY -> AmberWarning
                                selectedUserPersonnel.status == LeaveStatus.ON_DUTY && isEligible ->
                                    if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                                else -> roleAccent
                            }
                            val cardBgBrush = Brush.horizontalGradient(
                                listOf(
                                    statusAccent.copy(alpha = if (effectiveDark) 0.14f else 0.07f),
                                    if (effectiveDark) Color.White.copy(alpha = 0.035f) else Color.White
                                )
                            )
                            val cardBorderColor = statusAccent.copy(
                                alpha = if (effectiveDark) 0.34f else 0.24f
                            )
                            val chipBg = if (effectiveDark) {
                                Color.White.copy(alpha = 0.08f)
                            } else {
                                Color(0xFFF4F6FA)
                            }
                            val chipBorder = if (effectiveDark) {
                                Color.White.copy(alpha = 0.12f)
                            } else {
                                Color(0xFFE2E8F0)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBgBrush)
                                    .border(1.dp, cardBorderColor, RoundedCornerShape(16.dp))
                                    .then(
                                        if (canChangeLinkedPersona) {
                                            Modifier.clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onChangeUserPersona?.invoke()
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("account_linked_member_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Subtle vertical luxury accent bar
                                    Box(
                                        modifier = Modifier
                                            .size(width = 3.dp, height = 28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        statusAccent,
                                                        statusAccent.copy(alpha = 0.35f)
                                                    )
                                                )
                                            )
                                    )

                                    // Compact squircle monogram / link badge
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        statusAccent.copy(alpha = if (effectiveDark) 0.32f else 0.20f),
                                                        statusAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                                                    )
                                                )
                                            )
                                            .border(
                                                0.8.dp,
                                                statusAccent.copy(alpha = if (effectiveDark) 0.45f else 0.30f),
                                                RoundedCornerShape(11.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selectedUserPersonnel != null) {
                                            val initials = remember(selectedUserPersonnel.fullName, selectedUserPersonnel.fullNameLatin, currentLang) {
                                                val parts = selectedUserPersonnel.getLocalizedName(currentLang)
                                                    .trim()
                                                    .split(Regex("\\s+"))
                                                    .filter { it.isNotBlank() }
                                                when {
                                                    parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                                                    parts.size == 1 -> parts.first().take(2).uppercase()
                                                    else -> "?"
                                                }
                                            }
                                            Text(
                                                text = initials,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.4.sp,
                                                color = if (effectiveDark) Color.White else statusAccent
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.PersonAddAlt1,
                                                contentDescription = null,
                                                tint = statusAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    // Compact two-row identity & telemetry
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (selectedUserPersonnel != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = selectedUserPersonnel.getLocalizedName(currentLang),
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = (-0.1).sp,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (statusKey != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = statusAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                                        border = BorderStroke(
                                                            0.5.dp,
                                                            statusAccent.copy(alpha = if (effectiveDark) 0.40f else 0.26f)
                                                        )
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(statusAccent)
                                                            )
                                                            Text(
                                                                text = AppStrings.get(statusKey, currentLang),
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (effectiveDark) Color.White.copy(alpha = 0.92f) else statusAccent,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                val rankAndWilaya = buildString {
                                                    append(formatRank(selectedUserPersonnel.rank, currentLang))
                                                    if (selectedUserPersonnel.wilaya.isNotBlank()) {
                                                        append(" • ")
                                                        append(formatWilaya(selectedUserPersonnel.wilaya, currentLang, includeCode = false))
                                                    }
                                                }
                                                Text(
                                                    text = rankAndWilaya,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )

                                                // Compact Days chip
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = chipBg,
                                                    border = BorderStroke(0.5.dp, chipBorder)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Schedule,
                                                            contentDescription = null,
                                                            tint = statusAccent,
                                                            modifier = Modifier.size(9.5.dp)
                                                        )
                                                        Text(
                                                            text = "$effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = textPrimary,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }

                                                // Compact Leaves count chip
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = chipBg,
                                                    border = BorderStroke(0.5.dp, chipBorder)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.EventNote,
                                                            contentDescription = null,
                                                            tint = textSecondary,
                                                            modifier = Modifier.size(9.5.dp)
                                                        )
                                                        Text(
                                                            text = "$leaveRecordsCount",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = textPrimary,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = AppStrings.get(
                                                    if (!isReadOnly) "admin_link_persona_btn" else "user_select_persona_title",
                                                    currentLang
                                                ),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = AppStrings.get(
                                                    if (!isReadOnly) "admin_link_persona_none" else "user_select_persona_none",
                                                    currentLang
                                                ),
                                                fontSize = 11.sp,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Compact trailing action button (48.dp touch target)
                                    if (isReadOnly && isUserPersonaLocked) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("account_persona_locked_badge"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = AppStrings.get("account_persona_locked_badge", currentLang),
                                                tint = textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else if (canChangeLinkedPersona) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onChangeUserPersona?.invoke()
                                                }
                                                .testTag("account_change_persona_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = statusAccent.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                                                border = BorderStroke(
                                                    0.6.dp,
                                                    statusAccent.copy(alpha = if (effectiveDark) 0.36f else 0.24f)
                                                ),
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (!isReadOnly && selectedUserPersonnel == null) {
                                                            Icons.Default.PersonAddAlt1
                                                        } else {
                                                            Icons.Default.SwapHoriz
                                                        },
                                                        contentDescription = AppStrings.get(
                                                            if (!isReadOnly) "admin_link_persona_btn" else "account_switch_persona_btn",
                                                            currentLang
                                                        ),
                                                        tint = if (effectiveDark) Color.White else statusAccent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Row 3: Log Out Action Card
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchRole()
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = rowSurfaceBg,
                            border = BorderStroke(1.dp, RedDanger.copy(alpha = if (effectiveDark) 0.30f else 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .testTag("access_role_logout_btn")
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
                                        .clip(CircleShape)
                                        .background(RedDanger.copy(alpha = if (effectiveDark) 0.20f else 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = RedDanger,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Text(
                                    text = AppStrings.get("logout_btn", currentLang),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RedDanger,
                                    modifier = Modifier.weight(1f)
                                )

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = RedDanger.copy(alpha = 0.75f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(bottomScrollSpacer))
    }
}
