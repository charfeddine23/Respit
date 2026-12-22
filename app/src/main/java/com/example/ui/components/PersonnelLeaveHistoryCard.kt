package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatWilaya
import com.example.data.isShortLeaveType
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun LeaveHistoryRecordCard(
    record: LeaveRecord,
    todayStart: Long,
    lastShortLeaveInfo: LastShortLeaveInfo?,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    isReadOnly: Boolean,
    onExtendRecord: ((LeaveRecord) -> Unit)?,
    onConfirmScheduledLeave: ((LeaveRecord) -> Unit)?,
    onRequestDelete: ((LeaveRecord) -> Unit)?
) {
    val daysCount = Personnel.inclusiveLeaveDays(
        record.startDateMillis,
        record.returnDateMillis
    )
    val wilayaDisplay = formatWilaya(
        record.destinationWilaya,
        currentLang,
        includeCode = false
    )
    val isShort = isShortLeaveType(record.leaveType)
    val isFutureScheduled = record.startDateMillis > 0L &&
        Personnel.toStartOfDay(record.startDateMillis) > todayStart
    val daysUntilStart = if (isFutureScheduled) {
        Personnel.signedDaysBetween(
            todayStart,
            Personnel.toStartOfDay(record.startDateMillis)
        )
    } else 0L
    val recordAccent = if (isShort || isFutureScheduled) PurpleAccent else primaryColor
    val isLastShortRecord = lastShortLeaveInfo != null &&
        record.id == lastShortLeaveInfo.record.id &&
        record.startDateMillis == lastShortLeaveInfo.record.startDateMillis &&
        record.returnDateMillis == lastShortLeaveInfo.record.returnDateMillis

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassPanel(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                isDark = effectiveDark,
                accent = recordAccent,
                secondaryAccent = secondaryColor,
                isSelected = isLastShortRecord || isFutureScheduled,
                softTintWhenSelected = true
            )
            .testTag("leave_history_item_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(recordAccent, secondaryColor)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(recordAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f))
                        ) {
                            Text(
                                text = formatLeaveType(record.leaveType, currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (effectiveDark) Color.White else recordAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        if (isFutureScheduled) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PurpleAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f))
                                    .testTag("leave_history_future_badge_${record.id}")
                            ) {
                                Text(
                                    text = "${AppStrings.get("future_scheduled_badge_prefix", currentLang)} • +$daysUntilStart${AppStrings.get("permanence_days_unit", currentLang)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (effectiveDark) Color(0xFFE9D5FF) else PurpleAccent,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        } else if (isLastShortRecord) {
                            val badgeCounter = if (lastShortLeaveInfo.daysCounter < 0L) {
                                "\u200E${lastShortLeaveInfo.daysCounter}\u200E"
                            } else {
                                "${lastShortLeaveInfo.daysCounter}"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(EmeraldSuccess.copy(alpha = if (effectiveDark) 0.24f else 0.14f))
                                    .testTag("leave_history_short_counter_badge")
                            ) {
                                Text(
                                    text = "${AppStrings.get("short_leave_compact_label", currentLang)}: $badgeCounter",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EmeraldSuccess,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.liquidGlassPanel(
                            shape = RoundedCornerShape(50.dp),
                            cornerRadius = 50.dp,
                            isDark = effectiveDark,
                            accent = recordAccent,
                            secondaryAccent = secondaryColor,
                            isSelected = true,
                            softTintWhenSelected = true
                        )
                    ) {
                        Text(
                            text = "$daysCount ${AppStrings.get("days", currentLang)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = recordAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (effectiveDark) CyanGlow else VibrantCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${AppStrings.get("departure_date_label", currentLang)}: ${record.formattedStartDate}",
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${AppStrings.get("leave_return_date_short", currentLang)}: ${record.formattedReturnDate}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.Bold
                    )

                    if (record.statusText.isNotBlank()) {
                        Text(
                            text = record.statusText,
                            fontSize = 10.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val showNotes = !isReadOnly && record.notes.isNotBlank()
                if (wilayaDisplay.isNotBlank() || showNotes) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (wilayaDisplay.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = wilayaDisplay,
                                    fontSize = 10.5.sp,
                                    color = textSecondary
                                )
                            }
                        }
                        if (showNotes) {
                            Text(
                                text = record.notes,
                                fontSize = 10.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                val showConfirmScheduled = isFutureScheduled && !isReadOnly && onConfirmScheduledLeave != null
                if (showConfirmScheduled || onExtendRecord != null || (!isReadOnly && onRequestDelete != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showConfirmScheduled) {
                            Surface(
                                onClick = { onConfirmScheduledLeave?.invoke(record) },
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("confirm_history_leave_btn_${record.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = AppStrings.get("confirm_scheduled_leave_start_btn", currentLang),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldSuccess,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (!isReadOnly && onRequestDelete != null) {
                            Surface(
                                onClick = { onRequestDelete(record) },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        isDark = effectiveDark,
                                        accent = RedDanger,
                                        secondaryAccent = CoralRedAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                    .testTag("delete_history_leave_btn_${record.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = AppStrings.get("delete", currentLang),
                                        tint = RedDanger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("delete", currentLang),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RedDanger
                                    )
                                }
                            }
                        }

                        if (onExtendRecord != null) {
                            Surface(
                                onClick = { onExtendRecord(record) },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        isDark = effectiveDark,
                                        accent = EmeraldSuccess,
                                        secondaryAccent = recordAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                    .testTag("extend_history_leave_btn_${record.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreTime,
                                        contentDescription = AppStrings.get("extend_leave_btn", currentLang),
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("extend_short_chip", currentLang),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldSuccess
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
