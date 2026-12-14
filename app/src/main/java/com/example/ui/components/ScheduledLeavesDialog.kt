package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.isShortLeaveType
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow

private data class ScheduledLeaveEntry(
    val personnel: Personnel,
    val leave: LeaveRecord,
    val startsInDays: Long,
    val hasPermanenceOverlap: Boolean
)

@Composable
fun ScheduledLeavesDialog(
    allPersonnel: List<Personnel>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>>,
    permanenceAssignments: List<PermanenceAssignment> = emptyList(),
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isReadOnly: Boolean,
    isNoScreenshotEnabled: Boolean,
    onSelectPerson: (Long) -> Unit,
    onScheduleNewFutureLeave: () -> Unit,
    onConfirmScheduledLeave: (LeaveRecord) -> Unit = {},
    onDeleteScheduledLeave: (LeaveRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val todayStart = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }

    val entries = remember(allPersonnel, upcomingScheduledLeavesMap, permanenceAssignments, todayStart) {
        val byId = allPersonnel.associateBy { it.id }
        val permByPerson = permanenceAssignments.groupBy { it.personnelId }
        buildList {
            upcomingScheduledLeavesMap.forEach { (pid, leaves) ->
                val person = byId[pid] ?: return@forEach
                val personPerm = permByPerson[pid].orEmpty()
                leaves.forEach { leave ->
                    val lStart = Personnel.toStartOfDay(leave.startDateMillis)
                    val lReturn = maxOf(lStart, Personnel.toStartOfDay(leave.returnDateMillis))
                    val daysAway = Personnel.signedDaysBetween(todayStart, lStart).coerceAtLeast(1L)
                    val overlapsPermanence = personPerm.any { slot ->
                        val slotDay = Personnel.toStartOfDay(slot.dateMillis)
                        if (lStart == lReturn) slotDay == lStart else slotDay in lStart until lReturn
                    }
                    add(
                        ScheduledLeaveEntry(
                            personnel = person,
                            leave = leave,
                            startsInDays = daysAway,
                            hasPermanenceOverlap = overlapsPermanence
                        )
                    )
                }
            }
        }.sortedWith(
            compareBy<ScheduledLeaveEntry> { it.leave.startDateMillis }
                .thenBy { it.personnel.fullName }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .widthIn(max = 480.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
                    .testTag("scheduled_leaves_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(PurpleAccent.copy(alpha = if (effectiveDark) 0.22f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = PurpleAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = AppStrings.get("upcoming_scheduled_leaves_title", currentLang),
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entries.size}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PurpleAccent
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("scheduled_leaves_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    if (isReadOnly) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scheduled_leaves_readonly_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    if (entries.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, textSecondary.copy(alpha = 0.20f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scheduled_leaves_empty_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = PurpleAccent.copy(alpha = 0.7f),
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = AppStrings.get("scheduled_leaves_empty", currentLang),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get("scheduled_leaves_empty_desc", currentLang),
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .testTag("scheduled_leaves_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = entries,
                                key = { "${it.personnel.id}_${it.leave.id}_${it.leave.startDateMillis}" }
                            ) { entry ->
                                val isShort = isShortLeaveType(entry.leave.leaveType)
                                val calmSoftRed = if (effectiveDark) Color(0xFFD2707D) else Color(0xFFB94D5C)
                                val borderAccent = when {
                                    entry.hasPermanenceOverlap -> calmSoftRed.copy(alpha = 0.78f)
                                    isShort -> EmeraldSuccess.copy(alpha = 0.45f)
                                    else -> PurpleAccent.copy(alpha = 0.45f)
                                }
                                Surface(
                                    onClick = { onSelectPerson(entry.personnel.id) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC),
                                    border = BorderStroke(if (entry.hasPermanenceOverlap) 1.25.dp else 1.dp, borderAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 64.dp)
                                        .testTag("scheduled_leave_item_${entry.leave.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = entry.personnel.getLocalizedName(currentLang),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = PurpleAccent.copy(alpha = if (effectiveDark) 0.24f else 0.13f)
                                                ) {
                                                    Text(
                                                        text = "${AppStrings.get("future_leave_starts_in_days", currentLang)} ${entry.startsInDays} ${AppStrings.get("permanence_days_unit", currentLang)}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = PurpleAccent,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "${formatRank(entry.personnel.rank, currentLang)} • ${formatLeaveType(entry.leave.leaveType, currentLang)}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Text(
                                                text = "${entry.leave.formattedStartDate} → ${entry.leave.formattedReturnDate} (${entry.leave.durationDays} ${AppStrings.get("permanence_days_unit", currentLang)})",
                                                fontSize = 11.5.sp,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            if (entry.hasPermanenceOverlap) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Warning,
                                                        contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                                        tint = calmSoftRed,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = calmSoftRed
                                                    )
                                                }
                                            }
                                        }

                                        if (!isReadOnly) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    onClick = { onConfirmScheduledLeave(entry.leave) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("scheduled_leave_confirm_${entry.leave.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = null,
                                                            tint = EmeraldSuccess,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = AppStrings.get("confirm_scheduled_leave_start_btn", currentLang),
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = EmeraldSuccess,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    onClick = { onDeleteScheduledLeave(entry.leave) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = calmSoftRed.copy(alpha = if (effectiveDark) 0.12f else 0.08f),
                                                    border = BorderStroke(1.dp, calmSoftRed.copy(alpha = 0.42f)),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("scheduled_leave_delete_${entry.leave.id}")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = AppStrings.get("scheduled_leaves_cancel_btn", currentLang),
                                                            tint = calmSoftRed,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!isReadOnly) {
                        Button(
                            onClick = onScheduleNewFutureLeave,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("scheduled_leaves_add_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("schedule_future_leave_btn", currentLang),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
