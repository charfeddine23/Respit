package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.formatWilaya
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


@Composable
internal fun RoomPersonnelRowCard(
    personnel: Personnel,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    isReadOnly: Boolean = false,
    onDelete: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val statusColor = Color(personnel.status.hexColor)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(18.dp),
                elevation = 3.dp,
                borderAlpha = 0.85f,
                isDark = effectiveDark,
                cornerRadius = 18.dp
            )
            .testTag("room_personnel_item_${personnel.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 22.dp,
                        isDark = effectiveDark,
                        accent = statusColor,
                        secondaryAccent = statusColor,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = personnel.getLocalizedName(currentLang),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier.liquidGlassPanel(
                            shape = RoundedCornerShape(8.dp),
                            cornerRadius = 8.dp,
                            isDark = effectiveDark,
                            accent = statusColor,
                            secondaryAccent = statusColor,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                    ) {
                        Text(
                            text = personnel.status.getCompactBadgeLabel(currentLang),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${formatRank(personnel.rank, currentLang)} • ${personnel.registrationNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ID: #${personnel.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VibrantCyan,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${formatLeaveType(personnel.leaveType, currentLang)} (${personnel.totalLeaveDays} ${AppStrings.get("days", currentLang)}) • ${AppStrings.get("room_return_prefix", currentLang)} ${personnel.formattedReturnDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary,
                    fontSize = 11.sp
                )
            }

            if (!isReadOnly) {
                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPanel(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            isDark = effectiveDark,
                            accent = RedDanger,
                            secondaryAccent = RedDanger,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = RedDanger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RoomLeaveRecordRowCard(
    leave: LeaveRecord,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    isReadOnly: Boolean = false,
    onDelete: () -> Unit = {}
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val leaveAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(18.dp),
                elevation = 3.dp,
                borderAlpha = 0.85f,
                isDark = effectiveDark,
                cornerRadius = 18.dp
            )
            .testTag("room_leave_item_${leave.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 22.dp,
                        isDark = effectiveDark,
                        accent = leaveAccent,
                        secondaryAccent = RoyalBlueAccent,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FlightTakeoff,
                    contentDescription = null,
                    tint = leaveAccent,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = Personnel.resolveLocalizedName(leave.personnelName, leave.personnelNameLatin, currentLang),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier.liquidGlassPanel(
                            shape = RoundedCornerShape(8.dp),
                            cornerRadius = 8.dp,
                            isDark = effectiveDark,
                            accent = leaveAccent,
                            secondaryAccent = leaveAccent,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                    ) {
                        Text(
                            text = formatLeaveType(leave.leaveType, currentLang),
                            style = MaterialTheme.typography.labelSmall,
                            color = leaveAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${formatRank(leave.rank, currentLang)} • ${leave.registrationNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${leave.formattedStartDate} ➔ ${leave.formattedReturnDate} (${leave.durationDays} ${AppStrings.get("days", currentLang)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary,
                        fontSize = 11.sp
                    )
                }

                if (leave.destinationWilaya.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${AppStrings.get("room_destination_prefix", currentLang)} ${formatWilaya(leave.destinationWilaya, currentLang, includeCode = false)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VibrantCyan,
                        fontSize = 11.sp
                    )
                }
            }

            if (!isReadOnly) {
                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPanel(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            isDark = effectiveDark,
                            accent = RedDanger,
                            secondaryAccent = RedDanger,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                        .testTag("room_delete_leave_btn_${leave.id}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = RedDanger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.liquidGlassPanel(
                        shape = RoundedCornerShape(10.dp),
                        cornerRadius = 10.dp,
                        isDark = effectiveDark,
                        accent = EmeraldSuccess,
                        secondaryAccent = EmeraldSuccess,
                        isSelected = true,
                        softTintWhenSelected = true
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = AppStrings.get("room_immutable_badge", currentLang),
                        tint = EmeraldSuccess,
                        modifier = Modifier.padding(8.dp).size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun RoomDiagnosticsCard(
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    personnelCount: Int,
    leavesCount: Int,
    cloudSyncState: CloudSyncStatusSnapshot
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val accent = preset?.primary ?: MaterialTheme.colorScheme.primary
    val recUnit = AppStrings.get("room_diag_records_unit", currentLang)
    val (cloudStatusValue, cloudStatusColor) = when (cloudSyncState.phase) {
        CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_synced", currentLang) to EmeraldSuccess
        CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_syncing", currentLang) to accent
        CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_offline", currentLang) to Color(0xFFF59E0B)
        CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_error", currentLang) to RedDanger
        CloudSyncPhase.IDLE -> AppStrings.get("cloud_sync_title", currentLang) to accent
        CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("room_diag_local_only", currentLang) to accent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                borderAlpha = 0.88f,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
            .testTag("room_diagnostics_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(10.dp),
                            cornerRadius = 10.dp,
                            isDark = effectiveDark,
                            accent = accent,
                            secondaryAccent = VibrantCyan,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = AppStrings.get("room_diag_title", currentLang),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = textPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            DiagnosticRow(AppStrings.get("room_diag_db_file", currentLang), "personnel_leaves_db", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_version", currentLang), "11 (WAL Mode)", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_orm", currentLang), "AndroidX Room 2.7.0 (KSP)", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_concurrency", currentLang), "Coroutines & Flow (IO)", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_pattern", currentLang), "Repository Pattern", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_tables", currentLang), "personnel, leave_records, permanence_assignments", textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_personnel_rows", currentLang), "$personnelCount $recUnit", EmeraldSuccess, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_leaves_rows", currentLang), "$leavesCount $recUnit", accent, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_sandbox", currentLang), AppStrings.get("room_diag_sandbox_val", currentLang), textPrimary, textSecondary)
            DiagnosticRow(AppStrings.get("room_diag_cloud", currentLang), cloudStatusValue, cloudStatusColor, textSecondary)
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
internal fun EmptyDatabaseState(
    isDarkMode: Boolean,
    title: String,
    description: String
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
            .padding(vertical = 32.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 32.dp,
                        isDark = effectiveDark,
                        accent = VibrantCyan,
                        secondaryAccent = RoyalBlueAccent,
                        isSelected = true,
                        softTintWhenSelected = true
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = null,
                    tint = VibrantCyan,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
