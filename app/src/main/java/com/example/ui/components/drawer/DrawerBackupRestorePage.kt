package com.example.ui.components

import com.example.ui.theme.AppThemePreset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
internal fun SettingsBackupRestorePage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    activeThemePreset: AppThemePreset?,
    accentCyan: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    haptic: HapticFeedback,
    sdf: SimpleDateFormat,
    isReadOnly: Boolean,
    signedInUserEmail: String?,
    cloudSyncState: CloudSyncStatusSnapshot,
    isDriveSyncEnabled: Boolean,
    lastDriveBackupTime: Long,
    onTriggerCloudSync: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onOpenBackup: () -> Unit,
    onToggleDriveSync: (Boolean) -> Unit,
    onBackupToDrive: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onOpenRoomDatabase: () -> Unit,
    onResetSampleData: () -> Unit,
    onBack: () -> Unit
) {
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
        onBack = onBack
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
