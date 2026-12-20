package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.algerianLeaveTypes
import com.example.data.formatLeaveType
import com.example.data.isShortLeaveType
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.WindowSecurityHelper
import java.text.SimpleDateFormat
import java.util.Date

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.material3.TextFieldColors

@Composable
internal fun AddLeaveTypeSection(
    selectedLeaveType: String,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    currentLang: AppLanguage,
    animationsEnabled: Boolean,
    haptic: HapticFeedback,
    onSelectLeaveType: (String) -> Unit
) {
// 2. Leave Type Section (Liquid Glass Card + Glass Pills)
Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color.Transparent,
    modifier = Modifier
        .fillMaxWidth()
        .liquidGlassPanel(
            shape = RoundedCornerShape(20.dp),
            cornerRadius = 20.dp,
            isDark = effectiveDark,
            accent = primaryColor,
            secondaryAccent = secondaryColor
        )
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = AppStrings.get("leave_type_label", currentLang),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = primaryColor
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            algerianLeaveTypes.withIndex().toList().chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (index, type) ->
                        val isSelected = selectedLeaveType == type
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectLeaveType(type)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    isDark = effectiveDark,
                                    accent = primaryColor,
                                    secondaryAccent = secondaryColor,
                                    isSelected = isSelected,
                                    softTintWhenSelected = true
                                )
                                .testTag("add_leave_type_option_$index")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = primaryColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = formatLeaveType(type, currentLang),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) primaryColor else textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isShortLeaveType(selectedLeaveType),
            enter = if (animationsEnabled) fadeIn(tween(150)) else EnterTransition.None,
            exit = if (animationsEnabled) fadeOut(tween(120)) else ExitTransition.None
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor,
                        isSelected = true,
                        softTintWhenSelected = true
                    )
                    .testTag("add_leave_short_hint")
            ) {
                Text(
                    text = AppStrings.get("short_leave_history_only_hint", currentLang),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }
    }
}
}

