package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PermanenceDayEvaluation
import com.example.data.PermanenceMonthSummary
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun PermanenceDayEditDialog(
    dayEval: PermanenceDayEvaluation,
    summary: PermanenceMonthSummary,
    todayStart: Long,
    allPersonnel: List<Personnel>,
    allLeaves: List<com.example.data.LeaveRecord>,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onAssignPersonnel: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEEE dd MMMM yyyy", locale)
    }
    val isLocked = dayEval.assignment?.isLocked == true

    // Determine target date millis to check leave & close-shift proximity
    val groupDayEvals = remember(dayEval, summary.dayEvaluations) {
        if (dayEval.isWeekendDay && dayEval.weekendGroupId.isNotBlank()) {
            summary.dayEvaluations.filter { it.weekendGroupId == dayEval.weekendGroupId }
        } else listOf(dayEval)
    }
    val isDayArchived = isPermanenceDayArchived(dayEval, todayStart) ||
        groupDayEvals.any { isPermanenceDayArchived(it, todayStart) }
    val isGroupLocked = isLocked || groupDayEvals.any { it.assignment?.isLocked == true }
    val isEditForbidden = isGroupLocked || isDayArchived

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
                    .widthIn(max = 460.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("permanence_day_sheet_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = dateFmt.format(Date(dayEval.dateMillis)),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryAccent
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    if (dayEval.hasLeaveConflict) {
                        val calmRed = calmSoftRedAccent(effectiveDark)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = calmRed.copy(alpha = if (effectiveDark) 0.10f else 0.05f),
                            border = BorderStroke(1.25.dp, calmRed.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_conflict_alert")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                    tint = calmRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${dayEval.assignedPersonnel?.getLocalizedName(currentLang) ?: ""} • ${AppStrings.get("permanence_conflict_day_badge", currentLang)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = calmRed
                                    )
                                    dayEval.conflictingLeave?.let { leave ->
                                        Text(
                                            text = "${formatLeaveType(leave.leaveType, currentLang)} • ${leave.formattedStartDate} → ${leave.formattedReturnDate}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (dayEval.isWeekendDay) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("permanence_weekend_unit_note", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get("permanence_weekend_strict_order_note", currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AmberWarning
                                )
                            }
                        }
                    }

                    if (dayEval.assignment != null && !isDayArchived) {
                        OutlinedButton(
                            onClick = onToggleLock,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_day_lock_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isGroupLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get(
                                    if (isGroupLocked) "permanence_unlock_toggle" else "permanence_lock_toggle",
                                    currentLang
                                ),
                                color = textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isDayArchived) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_archived_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_archived_chip", currentLang),
                                    tint = AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("permanence_archived_readonly", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    } else if (isGroupLocked) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_locked_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_locked_label", currentLang),
                                    tint = primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("permanence_day_locked_notice", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_pick_replacement", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summary.rosterStats.forEach { stat ->
                            val pid = stat.personnel.id
                            val personObj = allPersonnel.firstOrNull { it.id == pid } ?: stat.personnel
                            val onLeaveDuringUnit = groupDayEvals.any { d ->
                                PermanenceScheduler.isOnLeaveOnDay(personObj, d.dateMillis, allLeaves)
                            }
                            val closeToAnotherShift = summary.dayEvaluations.any { other ->
                                other.assignedPersonnel?.id == pid &&
                                    groupDayEvals.none { it.dayOfMonth == other.dayOfMonth } &&
                                    groupDayEvals.minOf { abs(it.dayOfMonth - other.dayOfMonth) } <= 2
                            }
                            val isSelectedNow = dayEval.assignedPersonnel?.id == pid
                            val rowEnabled = !isEditForbidden && !onLeaveDuringUnit

                            val calmRed = calmSoftRedAccent(effectiveDark)

                            Surface(
                                onClick = { if (rowEnabled) onAssignPersonnel(pid) },
                                enabled = rowEnabled,
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isSelectedNow -> primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.13f)
                                    onLeaveDuringUnit -> calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.03f)
                                    isEditForbidden -> (if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)).copy(alpha = 0.55f)
                                    else -> if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)
                                },
                                border = BorderStroke(
                                    if (onLeaveDuringUnit) 1.15.dp else 1.dp,
                                    when {
                                        isSelectedNow -> primaryAccent
                                        onLeaveDuringUnit -> calmRed.copy(alpha = 0.50f)
                                        closeToAnotherShift -> AmberWarning.copy(alpha = 0.55f)
                                        else -> textSecondary.copy(alpha = 0.22f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("permanence_replacement_item_${pid}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stat.personnel.getLocalizedName(currentLang),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (onLeaveDuringUnit) textSecondary else textPrimary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = formatRank(stat.personnel.rank, currentLang),
                                                fontSize = 11.sp,
                                                color = primaryAccent
                                            )
                                            if (onLeaveDuringUnit) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_on_leave_short", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = calmRed
                                                )
                                            } else if (closeToAnotherShift) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_close_proximity_warn", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AmberWarning
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "${stat.totalDaysCount} ${AppStrings.get("permanence_days_unit", currentLang)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelectedNow) primaryAccent else textSecondary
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

