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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CalendarLeaveInterval
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CalendarLeaveGreen
import com.example.ui.theme.CalendarLeaveGreenDeep
import com.example.ui.theme.CalendarLeaveGreenLight
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Calendar

@Composable
internal fun CalendarMonthlyGridCard(
    monthTitle: String,
    weekdayHeaders: List<String>,
    monthCells: List<Long?>,
    intervals: List<CalendarLeaveInterval>,
    selectedDayMillis: Long,
    todayStart: Long,
    eligibleMilestoneDay: Long?,
    effectiveDark: Boolean,
    accent: Color,
    accentDeep: Color,
    textPrimary: Color,
    textSecondary: Color,
    cardSurface: Color,
    borderColor: Color,
    currentLang: AppLanguage,
    onShiftMonth: (Int) -> Unit,
    onSelectDay: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardSurface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (effectiveDark) 0.dp else 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Month Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onShiftMonth(-1) },
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = AppStrings.get("permanence_prev_month", currentLang),
                        tint = accent
                    )
                }
                Text(
                    text = monthTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    modifier = Modifier.testTag("calendar_month_title")
                )
                IconButton(
                    onClick = { onShiftMonth(1) },
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = AppStrings.get("permanence_next_month", currentLang),
                        tint = accent
                    )
                }
            }

            // Weekday Headers
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { label ->
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Day Grid with unified horizontal leave ribbons (including return day)
            monthCells.chunked(7).forEachIndexed { weekIndex, week ->
                val dayKinds = week.map { dayMillis ->
                    when {
                        dayMillis == null -> CalendarRibbonKind.NONE
                        intervals.any { !it.isShortLeave && it.containsInclusiveRibbonDay(dayMillis) } -> CalendarRibbonKind.REGULAR
                        intervals.any { it.isShortLeave && it.containsInclusiveRibbonDay(dayMillis) } -> CalendarRibbonKind.SHORT
                        else -> CalendarRibbonKind.NONE
                    }
                }
                val ribbonRuns = buildList {
                    var col = 0
                    while (col < dayKinds.size) {
                        val kind = dayKinds[col]
                        var endCol = col
                        while (endCol + 1 < dayKinds.size && dayKinds[endCol + 1] == kind) {
                            endCol++
                        }
                        add(CalendarRibbonRun(kind = kind, startCol = col, endCol = endCol))
                        col = endCol + 1
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Background Layer: ONE seamless horizontal pill band per contiguous run
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ribbonRuns.forEach { run ->
                            val spanWeight = (run.endCol - run.startCol + 1).toFloat()
                            if (run.kind == CalendarRibbonKind.NONE) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(spanWeight)
                                        .height(34.dp)
                                )
                            } else {
                                val firstDay = week[run.startCol] ?: 0L
                                val lastDay = week[run.endCol] ?: 0L
                                val isRegular = run.kind == CalendarRibbonKind.REGULAR
                                val continuesFromPrevWeek = run.startCol == 0 && intervals.any { iv ->
                                    (if (isRegular) !iv.isShortLeave else iv.isShortLeave) &&
                                        firstDay > iv.startDay && firstDay <= iv.returnDay
                                }
                                val continuesIntoNextWeek = run.endCol == 6 && intervals.any { iv ->
                                    (if (isRegular) !iv.isShortLeave else iv.isShortLeave) &&
                                        lastDay >= iv.startDay && lastDay < iv.returnDay
                                }
                                val startRadius = if (continuesFromPrevWeek) 4.dp else 17.dp
                                val endRadius = if (continuesIntoNextWeek) 4.dp else 17.dp
                                val ribbonShape = RoundedCornerShape(
                                    topStart = startRadius,
                                    bottomStart = startRadius,
                                    topEnd = endRadius,
                                    bottomEnd = endRadius
                                )
                                val bandBrush = if (isRegular) {
                                    Brush.horizontalGradient(
                                        if (effectiveDark) {
                                            listOf(
                                                CalendarLeaveGreen.copy(alpha = 0.24f),
                                                CalendarLeaveGreen.copy(alpha = 0.36f),
                                                CalendarLeaveGreen.copy(alpha = 0.24f)
                                            )
                                        } else {
                                            listOf(
                                                CalendarLeaveGreen.copy(alpha = 0.16f),
                                                CalendarLeaveGreen.copy(alpha = 0.26f),
                                                CalendarLeaveGreen.copy(alpha = 0.16f)
                                            )
                                        }
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        if (effectiveDark) {
                                            listOf(
                                                CyanGlow.copy(alpha = 0.20f),
                                                CyanGlow.copy(alpha = 0.30f),
                                                CyanGlow.copy(alpha = 0.20f)
                                            )
                                        } else {
                                            listOf(
                                                CyanGlow.copy(alpha = 0.14f),
                                                CyanGlow.copy(alpha = 0.22f),
                                                CyanGlow.copy(alpha = 0.14f)
                                            )
                                        }
                                    )
                                }
                                val bandBorderColor = if (isRegular) {
                                    CalendarLeaveGreen.copy(alpha = if (effectiveDark) 0.48f else 0.38f)
                                } else {
                                    CyanGlow.copy(alpha = if (effectiveDark) 0.42f else 0.34f)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(spanWeight)
                                        .padding(
                                            start = if (continuesFromPrevWeek) 0.dp else 2.dp,
                                            end = if (continuesIntoNextWeek) 0.dp else 2.dp
                                        )
                                        .height(34.dp)
                                        .clip(ribbonShape)
                                        .background(bandBrush)
                                        .border(
                                            width = 1.dp,
                                            color = bandBorderColor,
                                            shape = ribbonShape
                                        )
                                        .testTag("calendar_ribbon_${run.kind.name}_${weekIndex}_${run.startCol}_${run.endCol}")
                                )
                            }
                        }
                    }

                    // Foreground Layer: Interactive day cells (numbers, return dot, today/eligible ring, selection pill)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEachIndexed { colIndex, dayMillis ->
                            if (dayMillis == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                            } else {
                                val c = Calendar.getInstance().apply { timeInMillis = dayMillis }
                                val dayNum = c.get(Calendar.DAY_OF_MONTH)
                                val monthNum = c.get(Calendar.MONTH) + 1
                                val yearNum = c.get(Calendar.YEAR)

                                val isSelected = dayMillis == selectedDayMillis
                                val isToday = dayMillis == todayStart
                                val bandKind = dayKinds[colIndex]
                                val isInRegularBand = bandKind == CalendarRibbonKind.REGULAR
                                val isInShortBand = bandKind == CalendarRibbonKind.SHORT
                                val isReturnDay = intervals.any { it.isReturnDayOnly(dayMillis) }
                                val isEligibleDay = eligibleMilestoneDay != null && dayMillis == eligibleMilestoneDay

                                val eligibleRingColor = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                                val ringBorder = when {
                                    isSelected -> null
                                    isEligibleDay -> BorderStroke(1.8.dp, eligibleRingColor)
                                    isToday -> BorderStroke(1.6.dp, accent)
                                    else -> null
                                }
                                val numColor = when {
                                    isSelected -> Color.White
                                    isInRegularBand -> if (effectiveDark) CalendarLeaveGreenLight else CalendarLeaveGreenDeep
                                    isInShortBand -> if (effectiveDark) Color(0xFF67E8F9) else Color(0xFF0E7490)
                                    else -> textPrimary
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .clickable { onSelectDay(dayMillis) }
                                        .testTag("calendar_day_${yearNum}_${monthNum}_${dayNum}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isSelected) {
                                                    Modifier
                                                        .shadow(4.dp, CircleShape)
                                                        .background(
                                                            Brush.linearGradient(listOf(CalendarLavenderLight, accentDeep))
                                                        )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(
                                                if (ringBorder != null) {
                                                    Modifier.border(ringBorder, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected || isToday || isInRegularBand || isInShortBand) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = numColor
                                            )
                                            if (isReturnDay) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color.White else AmberWarning)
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

            // Color Legend
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot(
                    color = CalendarLeaveGreen,
                    label = AppStrings.get("directory_calendar_legend_leave", currentLang),
                    textSecondary = textSecondary
                )
                CalendarLegendDot(
                    color = Color(0xFF06B6D4),
                    label = AppStrings.get("directory_calendar_legend_short", currentLang),
                    textSecondary = textSecondary
                )
                CalendarLegendDot(
                    color = AmberWarning,
                    label = AppStrings.get("directory_calendar_legend_return", currentLang),
                    textSecondary = textSecondary
                )
                CalendarLegendDot(
                    color = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed,
                    label = AppStrings.get("directory_calendar_legend_eligible", currentLang),
                    textSecondary = textSecondary,
                    isOutlineOnly = true
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(
    color: Color,
    label: String,
    textSecondary: Color,
    isOutlineOnly: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .then(
                    if (isOutlineOnly) {
                        Modifier.border(1.5.dp, color, CircleShape)
                    } else {
                        Modifier.background(color)
                    }
                )
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = textSecondary
        )
    }
}

private enum class CalendarRibbonKind {
    NONE,
    REGULAR,
    SHORT
}

private data class CalendarRibbonRun(
    val kind: CalendarRibbonKind,
    val startCol: Int,
    val endCol: Int
)
