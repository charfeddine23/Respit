package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PermanenceDayEvaluation
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Calendar

@Composable
internal fun PermanenceArchiveView(
    entries: List<PermanenceArchiveMonthEntry>,
    selectedYearMonth: String,
    onSelectYearMonth: (String) -> Unit,
    onBack: () -> Unit,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean,
    maxContentWidth: Dp,
    horizPad: Dp,
    topBarClearance: Dp,
    bottomDockClearance: Dp
) {
    val activeEntry = entries.firstOrNull { it.yearMonth == selectedYearMonth }
        ?: entries.firstOrNull { it.archivedDays.isNotEmpty() }
        ?: entries.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = maxContentWidth)
            .testTag("permanence_archive_page"),
        contentPadding = PaddingValues(
            start = horizPad,
            end = horizPad,
            top = topBarClearance + 10.dp,
            bottom = maxOf(bottomDockClearance + 24.dp, 112.dp)
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val shape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = shape,
                        elevation = 5.dp,
                        isDark = effectiveDark,
                        cornerRadius = 22.dp
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.11f))
                            .testTag("permanence_archive_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("permanence_archive_back", currentLang),
                            tint = primaryAccent
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_archive_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = AppStrings.get("permanence_archive_sub", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = AmberWarning.copy(alpha = if (effectiveDark) 0.20f else 0.13f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.42f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_archived_chip", currentLang),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                        }
                    }
                }
            }
        }

        if (entries.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        val isSelected = activeEntry?.yearMonth == entry.yearMonth
                        Surface(
                            onClick = { onSelectYearMonth(entry.yearMonth) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.15f)
                            } else {
                                if (effectiveDark) Color(0x8813202B) else Color(0xE8FFFFFF)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) primaryAccent else textSecondary.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_archive_month_chip_${entry.yearMonth}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.monthTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) primaryAccent else textPrimary
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = primaryAccent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${entry.archivedDays.size}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryAccent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val currentArchivedDays = activeEntry?.archivedDays.orEmpty()
        val currentArchivedWeeks = activeEntry?.weekRows.orEmpty()
        val currentArchivedWeekends = activeEntry?.completedWeekendsCount ?: 0

        item {
            val shape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = shape,
                        elevation = 3.dp,
                        isDark = effectiveDark,
                        cornerRadius = 18.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${currentArchivedDays.size}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryAccent
                                )
                                Text(
                                    text = AppStrings.get("permanence_archive_days_count", currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$currentArchivedWeekends",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AmberWarning
                                )
                                Text(
                                    text = AppStrings.get("permanence_archive_weekends_count", currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_archive_weekend_rule_note", currentLang),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (currentArchivedWeeks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            elevation = 3.dp,
                            isDark = effectiveDark,
                            cornerRadius = 22.dp
                        )
                        .testTag("permanence_archive_empty")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(primaryAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = AppStrings.get("permanence_archive_empty_title", currentLang),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = AppStrings.get("permanence_archive_empty_desc", currentLang),
                            fontSize = 12.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = currentArchivedWeeks,
                key = { "archive_week_${activeEntry?.yearMonth}_${it.weekIndex}" }
            ) { week ->
                PermanenceWeekBlockCard(
                    week = week,
                    todayDayOfMonth = -1,
                    currentLang = currentLang,
                    effectiveDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    secondaryAccent = secondaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    animationsEnabled = animationsEnabled,
                    isInteractive = false,
                    tagPrefix = "permanence_archive",
                    onDayClick = {}
                )
            }
        }
    }
}

