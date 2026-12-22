package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class UserNextPermanenceStatus {
    data object Unlinked : UserNextPermanenceStatus()
    data class NotEligible(val person: Personnel) : UserNextPermanenceStatus()
    data class NoneScheduled(val person: Personnel) : UserNextPermanenceStatus()
    data class Scheduled(
        val person: Personnel,
        val startDateMillis: Long,
        val endDateMillis: Long,
        val isWeekend: Boolean,
        val isMultiDayBlock: Boolean,
        val isLocked: Boolean,
        val daysUntilStart: Long,
        val isProjected: Boolean
    ) : UserNextPermanenceStatus()
}

fun resolveUserNextPermanence(
    targetPersonnel: Personnel?,
    allPersonnel: List<Personnel>,
    allLeaves: List<LeaveRecord>,
    allPermanenceAssignments: List<PermanenceAssignment>,
    customOrderIds: List<Long>,
    todayMillis: Long
): UserNextPermanenceStatus {
    if (targetPersonnel == null || targetPersonnel.isDeleted) {
        return UserNextPermanenceStatus.Unlinked
    }
    val todayStart = Personnel.toStartOfDay(todayMillis)

    fun buildScheduledStatus(
        firstShift: PermanenceAssignment,
        pool: List<PermanenceAssignment>,
        isProjected: Boolean
    ): UserNextPermanenceStatus.Scheduled {
        val groupRows = if (firstShift.isWeekendDay && firstShift.weekendGroupId.isNotBlank()) {
            pool.filter {
                it.personnelId == targetPersonnel.id &&
                    it.isWeekendDay &&
                    it.weekendGroupId == firstShift.weekendGroupId
            }.sortedBy { it.dateMillis }
        } else {
            listOf(firstShift)
        }.ifEmpty { listOf(firstShift) }

        val blockStart = Personnel.toStartOfDay(groupRows.first().dateMillis)
        val blockEnd = Personnel.toStartOfDay(groupRows.last().dateMillis)
        val effectiveTargetStart = if (todayStart in blockStart..blockEnd) todayStart else blockStart
        val daysUntil = Personnel.signedDaysBetween(todayStart, effectiveTargetStart).coerceAtLeast(0L)

        return UserNextPermanenceStatus.Scheduled(
            person = targetPersonnel,
            startDateMillis = blockStart,
            endDateMillis = blockEnd,
            isWeekend = firstShift.isWeekendDay,
            isMultiDayBlock = groupRows.size > 1 && blockEnd > blockStart,
            isLocked = groupRows.any { it.isLocked },
            daysUntilStart = daysUntil,
            isProjected = isProjected
        )
    }

    val savedUpcoming = allPermanenceAssignments
        .filter { it.personnelId == targetPersonnel.id && Personnel.toStartOfDay(it.dateMillis) >= todayStart }
        .sortedBy { it.dateMillis }

    val earliestSaved = savedUpcoming.firstOrNull()
    if (earliestSaved != null) {
        return buildScheduledStatus(
            firstShift = earliestSaved,
            pool = allPermanenceAssignments,
            isProjected = false
        )
    }

    if (!PermanenceScheduler.isEligibleForPermanence(targetPersonnel)) {
        return UserNextPermanenceStatus.NotEligible(targetPersonnel)
    }

    // Project active and upcoming months cleanly if not yet generated in Room
    val activeYm = PermanenceScheduler.defaultActiveYearMonth(todayStart)
    val accumulatedHistory = allPermanenceAssignments.toMutableList()
    for (offset in 0..2) {
        val ym = PermanenceScheduler.shiftYearMonth(activeYm, offset)
        val existingForYm = accumulatedHistory.filter { it.yearMonth == ym }
        val monthRows = if (existingForYm.isNotEmpty()) {
            existingForYm
        } else {
            val chained = PermanenceScheduler.generateScheduleWithHistory(
                yearMonth = ym,
                allPersonnel = allPersonnel,
                allLeaves = allLeaves,
                existingMonthAssignments = emptyList(),
                historicalAssignments = accumulatedHistory,
                preserveLocked = true,
                todayMillis = todayStart,
                customOrderIds = customOrderIds
            )
            accumulatedHistory.removeAll { it.yearMonth == ym }
            accumulatedHistory.addAll(chained.targetMonthAssignments)
            chained.targetMonthAssignments
        }
        val upcomingProjected = monthRows
            .filter { it.personnelId == targetPersonnel.id && Personnel.toStartOfDay(it.dateMillis) >= todayStart }
            .sortedBy { it.dateMillis }
        val earliestProjected = upcomingProjected.firstOrNull()
        if (earliestProjected != null) {
            return buildScheduledStatus(
                firstShift = earliestProjected,
                pool = accumulatedHistory,
                isProjected = existingForYm.isEmpty()
            )
        }
    }

    return UserNextPermanenceStatus.NoneScheduled(targetPersonnel)
}

