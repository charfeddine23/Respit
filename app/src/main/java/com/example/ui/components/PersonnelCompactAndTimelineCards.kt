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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.DateFormats
import kotlin.math.roundToInt

/**
 * Mode 3 (New): High-Density Swiss-Precision Compact Frosted Row.
 */
@Composable
fun PersonnelCompactRowCard(
    personnel: Personnel,
    dutyThresholdDays: Int,
    onOpenDetails: () -> Unit,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = false,
    animationsEnabled: Boolean = true,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    effectiveDaysSinceDuty: Long = personnel.daysSinceDutyReturn,
    onTogglePin: () -> Unit = {},
    onSwipeDelete: () -> Unit = {},
    isReadOnly: Boolean = false
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val primaryAccent = preset?.primary ?: if (effectiveDark) ViewModeLavenderDark else ViewModeLavender

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays
    val visual = rememberStatusVisualSpec(status, isEligible, effectiveDark)
    val localizedName = remember(personnel, currentLang) { personnel.getLocalizedName(currentLang) }
    val localizedRank = remember(personnel.rank, currentLang) { formatRank(personnel.rank, currentLang) }
    val daysBadgeText = remember(effectiveDaysSinceDuty) {
        if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
    }

    val haptic = LocalHapticFeedback.current
    val rowShape = RoundedCornerShape(16.dp)
    val rowBg = preset?.surfacePrimary ?: if (effectiveDark) Color(0xFF151E32) else Color.White
    val rowBorder = when {
        personnel.isPinned -> BorderStroke(1.3.dp, AmberWarning.copy(alpha = 0.65f))
        effectiveDark -> BorderStroke(1.dp, Color(0xFF24324B))
        else -> BorderStroke(1.dp, Color(0xFFECEEF6))
    }

    SwipePinCardContainer(
        personnel = personnel,
        cornerRadius = 16.dp,
        currentLang = currentLang,
        animationsEnabled = animationsEnabled,
        isReadOnly = isReadOnly,
        onTogglePin = onTogglePin,
        onSwipeDelete = onSwipeDelete,
        modifier = modifier
    ) { slideModifier ->
        Box(
            modifier = slideModifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (effectiveDark) 2.dp else 2.dp,
                    shape = rowShape,
                    clip = false,
                    ambientColor = if (effectiveDark) Color(0x44000000) else Color(0x0C0F172A)
                )
                .clip(rowShape)
                .background(rowBg)
                .border(rowBorder, rowShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetails()
                }
                .testTag("personnel_compact_row_${personnel.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("personnel_item_${personnel.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Status beam accent
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(visual.color)
                )

                // Circular Days Pill
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(visual.bgTint)
                        .border(1.dp, visual.color.copy(alpha = 0.35f), CircleShape)
                        .testTag("personnel_days_counter_${personnel.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = daysBadgeText,
                        fontSize = if (daysBadgeText.length > 3) 11.5.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = visual.color,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = localizedName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (personnel.isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = AppStrings.get("pinned_badge", currentLang),
                                tint = AmberWarning,
                                modifier = Modifier
                                    .size(13.dp)
                                    .rotate(30f)
                                    .testTag("pinned_badge_${personnel.id}")
                            )
                        }
                    }
                    Text(
                        text = "$localizedRank • ${personnel.registrationNumber}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = visual.bgTint
                ) {
                    Text(
                        text = AppStrings.get(visual.badgeKey, currentLang),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = visual.color,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrimaryAction()
                        }
                        .testTag("personnel_card_cta_${personnel.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!isReadOnly && status == LeaveStatus.ON_DUTY) {
                                Icons.Default.EventAvailable
                            } else {
                                Icons.AutoMirrored.Filled.KeyboardArrowRight
                            },
                            contentDescription = AppStrings.get("personnel_card_btn_view", currentLang),
                            tint = primaryAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mode 4 (New): Operational Duty Readiness & Leave Timeline Horizon Card.
 */
@Composable
fun PersonnelTimelineReadinessCard(
    personnel: Personnel,
    dutyThresholdDays: Int,
    onOpenDetails: () -> Unit,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = false,
    animationsEnabled: Boolean = true,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    effectiveDaysSinceDuty: Long = personnel.daysSinceDutyReturn,
    lastShortLeaveInfo: LastShortLeaveInfo? = null,
    onTogglePin: () -> Unit = {},
    onSwipeDelete: () -> Unit = {},
    isReadOnly: Boolean = false
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val primaryAccent = preset?.primary ?: if (effectiveDark) ViewModeLavenderDark else ViewModeLavender

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays
    val visual = rememberStatusVisualSpec(status, isEligible, effectiveDark)
    val localizedName = remember(personnel, currentLang) { personnel.getLocalizedName(currentLang) }
    val localizedRank = remember(personnel.rank, currentLang) { formatRank(personnel.rank, currentLang) }
    val localizedWilaya = remember(personnel.wilaya, currentLang) {
        formatWilaya(personnel.wilaya, currentLang, includeCode = false)
    }

    val safeThreshold = dutyThresholdDays.coerceAtLeast(1)
    val progressRatio = (effectiveDaysSinceDuty.coerceAtLeast(0L).toFloat() / safeThreshold.toFloat()).coerceIn(0f, 1f)
    val progressPercent = (progressRatio * 100f).roundToInt()
    val daysBadgeText = remember(effectiveDaysSinceDuty) {
        if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
    }
    val ctaLabel = when {
        !isReadOnly && status == LeaveStatus.ON_DUTY -> AppStrings.get("personnel_card_btn_leave", currentLang)
        !isReadOnly -> AppStrings.get("personnel_card_btn_manage", currentLang)
        else -> AppStrings.get("personnel_card_btn_view", currentLang)
    }

    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = preset?.surfacePrimary ?: if (effectiveDark) Color(0xFF151F34) else Color.White
    val borderStroke = when {
        personnel.isPinned -> BorderStroke(1.3.dp, AmberWarning.copy(alpha = 0.68f))
        effectiveDark -> BorderStroke(1.dp, Color(0xFF253451))
        else -> BorderStroke(1.dp, Color(0xFFE9ECF6))
    }

    SwipePinCardContainer(
        personnel = personnel,
        cornerRadius = 22.dp,
        currentLang = currentLang,
        animationsEnabled = animationsEnabled,
        isReadOnly = isReadOnly,
        onTogglePin = onTogglePin,
        onSwipeDelete = onSwipeDelete,
        modifier = modifier
    ) { slideModifier ->
        Box(
            modifier = slideModifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (effectiveDark) 5.dp else 4.dp,
                    shape = cardShape,
                    clip = false,
                    ambientColor = if (effectiveDark) Color(0x55000000) else Color(0x100F172A)
                )
                .clip(cardShape)
                .background(cardBg)
                .border(borderStroke, cardShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetails()
                }
                .padding(16.dp)
                .testTag("personnel_timeline_card_${personnel.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personnel_item_${personnel.id}"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Status Icon Badge + Name/Rank + Status Chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(visual.bgTint)
                            .border(1.dp, visual.color.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = null,
                            tint = visual.color,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = localizedName,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (personnel.isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = AppStrings.get("pinned_badge", currentLang),
                                    tint = AmberWarning,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .rotate(30f)
                                        .testTag("pinned_badge_${personnel.id}")
                                )
                            }
                        }
                        Text(
                            text = "$localizedRank • ${personnel.registrationNumber}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = visual.bgTint,
                        border = BorderStroke(1.dp, visual.color.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = AppStrings.get(visual.badgeKey, currentLang),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = visual.color,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                // Readiness Progress Horizon Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (effectiveDark) Color(0xFF1B2740) else Color(0xFFF6F7FC))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.get("readiness_progress_label", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("personnel_days_counter_${personnel.id}")
                        ) {
                            Text(
                                text = "$daysBadgeText / $safeThreshold ${AppStrings.get("days", currentLang)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Surface(
                                shape = CircleShape,
                                color = visual.color.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                            ) {
                                Text(
                                    text = "$progressPercent%",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = visual.color,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = if (effectiveDark) Color(0xFF283857) else Color(0xFFE3E7F3),
                            cornerRadius = cr
                        )
                        val fillWidth = (size.width * progressRatio).coerceAtLeast(
                            if (progressRatio > 0f) size.height else 0f
                        )
                        if (fillWidth > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(visual.color, lerp(visual.color, primaryAccent, 0.45f))
                                ),
                                size = Size(fillWidth, size.height),
                                cornerRadius = cr
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = if (effectiveDark) Color(0xFF23314B) else Color(0xFFEEF1F8)
                )

                // Footer Horizon Metadata & Quick Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        val timelineText = buildString {
                            if (personnel.startDateMillis > 0L && personnel.returnDateMillis > 0L) {
                                append(DateFormats.formatIsoDateBidiSafe(personnel.startDateMillis))
                                append(" → ")
                                append(DateFormats.formatIsoDateBidiSafe(personnel.returnDateMillis))
                            } else if (localizedWilaya.isNotBlank()) {
                                append(localizedWilaya)
                            } else {
                                append(AppStrings.get("personnel_details_label", currentLang))
                            }
                            if (lastShortLeaveInfo != null) {
                                append(" • ")
                                append(AppStrings.get("short_leave_compact_label", currentLang))
                                append(": ")
                                append(lastShortLeaveInfo.daysCounter)
                            }
                        }
                        Text(
                            text = timelineText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrimaryAction()
                            }
                            .testTag("personnel_card_cta_${personnel.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.13f),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = ctaLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