@Composable
internal fun PermanenceWeekBlockCard(
    week: PermanenceWeekRow,
    todayDayOfMonth: Int,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean = true,
    isInteractive: Boolean = true,
    tagPrefix: String = "permanence",
    onDayClick: (PermanenceDayEvaluation) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val weekdayColumns = listOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Weekdays Grid Row: Sun | Mon | Tue | Wed
            if (week.weekdaysByDow.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekdayColumns.forEach { dow ->
                        val cell = week.weekdaysByDow[dow]
                        if (cell != null) {
                            PermanenceWeekdayMiniCell(
                                dayEval = cell,
                                isToday = cell.dayOfMonth == todayDayOfMonth,
                                currentLang = currentLang,
                                effectiveDark = effectiveDark,
                                primaryAccent = primaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                animationsEnabled = animationsEnabled,
                                isInteractive = isInteractive,
                                tagPrefix = tagPrefix,
                                onClick = { if (isInteractive) onDayClick(cell) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (effectiveDark) Color(0x221E293B) else Color(0x18CBD5E1)
                                    )
                            )
                        }
                    }
                }
            }

            // Unified Weekend Span Card (Thursday + Friday + Saturday — SAME person!)
            if (week.weekendDays.isNotEmpty()) {
                val rep = week.weekendDays.first()
                val isWeekendToday = week.weekendDays.any { it.dayOfMonth == todayDayOfMonth }
                val person = rep.assignedPersonnel
                val anyConflict = week.weekendDays.any { it.hasLeaveConflict }
                val conflictingLeave = week.weekendDays.firstNotNullOfOrNull { it.conflictingLeave }
                val anyLocked = week.weekendDays.any { it.assignment?.isLocked == true }
                val calmRed = calmSoftRedAccent(effectiveDark)
                val weekendAccent = if (anyConflict) calmRed else AmberWarning
                val weekendShape = RoundedCornerShape(16.dp)
                val dayNumbersLabel = week.weekendDays.joinToString(" • ") {
                    "${shortWeekdayLabel(it.dayOfWeek, currentLang)} ${it.dayOfMonth}"
                }
                val weekendTag = if (tagPrefix == "permanence") {
                    "permanence_weekend_card_${rep.dayOfMonth}"
                } else {
                    "${tagPrefix}_weekend_${rep.dayOfMonth}"
                }

                Surface(
                    shape = weekendShape,
                    color = if (anyConflict) {
                        calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.035f)
                    } else {
                        AmberWarning.copy(alpha = if (effectiveDark) 0.14f else 0.09f)
                    },
                    border = BorderStroke(
                        if (anyConflict) 1.25.dp else 1.1.dp,
                        if (anyConflict) calmRed.copy(alpha = 0.78f)
                        else AmberWarning.copy(alpha = 0.42f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(weekendShape)
                        .then(if (isInteractive) Modifier.clickable { onDayClick(rep) } else Modifier)
                        .testTag(weekendTag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(weekendAccent.copy(alpha = if (anyConflict) 0.12f else 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (anyConflict) Icons.Default.Warning else Icons.Default.Shield,
                                contentDescription = if (anyConflict) {
                                    AppStrings.get("permanence_conflict_day_badge", currentLang)
                                } else null,
                                tint = weekendAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("permanence_weekend_badge", currentLang),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = weekendAccent
                                )
                                if (isWeekendToday) {
                                    Surface(
                                        shape = CircleShape,
                                        color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.24f else 0.16f)
                                    ) {
                                        Text(
                                            text = AppStrings.get("permanence_today_badge", currentLang),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldSuccess,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (anyConflict) {
                                    Surface(
                                        shape = CircleShape,
                                        color = calmRed.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                                        border = BorderStroke(0.9.dp, calmRed.copy(alpha = 0.55f)),
                                        modifier = Modifier.testTag("permanence_conflict_weekend_badge_${rep.dayOfMonth}")
                                    ) {
                                        Text(
                                            text = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = calmRed,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "($dayNumbersLabel)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary
                                )
                            }

                            Text(
                                text = person?.getLocalizedName(currentLang)
                                    ?: AppStrings.get("permanence_unassigned", currentLang),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (person == null) calmRed else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (person != null) {
                                Text(
                                    text = formatRank(person.rank, currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (anyConflict && conflictingLeave != null) {
                                Text(
                                    text = "${formatLeaveType(conflictingLeave.leaveType, currentLang)} • ${AppStrings.get("permanence_conflict_leave_detail", currentLang)} (${conflictingLeave.formattedStartDate} → ${conflictingLeave.formattedReturnDate})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = calmRed,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (anyLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_locked_label", currentLang),
                                    tint = weekendAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            rep.restGapFromPreviousShiftDays?.let { gap ->
                                Text(
                                    text = "${AppStrings.get("permanence_rest_gap_label", currentLang)} $gap${AppStrings.get("permanence_days_unit", currentLang)}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (gap <= 1) calmRed else EmeraldSuccess
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PermanenceWeekdayMiniCell(
    dayEval: PermanenceDayEvaluation,
    isToday: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean = true,
    isInteractive: Boolean = true,
    tagPrefix: String = "permanence",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val person = dayEval.assignedPersonnel
    val hasConflict = dayEval.hasLeaveConflict
    val isLocked = dayEval.assignment?.isLocked == true
    val calmRed = calmSoftRedAccent(effectiveDark)
    val cellShape = RoundedCornerShape(14.dp)
    val borderColor = when {
        hasConflict -> calmRed.copy(alpha = 0.80f)
        isToday -> primaryAccent
        isLocked -> primaryAccent.copy(alpha = 0.6f)
        else -> if (effectiveDark) Color(0xFF283B4D) else Color(0xFFD5E4E3)
    }
    val borderWidth = when {
        hasConflict -> 1.25.dp
        isToday -> 1.5.dp
        else -> 1.dp
    }
    val cellBg = when {
        hasConflict -> calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.03f)
        isToday -> primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f)
        else -> if (effectiveDark) Color(0x8813202B) else Color(0xDDF8FCFC)
    }
    val dayCellTag = if (tagPrefix == "permanence") {
        "permanence_day_cell_${dayEval.dayOfMonth}"
    } else {
        "${tagPrefix}_day_${dayEval.dayOfMonth}"
    }

    Surface(
        shape = cellShape,
        color = cellBg,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 90.dp)
            .clip(cellShape)
            .then(if (isInteractive) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(dayCellTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                hasConflict -> calmRed.copy(alpha = if (effectiveDark) 0.16f else 0.10f)
                                isToday -> primaryAccent
                                else -> primaryAccent.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                            }
                        )
                        .then(
                            if (hasConflict) {
                                Modifier.border(0.9.dp, calmRed.copy(alpha = 0.55f), CircleShape)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${dayEval.dayOfMonth}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            hasConflict -> calmRed
                            isToday -> Color.White
                            else -> primaryAccent
                        },
                        maxLines = 1
                    )
                }
                Text(
                    text = shortWeekdayLabel(dayEval.dayOfWeek, currentLang),
                    fontSize = 9.5.sp,
                    fontWeight = if (isToday || hasConflict) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (hasConflict) calmRed else primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = person?.getLocalizedName(currentLang) ?: "-",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (hasConflict) calmRed else primaryAccent,
                        modifier = Modifier.size(10.dp)
                    )
                }
                if (hasConflict) {
                    Surface(
                        shape = CircleShape,
                        color = calmRed.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                        border = BorderStroke(0.85.dp, calmRed.copy(alpha = 0.52f)),
                        modifier = Modifier.testTag("permanence_conflict_badge_day_${dayEval.dayOfMonth}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                tint = calmRed,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = dayEval.conflictingLeave?.let {
                                    formatLeaveType(it.leaveType, currentLang)
                                } ?: AppStrings.get("permanence_conflict_day_badge", currentLang),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = calmRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = person?.let { compactRankBadge(it.rank, currentLang) } ?: "",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