@Composable
fun HomeNextPermanenceCard(
    status: UserNextPermanenceStatus,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    canChangeLinkedPersonnel: Boolean,
    onOpenPermanence: () -> Unit,
    onSelectLinkedPersonnel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val directoryLavender = preset?.primary ?: if (effectiveDark) Color(0xFFA5B4FC) else Color(0xFF6F63C8)
    val cardBg = preset?.surfacePrimary ?: if (effectiveDark) Color(0xFF172135) else Color.White
    val cardBorder = preset?.borderAccent?.copy(alpha = 0.28f)
        ?: if (effectiveDark) Color(0xFF263550) else Color(0xFFECEEF6)
    val lavenderSoftBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)
    val cardShape = RoundedCornerShape(22.dp)

    val dateLocale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }

    val statusBorder = when {
        status is UserNextPermanenceStatus.Scheduled && status.daysUntilStart == 0L ->
            EmeraldSuccess.copy(alpha = if (effectiveDark) 0.55f else 0.45f)
        status is UserNextPermanenceStatus.Scheduled && status.daysUntilStart == 1L ->
            AmberWarning.copy(alpha = if (effectiveDark) 0.55f else 0.45f)
        else -> cardBorder
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (effectiveDark) 10.dp else 4.dp,
                shape = cardShape,
                clip = false,
                ambientColor = if (effectiveDark) Color.Black.copy(alpha = 0.35f) else directoryLavender.copy(alpha = 0.14f),
                spotColor = if (effectiveDark) directoryLavender.copy(alpha = 0.18f) else directoryLavender.copy(alpha = 0.16f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(1.1.dp, statusBorder, cardShape)
            .clickable(onClick = onOpenPermanence)
            .testTag("home_next_permanence_card")
    ) {
        // Subtle radial top-left sheen tinted with previous theme accent
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        directoryLavender.copy(alpha = if (effectiveDark) 0.16f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, 0f),
                    radius = size.width * 0.48f
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.12f, 0f)
            )
        }

        when (status) {
            is UserNextPermanenceStatus.Scheduled -> {
                val monthFmt = remember(dateLocale) { SimpleDateFormat("MMM", dateLocale) }
                val dayNumFmt = remember(dateLocale) { SimpleDateFormat("d", Locale.US) }
                val fullDayFmt = remember(dateLocale) { SimpleDateFormat("EEE, d MMM yyyy", dateLocale) }
                val shortRangeStartFmt = remember(dateLocale) { SimpleDateFormat("EEE d", dateLocale) }
                val shortRangeEndFmt = remember(dateLocale) { SimpleDateFormat("EEE d MMM", dateLocale) }

                val dayNumberLabel = if (status.isMultiDayBlock) {
                    "${dayNumFmt.format(Date(status.startDateMillis))}–${dayNumFmt.format(Date(status.endDateMillis))}"
                } else {
                    dayNumFmt.format(Date(status.startDateMillis))
                }
                val monthShortLabel = monthFmt.format(Date(status.startDateMillis))
                    .replaceFirstChar { it.uppercase() }

                val dateHeadline = if (status.isMultiDayBlock) {
                    "${shortRangeStartFmt.format(Date(status.startDateMillis))} - ${shortRangeEndFmt.format(Date(status.endDateMillis))}"
                } else {
                    fullDayFmt.format(Date(status.startDateMillis))
                }

                val countdownText = when (status.daysUntilStart) {
                    0L -> AppStrings.get("home_next_permanence_today", currentLang)
                    1L -> AppStrings.get("home_next_permanence_tomorrow", currentLang)
                    else -> String.format(
                        Locale.US,
                        AppStrings.get("home_next_permanence_in_days_fmt", currentLang),
                        status.daysUntilStart.toInt()
                    )
                }
                val countdownAccent = when (status.daysUntilStart) {
                    0L -> EmeraldSuccess
                    1L -> AmberWarning
                    else -> directoryLavender
                }

                val dateTileShape = RoundedCornerShape(14.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Rounded-square date tile keeping new shape with previous theme colors
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(dateTileShape)
                            .background(lavenderSoftBg)
                            .border(
                                width = 1.2.dp,
                                color = directoryLavender.copy(alpha = if (effectiveDark) 0.55f else 0.45f),
                                shape = dateTileShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = monthShortLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = directoryLavender,
                                maxLines = 1
                            )
                            Text(
                                text = dayNumberLabel,
                                fontSize = if (status.isMultiDayBlock) 14.sp else 22.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    // Center Details
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = directoryLavender,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = AppStrings.get("home_next_permanence_title", currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = directoryLavender,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (status.isWeekend) {
                                Surface(
                                    shape = CircleShape,
                                    color = lavenderSoftBg,
                                    border = BorderStroke(0.8.dp, directoryLavender.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = AppStrings.get("permanence_weekend_badge", currentLang),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = directoryLavender,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (status.isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = directoryLavender,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Text(
                            text = dateHeadline,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_next_permanence_date_text")
                        )

                        Text(
                            text = "${formatRank(status.person.rank, currentLang)} • ${status.person.getLocalizedName(currentLang)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // End Countdown + chevron or switch action
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = countdownAccent.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                            border = BorderStroke(1.2.dp, countdownAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("home_next_permanence_countdown_pill")
                        ) {
                            Text(
                                text = countdownText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = countdownAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                            )
                        }

                        if (canChangeLinkedPersonnel) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onSelectLinkedPersonnel)
                                    .testTag("home_next_permanence_link_btn"),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = AppStrings.get("home_next_permanence_link_btn", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.padding(top = 6.dp, end = 2.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = AppStrings.get("home_next_permanence_view_schedule", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            is UserNextPermanenceStatus.NotEligible,
            is UserNextPermanenceStatus.NoneScheduled -> {
                val person = when (status) {
                    is UserNextPermanenceStatus.NotEligible -> status.person
                    is UserNextPermanenceStatus.NoneScheduled -> status.person
                    else -> null
                }
                val subtitle = when (status) {
                    is UserNextPermanenceStatus.NotEligible ->
                        AppStrings.get("home_next_permanence_not_eligible", currentLang)
                    else -> AppStrings.get("home_next_permanence_none", currentLang)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(lavenderSoftBg)
                            .border(1.dp, directoryLavender.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = directoryLavender,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = AppStrings.get("home_next_permanence_title", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = directoryLavender,
                            maxLines = 1
                        )
                        Text(
                            text = subtitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (person != null) {
                            Text(
                                text = "${formatRank(person.rank, currentLang)} • ${person.getLocalizedName(currentLang)}",
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (canChangeLinkedPersonnel) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onSelectLinkedPersonnel)
                                .testTag("home_next_permanence_link_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = AppStrings.get("home_next_permanence_link_btn", currentLang),
                                tint = directoryLavender,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = AppStrings.get("home_next_permanence_view_schedule", currentLang),
                            tint = textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            UserNextPermanenceStatus.Unlinked -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(lavenderSoftBg)
                            .border(1.dp, directoryLavender.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = directoryLavender,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = AppStrings.get("home_next_permanence_title", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = directoryLavender,
                            maxLines = 1
                        )
                        Text(
                            text = AppStrings.get("home_next_permanence_unlinked", currentLang),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (canChangeLinkedPersonnel) {
                        Surface(
                            onClick = onSelectLinkedPersonnel,
                            shape = RoundedCornerShape(14.dp),
                            color = lavenderSoftBg,
                            border = BorderStroke(1.dp, directoryLavender.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("home_next_permanence_link_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAddAlt1,
                                    contentDescription = null,
                                    tint = directoryLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("home_next_permanence_link_btn", currentLang),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = directoryLavender,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
