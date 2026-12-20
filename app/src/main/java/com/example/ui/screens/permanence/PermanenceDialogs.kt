package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

@Composable
internal fun PermanenceSwapWeekdaysDialog(
    summary: PermanenceMonthSummary,
    todayStart: Long,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onConfirmSwap: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Strictly unlocked, non-archived regular weekdays (Sun-Wed) ONLY — NEVER weekends, locked, or archived days!
    val swappableDays = remember(summary.dayEvaluations, todayStart) {
        summary.dayEvaluations.filter {
            !it.isWeekendDay &&
                it.assignedPersonnel != null &&
                it.assignment?.isLocked != true &&
                !isPermanenceDayArchived(it, todayStart)
        }
    }
    var dayA by remember(swappableDays) { mutableIntStateOf(swappableDays.firstOrNull()?.dayOfMonth ?: -1) }
    var dayB by remember(swappableDays) {
        val firstPid = swappableDays.firstOrNull()?.assignedPersonnel?.id
        mutableIntStateOf(
            swappableDays.firstOrNull { it.assignedPersonnel?.id != firstPid }?.dayOfMonth
                ?: swappableDays.getOrNull(1)?.dayOfMonth
                ?: -1
        )
    }
    var pickingForSlot by remember { mutableIntStateOf(0) } // 0 = Slot A, 1 = Slot B

    val dayFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEE dd", locale)
    }

    val evalA = swappableDays.firstOrNull { it.dayOfMonth == dayA }
    val evalB = swappableDays.firstOrNull { it.dayOfMonth == dayB }
    val canConfirm = evalA != null && evalB != null &&
        dayA != dayB &&
        evalA.assignedPersonnel?.id != evalB.assignedPersonnel?.id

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
                    .testTag("permanence_swap_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AppStrings.get("permanence_swap_dialog_title", currentLang),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )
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

                    Text(
                        text = AppStrings.get("permanence_swap_dialog_desc", currentLang),
                        fontSize = 12.sp,
                        color = textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwapSlotChip(
                            title = AppStrings.get("permanence_swap_day_a", currentLang),
                            dayLabel = evalA?.let { "${dayFmt.format(Date(it.dateMillis))} • ${it.assignedPersonnel?.getLocalizedName(currentLang)}" } ?: "-",
                            isActiveSlot = pickingForSlot == 0,
                            effectiveDark = effectiveDark,
                            primaryAccent = primaryAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { pickingForSlot = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        SwapSlotChip(
                            title = AppStrings.get("permanence_swap_day_b", currentLang),
                            dayLabel = evalB?.let { "${dayFmt.format(Date(it.dateMillis))} • ${it.assignedPersonnel?.getLocalizedName(currentLang)}" } ?: "-",
                            isActiveSlot = pickingForSlot == 1,
                            effectiveDark = effectiveDark,
                            primaryAccent = AmberWarning,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { pickingForSlot = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        swappableDays.forEach { d ->
                            val isA = d.dayOfMonth == dayA
                            val isB = d.dayOfMonth == dayB
                            val chipAccent = when {
                                isA -> primaryAccent
                                isB -> AmberWarning
                                else -> textSecondary
                            }
                            Surface(
                                onClick = {
                                    if (pickingForSlot == 0) dayA = d.dayOfMonth else dayB = d.dayOfMonth
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isA || isB) {
                                    chipAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
                                } else {
                                    if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isA || isB) chipAccent else textSecondary.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dayFmt.format(Date(d.dateMillis)),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isA || isB) chipAccent else textSecondary
                                    )
                                    Text(
                                        text = d.assignedPersonnel?.getLocalizedName(currentLang) ?: "-",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onConfirmSwap(dayA, dayB) },
                        enabled = canConfirm,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("permanence_swap_confirm_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("permanence_swap_confirm", currentLang),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapSlotChip(
    title: String,
    dayLabel: String,
    isActiveSlot: Boolean,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isActiveSlot) {
            primaryAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
        } else {
            if (effectiveDark) Color(0xF5162432) else Color(0xFFF1F5F9)
        },
        border = BorderStroke(
            1.2.dp,
            if (isActiveSlot) primaryAccent else textSecondary.copy(alpha = 0.25f)
        ),
        modifier = modifier.defaultMinSize(minHeight = 64.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = primaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dayLabel,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
internal fun PermanenceOrderDialog(
    eligiblePersonnel: List<Personnel>,
    currentOrderIds: List<Long>,
    allLeaves: List<com.example.data.LeaveRecord>,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onSaveOrder: (List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val initialOrdered = remember(eligiblePersonnel, currentOrderIds) {
        PermanenceScheduler.sortEligibleByCustomOrder(eligiblePersonnel, currentOrderIds)
    }
    var orderedList by remember(initialOrdered) { mutableStateOf(initialOrdered) }
    val onPrimaryInk = if (effectiveDark) Color(0xFF06121A) else Color.White
    val todayMillis = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }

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
                    .widthIn(max = 470.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
                    .testTag("permanence_order_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_order_dialog_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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

                    Text(
                        text = AppStrings.get("permanence_order_dialog_desc", currentLang),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = AppStrings.get("permanence_weekend_strict_order_note", currentLang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedList.forEachIndexed { index, person ->
                            val isOnLeaveToday = PermanenceScheduler.isOnLeaveOnDay(person, todayMillis, allLeaves, todayMillis)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    1.dp,
                                    if (isOnLeaveToday) AmberWarning.copy(alpha = 0.45f) else primaryAccent.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("permanence_order_item_${person.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(primaryAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryAccent
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = person.getLocalizedName(currentLang),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = formatRank(person.rank, currentLang),
                                                fontSize = 11.sp,
                                                color = primaryAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isOnLeaveToday) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_on_leave_short", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AmberWarning
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val mutable = orderedList.toMutableList()
                                                val moved = mutable.removeAt(index)
                                                mutable.add(index - 1, moved)
                                                orderedList = mutable
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("permanence_order_up_${person.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowUp,
                                            contentDescription = AppStrings.get("permanence_move_up", currentLang),
                                            tint = if (index > 0) primaryAccent else textSecondary.copy(alpha = 0.25f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (index < orderedList.lastIndex) {
                                                val mutable = orderedList.toMutableList()
                                                val moved = mutable.removeAt(index)
                                                mutable.add(index + 1, moved)
                                                orderedList = mutable
                                            }
                                        },
                                        enabled = index < orderedList.lastIndex,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("permanence_order_down_${person.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = AppStrings.get("permanence_move_down", currentLang),
                                            tint = if (index < orderedList.lastIndex) primaryAccent else textSecondary.copy(alpha = 0.25f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                orderedList = PermanenceScheduler.sortEligibleByCustomOrder(eligiblePersonnel, emptyList())
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, textSecondary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(0.9f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_order_reset_btn")
                        ) {
                            Text(
                                text = AppStrings.get("permanence_order_reset_btn", currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                onSaveOrder(orderedList.map { it.id })
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = onPrimaryInk
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_order_save_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("permanence_order_save_btn", currentLang),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
