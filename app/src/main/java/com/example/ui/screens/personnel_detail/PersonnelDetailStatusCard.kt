package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

@OptIn(ExperimentalLayoutApi::class)

internal data class DetailStatusVisual(
    val color: Color,
    val bgTint: Color,
    val icon: ImageVector,
    val badgeKey: String
)

@Composable
internal fun PersonnelDetailStatusCard(
    personnel: Personnel,
    visual: DetailStatusVisual,
    effectiveDaysSinceDuty: Long,
    isEligible: Boolean,
    progress: Float,
    animatedProgress: Float,
    localizedLeaveType: String,
    lastShortLeaveInfo: LastShortLeaveInfo?,
    upcomingScheduledLeaves: List<LeaveRecord>,
    isReadOnly: Boolean,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    innerSurface: Color,
    innerBorder: Color,
    dividerColor: Color,
    currentLang: AppLanguage,
    onConfirmScheduledLeave: ((LeaveRecord) -> Unit)?
) {
Box(
    modifier = Modifier
        .fillMaxWidth()
        .liquidGlass(
            shape = LiquidGlassDefaults.CardShape,
            elevation = 4.dp,
            isDark = effectiveDark,
            cornerRadius = 22.dp
        )
        .padding(16.dp)
) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeaderRow(
            icon = Icons.Default.EventAvailable,
            title = AppStrings.get("personnel_leave_section_title", currentLang),
            accent = visual.color,
            textPrimary = textPrimary
        )
        HorizontalDivider(thickness = 1.dp, color = dividerColor)

        if (personnel.startDateMillis > 0L && personnel.returnDateMillis > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                ) {
                    Text(
                        text = localizedLeaveType,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = "${AppStrings.get("leave_duration", currentLang)} ${personnel.totalLeaveDays} ${AppStrings.get("days", currentLang)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = innerSurface,
                    border = BorderStroke(1.dp, innerBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = AppStrings.get("benefit_date", currentLang),
                                fontSize = 10.sp,
                                color = textSecondary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = personnel.formattedStartDate,
                                fontSize = 11.5.sp,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (personnel.isOverdue) {
                        RedDanger.copy(alpha = if (effectiveDark) 0.16f else 0.08f)
                    } else {
                        innerSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (personnel.isOverdue) RedDanger.copy(alpha = 0.45f) else innerBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = AppStrings.get("return_date", currentLang),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (personnel.isOverdue) RedDanger.copy(alpha = 0.85f) else textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = personnel.formattedReturnDate,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (personnel.isOverdue) RedDanger else textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Text(
                text = AppStrings.get("no_leave_recorded_short", currentLang),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = textSecondary
            )
        }

        if (!personnel.isReturnedToDuty) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50.dp)),
                color = visual.color,
                trackColor = if (effectiveDark) Color(0xFF283548) else Color(0xFFE2E8F0)
            )

            Text(
                text = personnel.getCountdownText(currentLang),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = visual.color
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${AppStrings.get("days_served", currentLang)}: $effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldSuccess
                )
                if (isEligible) {
                    Text(
                        text = AppStrings.get("status_eligible", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning
                    )
                }
            }
        }

        if (lastShortLeaveInfo != null) {
            val shortAccent = when {
                lastShortLeaveInfo.isCurrentlyOnShortLeave -> if (effectiveDark) CyanGlow else SkyLeaveBlue
                lastShortLeaveInfo.isReturningToday -> AmberWarning
                else -> primaryAccent
            }
            val shortCounterDisplay = if (lastShortLeaveInfo.daysCounter < 0L) {
                "\u200E${lastShortLeaveInfo.daysCounter}\u200E"
            } else {
                "${lastShortLeaveInfo.daysCounter}"
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = innerSurface,
                border = BorderStroke(
                    1.dp,
                    shortAccent.copy(alpha = if (effectiveDark) 0.35f else 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personnel_short_leave_detail_${personnel.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.get("last_short_leave_counter", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = shortAccent
                        )
                        Text(
                            text = shortCounterDisplay,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = shortAccent
                        )
                    }
                    Text(
                        text = lastShortLeaveInfo.getCounterStatusText(currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textPrimary
                    )
                    Text(
                        text = "${lastShortLeaveInfo.record.formattedStartDate} → ${lastShortLeaveInfo.record.formattedReturnDate}",
                        fontSize = 10.5.sp,
                        color = textSecondary
                    )
                }
            }
        }

        if (upcomingScheduledLeaves.isNotEmpty()) {
            val todayStart = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }
            val upcomingAccent = PurpleAccent
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = upcomingAccent.copy(alpha = if (effectiveDark) 0.14f else 0.07f),
                border = BorderStroke(
                    1.dp,
                    upcomingAccent.copy(alpha = if (effectiveDark) 0.42f else 0.28f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personnel_upcoming_leaves_card_${personnel.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = upcomingAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = AppStrings.get("upcoming_scheduled_leaves_title", currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = upcomingAccent
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = upcomingAccent.copy(alpha = if (effectiveDark) 0.28f else 0.14f)
                        ) {
                            Text(
                                text = "${upcomingScheduledLeaves.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = upcomingAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    upcomingScheduledLeaves.forEach { rec ->
                        val daysUntil = Personnel.signedDaysBetween(
                            todayStart,
                            Personnel.toStartOfDay(rec.startDateMillis)
                        ).coerceAtLeast(1L)
                        val dur = Personnel.inclusiveLeaveDays(rec.startDateMillis, rec.returnDateMillis)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "${formatLeaveType(rec.leaveType, currentLang)} • $dur ${AppStrings.get("days", currentLang)}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "\u200E${rec.formattedStartDate} → ${rec.formattedReturnDate}\u200E",
                                        fontSize = 10.5.sp,
                                        color = textSecondary
                                    )
                                }
                                Text(
                                    text = "${AppStrings.get("future_leave_starts_in_days", currentLang)} $daysUntil ${AppStrings.get("days", currentLang)}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = upcomingAccent
                                )
                            }
                            if (!isReadOnly && onConfirmScheduledLeave != null) {
                                Surface(
                                    onClick = { onConfirmScheduledLeave(rec) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.18f else 0.11f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("personnel_upcoming_confirm_${rec.id}")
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
                            }
                        }
                    }
                }
            }
        }

        if (!isReadOnly && personnel.notes.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = innerSurface,
                border = BorderStroke(1.dp, innerBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = AppStrings.get("notes_label", currentLang).removeSuffix(":").trim(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary
                    )
                    Text(
                        text = personnel.notes,
                        fontSize = 12.5.sp,
                        color = textPrimary,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}
}