@Composable
internal fun AddLeaveDatesSection(
    isFutureScheduledMode: Boolean,
    daysUntilStart: Long,
    todayStart: Long,
    tomorrowStart: Long,
    startDateMillis: Long,
    returnDateMillis: Long,
    currentInclusiveDays: Long,
    daysInputText: String,
    overlappingPermanenceDays: List<PermanenceAssignment>,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    inputColors: TextFieldColors,
    currentLang: AppLanguage,
    animationsEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    haptic: HapticFeedback,
    sdf: SimpleDateFormat,
    startDatePickerDialog: DatePickerDialog,
    returnDatePickerDialog: DatePickerDialog,
    getOffsetMillis: (Long, Int) -> Long,
    onApplyStartDatePreservingDuration: (Long) -> Unit,
    onApplyDaysCount: (Int) -> Unit,
    onDaysInputChanged: (String) -> Unit,
    onReturnDateChanged: (Long) -> Unit
) {
// 3. Departure Date, Return Date & Number of Days (Liquid Glass Card)
Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color.Transparent,
    modifier = Modifier
        .fillMaxWidth()
        .liquidGlassPanel(
            shape = RoundedCornerShape(20.dp),
            cornerRadius = 20.dp,
            isDark = effectiveDark,
            accent = primaryColor,
            secondaryAccent = secondaryColor
        )
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = AppStrings.get("dialog_sec_schedule", currentLang),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = primaryColor
        )

        // Immediate vs Future Scheduling Segmented Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isFutureScheduledMode) {
                        onApplyStartDatePreservingDuration(todayStart)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor,
                        isSelected = !isFutureScheduledMode,
                        softTintWhenSelected = true
                    )
                    .testTag("add_leave_mode_immediate")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.EventAvailable,
                        contentDescription = null,
                        tint = if (!isFutureScheduledMode) primaryColor else textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get("leave_mode_immediate", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = if (!isFutureScheduledMode) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (!isFutureScheduledMode) primaryColor else textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!isFutureScheduledMode) {
                        onApplyStartDatePreservingDuration(tomorrowStart)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = PurpleAccent,
                        secondaryAccent = primaryColor,
                        isSelected = isFutureScheduledMode,
                        softTintWhenSelected = true
                    )
                    .testTag("add_leave_mode_future")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = if (isFutureScheduledMode) PurpleAccent else textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get("leave_mode_future", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = if (isFutureScheduledMode) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isFutureScheduledMode) PurpleAccent else textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isFutureScheduledMode,
            enter = if (animationsEnabled) fadeIn(tween(150)) else EnterTransition.None,
            exit = if (animationsEnabled) fadeOut(tween(120)) else ExitTransition.None
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            isDark = effectiveDark,
                            accent = PurpleAccent,
                            secondaryAccent = primaryColor,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                        .testTag("add_leave_future_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = PurpleAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("future_leave_banner_title", currentLang),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "${AppStrings.get("future_leave_starts_in_days", currentLang)} $daysUntilStart ${AppStrings.get("days", currentLang)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PurpleAccent
                            )
                        }
                    }
                }

                // Quick future start offset chips
                val quickStartPresets = listOf(
                    Triple(1, "future_quick_tomorrow", "add_leave_quick_start_tomorrow"),
                    Triple(3, "future_quick_3_days", "add_leave_quick_start_3d"),
                    Triple(7, "future_quick_next_week", "add_leave_quick_start_7d"),
                    Triple(30, "future_quick_next_month", "add_leave_quick_start_30d")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickStartPresets.forEach { (offsetDays, strKey, tagName) ->
                        val targetStart = getOffsetMillis(todayStart, offsetDays)
                        val matched = Personnel.toStartOfDay(startDateMillis) == targetStart
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onApplyStartDatePreservingDuration(targetStart)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    isDark = effectiveDark,
                                    accent = PurpleAccent,
                                    secondaryAccent = primaryColor,
                                    isSelected = matched,
                                    softTintWhenSelected = true
                                )
                                .testTag(tagName)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = AppStrings.get(strKey, currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (matched) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (matched) PurpleAccent else textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = {
                    WindowSecurityHelper.applySecureFlag(startDatePickerDialog, isNoScreenshotEnabled)
                    startDatePickerDialog.show()
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor
                    )
                    .testTag("add_leave_start_date_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = AppStrings.get("departure_date_label", currentLang),
                            fontSize = 11.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "\u200E${sdf.format(Date(startDateMillis))}\u200E",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = textPrimary
                    )
                }
            }

            Surface(
                onClick = {
                    WindowSecurityHelper.applySecureFlag(returnDatePickerDialog, isNoScreenshotEnabled)
                    returnDatePickerDialog.show()
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = EmeraldSuccess,
                        secondaryAccent = primaryColor
                    )
                    .testTag("add_leave_return_date_btn")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = AppStrings.get("leave_return_date_short", currentLang),
                            fontSize = 11.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "\u200E${sdf.format(Date(returnDateMillis))}\u200E",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = textPrimary
                    )
                }
            }
        }

        // Number of Days Stepper + Editable TextField
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val current = currentInclusiveDays.toInt()
                    if (current > 1) onApplyDaysCount(current - 1)
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor
                    )
                    .testTag("add_leave_days_minus")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = null,
                        tint = primaryColor
                    )
                }
            }

            OutlinedTextField(
                value = daysInputText,
                onValueChange = { raw ->
                    val digitsOnly = raw.filter { it.isDigit() }.take(3)
                    onDaysInputChanged(digitsOnly)
                    val parsed = digitsOnly.toIntOrNull()
                    if (parsed != null && parsed >= 1) {
                        onReturnDateChanged(getOffsetMillis(startDateMillis, (parsed.coerceAtMost(365) - 1).coerceAtLeast(0)))
                    }
                },
                label = {
                    Text(
                        AppStrings.get("leave_days_count_label", currentLang),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Text(
                        text = AppStrings.get("days", currentLang),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = inputColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_leave_days_input")
            )

            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onApplyDaysCount(currentInclusiveDays.toInt() + 1)
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor
                    )
                    .testTag("add_leave_days_plus")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = primaryColor
                    )
                }
            }
        }

        // Quick duration Liquid Glass pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(2, 4, 8, 10, 15).forEach { quickDays ->
                val isMatch = currentInclusiveDays == quickDays.toLong()
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onApplyDaysCount(quickDays)
                    },
                    shape = RoundedCornerShape(50.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(50.dp),
                            cornerRadius = 50.dp,
                            isDark = effectiveDark,
                            accent = primaryColor,
                            secondaryAccent = secondaryColor,
                            isSelected = isMatch,
                            softTintWhenSelected = false
                        )
                        .testTag("add_leave_quick_days_$quickDays")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = "$quickDays",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isMatch) Color.White else primaryColor
                        )
                    }
                }
            }
        }
    }
}

// Live Permanence Overlap Warning Card (calm luxury soft-red frame)
AnimatedVisibility(
    visible = overlappingPermanenceDays.isNotEmpty(),
    enter = if (animationsEnabled) fadeIn(tween(150)) else EnterTransition.None,
    exit = if (animationsEnabled) fadeOut(tween(120)) else ExitTransition.None
) {
    val calmSoftRed = if (effectiveDark) Color(0xFFD2707D) else Color(0xFFB94D5C)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = calmSoftRed.copy(alpha = if (effectiveDark) 0.08f else 0.05f),
        border = BorderStroke(1.25.dp, calmSoftRed.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("add_leave_permanence_conflict_warn")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = calmSoftRed,
                modifier = Modifier.size(19.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = AppStrings.get("add_leave_permanence_conflict_warn", currentLang),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    lineHeight = 16.sp
                )
                val conflictDatesLabel = overlappingPermanenceDays.take(6).joinToString(" • ") {
                    sdf.format(Date(it.dateMillis))
                }
                if (conflictDatesLabel.isNotBlank()) {
                    Text(
                        text = "\u200E$conflictDatesLabel\u200E",
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = calmSoftRed
                    )
                }
            }
        }
    }
}
}
