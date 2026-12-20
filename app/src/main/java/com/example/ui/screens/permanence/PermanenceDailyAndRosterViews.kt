package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PermanenceDayEvaluation
import com.example.data.PermanenceRankCategory
import com.example.data.PermanenceRosterAvailability
import com.example.data.PermanenceRosterMemberStat
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun PermanenceDailyRowCard(
    dayEval: PermanenceDayEvaluation,
    isToday: Boolean,
    isArchived: Boolean = false,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isReadOnly: Boolean = false,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    onToggleLock: () -> Unit
) {
    val person = dayEval.assignedPersonnel
    val isLocked = dayEval.assignment?.isLocked == true
    val calmRed = calmSoftRedAccent(effectiveDark)
    val accent = when {
        dayEval.hasLeaveConflict -> calmRed
        dayEval.isWeekendDay -> AmberWarning
        else -> primaryAccent
    }
    val dayFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEEE dd MMM", locale)
    }

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = if (dayEval.hasLeaveConflict || isToday) 4.dp else 2.dp,
                borderAlpha = if (dayEval.hasLeaveConflict || isToday) 0.95f else 0.85f,
                isDark = effectiveDark,
                cornerRadius = 18.dp
            )
            .then(
                when {
                    dayEval.hasLeaveConflict -> Modifier.border(
                        1.25.dp,
                        calmRed.copy(alpha = 0.80f),
                        shape
                    )
                    isToday -> Modifier.border(1.4.dp, primaryAccent.copy(alpha = 0.72f), shape)
                    else -> Modifier
                }
            )
            .then(if (!isReadOnly) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("permanence_list_row_${dayEval.dayOfMonth}")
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
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        when {
                            dayEval.hasLeaveConflict -> calmRed.copy(alpha = if (effectiveDark) 0.15f else 0.09f)
                            isToday -> primaryAccent
                            else -> accent.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                        }
                    )
                    .then(
                        if (dayEval.hasLeaveConflict) {
                            Modifier.border(1.dp, calmRed.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${dayEval.dayOfMonth}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isToday && !dayEval.hasLeaveConflict) Color.White else accent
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
                    Text(
                        text = dayFmt.format(Date(dayEval.dateMillis)),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                    if (isToday) {
                        Surface(
                            shape = CircleShape,
                            color = primaryAccent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = AppStrings.get("permanence_today_badge", currentLang),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (dayEval.isWeekendDay) {
                                AppStrings.get("permanence_weekend_badge", currentLang)
                            } else {
                                AppStrings.get("permanence_weekday_badge", currentLang)
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = person?.getLocalizedName(currentLang)
                        ?: AppStrings.get("permanence_unassigned", currentLang),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (person == null) calmRed else textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (person != null) {
                        Text(
                            text = formatRank(person.rank, currentLang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary
                        )
                    }
                    dayEval.restGapFromPreviousShiftDays?.let { gap ->
                        Text(
                            text = "• ${AppStrings.get("permanence_rest_gap_label", currentLang)}: $gap ${AppStrings.get("permanence_days_unit", currentLang)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (gap <= 1) calmRed else EmeraldSuccess
                        )
                    }
                }

                if (dayEval.hasLeaveConflict) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = calmRed.copy(alpha = if (effectiveDark) 0.12f else 0.07f),
                        border = BorderStroke(1.dp, calmRed.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .testTag("permanence_conflict_row_badge_${dayEval.dayOfMonth}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                tint = calmRed,
                                modifier = Modifier.size(13.dp)
                            )
                            val leaveSuffix = dayEval.conflictingLeave?.let {
                                " • ${formatLeaveType(it.leaveType, currentLang)} (${it.formattedStartDate} → ${it.formattedReturnDate})"
                            } ?: ""
                            Text(
                                text = "${AppStrings.get("permanence_conflict_day_badge", currentLang)}$leaveSuffix",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = calmRed,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    dayEval.assignedMemberUpcomingDeparture?.let { upcoming ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = calmRed.copy(alpha = if (effectiveDark) 0.08f else 0.04f),
                            border = BorderStroke(1.dp, calmRed.copy(alpha = 0.48f)),
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = AppStrings.get("permanence_programmed_home_badge", currentLang),
                                    tint = calmRed,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${AppStrings.get("permanence_programmed_home_badge", currentLang)}: ${upcoming.formattedStartDate} → ${upcoming.formattedReturnDate}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (dayEval.assignment != null) {
                if (!isReadOnly) {
                    IconButton(
                        onClick = onToggleLock,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = AppStrings.get(
                                if (isLocked) "permanence_unlock_toggle" else "permanence_lock_toggle",
                                currentLang
                            ),
                            tint = if (isLocked) accent else textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else if (isArchived || isLocked) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = AppStrings.get(
                                if (isArchived) "permanence_archived_chip" else "permanence_locked_label",
                                currentLang
                            ),
                            tint = (if (isArchived) AmberWarning else accent).copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PermanenceRosterFairnessCard(
    stat: PermanenceRosterMemberStat,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean,
    conflictCount: Int = 0
) {
    val hasConflict = conflictCount > 0
    val isProgrammedHome = stat.isProgrammedToGoHome
    val hasSoftRedFrame = hasConflict || isProgrammedHome
    val calmRed = calmSoftRedAccent(effectiveDark)
    val statusColor = when (stat.availability) {
        PermanenceRosterAvailability.AVAILABLE_ALL_MONTH -> EmeraldSuccess
        PermanenceRosterAvailability.PARTIAL_LEAVE -> AmberWarning
        PermanenceRosterAvailability.ON_LEAVE_FULL_MONTH -> calmRed
    }
    val statusText = when (stat.availability) {
        PermanenceRosterAvailability.AVAILABLE_ALL_MONTH ->
            AppStrings.get("permanence_present_badge", currentLang)
        PermanenceRosterAvailability.PARTIAL_LEAVE -> {
            val ret = stat.activeLeaveReturnMillis?.let { com.example.util.DateFormats.formatIsoDate(it) } ?: ""
            if (ret.isNotBlank()) {
                "${AppStrings.get("permanence_leave_until", currentLang)} $ret • ${AppStrings.get("permanence_partial_leave_badge", currentLang)}"
            } else {
                AppStrings.get("permanence_partial_leave_badge", currentLang)
            }
        }
        PermanenceRosterAvailability.ON_LEAVE_FULL_MONTH ->
            AppStrings.get("permanence_full_leave_badge", currentLang)
    }

    val target = stat.fairTargetDays.coerceAtLeast(1.0)
    val rawProgress = (stat.totalDaysCount / target).toFloat().coerceIn(0f, 1.25f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(if (animationsEnabled) 450 else 0),
        label = "permanenceFairnessBar"
    )

    val rankColor = when (stat.rankCategory) {
        PermanenceRankCategory.MASTER_CORPORAL -> PurpleAccent
        PermanenceRankCategory.CORPORAL -> RoyalBlueAccent
        PermanenceRankCategory.SOLDIER -> primaryAccent
    }

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = if (hasSoftRedFrame) 4.dp else 3.dp,
                isDark = effectiveDark,
                cornerRadius = 20.dp
            )
            .then(
                if (hasSoftRedFrame) {
                    Modifier.border(
                        1.25.dp,
                        calmRed.copy(alpha = if (hasConflict) 0.80f else 0.58f),
                        shape
                    )
                } else Modifier
            )
            .testTag("permanence_roster_card_${stat.personnel.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.personnel.getLocalizedName(currentLang),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatRank(stat.personnel.rank, currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = rankColor
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = primaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.11f),
                    border = if (hasSoftRedFrame) {
                        BorderStroke(1.dp, calmRed.copy(alpha = 0.50f))
                    } else null
                ) {
                    Text(
                        text = "${stat.totalDaysCount} ${AppStrings.get("permanence_days_unit", currentLang)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (hasConflict) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = calmRed.copy(alpha = if (effectiveDark) 0.11f else 0.06f),
                    border = BorderStroke(1.dp, calmRed.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("permanence_roster_conflict_badge_${stat.personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                            tint = calmRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${AppStrings.get("permanence_conflict_day_badge", currentLang)} ($conflictCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = calmRed
                        )
                    }
                }
            }

            if (isProgrammedHome && stat.upcomingDepartureStartMillis != null) {
                val depStartTxt = com.example.util.DateFormats.formatIsoDate(stat.upcomingDepartureStartMillis)
                val depRetTxt = stat.upcomingDepartureReturnMillis?.let {
                    com.example.util.DateFormats.formatIsoDate(it)
                } ?: ""
                val leaveLabel = stat.upcomingDepartureLeaveType?.let {
                    formatLeaveType(it, currentLang)
                } ?: ""
                val dateSpan = if (depRetTxt.isNotBlank()) "$depStartTxt → $depRetTxt" else depStartTxt
                val detailText = buildString {
                    append(AppStrings.get("permanence_programmed_home_badge", currentLang))
                    if (leaveLabel.isNotBlank()) {
                        append(" • ")
                        append(leaveLabel)
                    }
                    append(" ($dateSpan)")
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = calmRed.copy(alpha = if (effectiveDark) 0.09f else 0.045f),
                    border = BorderStroke(1.dp, calmRed.copy(alpha = 0.52f)),
                    modifier = Modifier.testTag("permanence_roster_home_departure_${stat.personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = AppStrings.get("permanence_programmed_home_badge", currentLang),
                            tint = calmRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = detailText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Availability status pill (explicitly proving programmed leave personnel are retained!)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (stat.availability == PermanenceRosterAvailability.AVAILABLE_ALL_MONTH) {
                            Icons.Default.CheckCircle
                        } else Icons.Default.Schedule,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            // Fairness Progress Bar + Breakdown
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = if (abs(stat.totalDaysCount - stat.fairTargetDays) <= 1.1) EmeraldSuccess else AmberWarning,
                trackColor = textSecondary.copy(alpha = 0.16f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${AppStrings.get("permanence_weekday_badge", currentLang)}: ${stat.weekdayCount} • ${AppStrings.get("permanence_weekends_unit", currentLang)}: ${stat.weekendBlocksCount}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    modifier = Modifier.weight(1f)
                )
                val targetFormatted = String.format(Locale.US, "%.1f", stat.fairTargetDays)
                val restTxt = stat.minRestGapDays?.let {
                    " • ${AppStrings.get("permanence_rest_gap_label", currentLang)}: $it${AppStrings.get("permanence_days_unit", currentLang)}"
                } ?: ""
                Text(
                    text = "${AppStrings.get("permanence_fair_target_label", currentLang)} $targetFormatted$restTxt",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryAccent,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun PermanenceEmptyCard(
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 24.dp
            )
            .testTag("permanence_empty_card")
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
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(primaryAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = AppStrings.get("permanence_empty_title", currentLang),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = AppStrings.get("permanence_empty_desc", currentLang),
                fontSize = 13.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
