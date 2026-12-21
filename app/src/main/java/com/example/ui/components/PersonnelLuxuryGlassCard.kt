package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.DateFormats

/**
 * Mode 2 (New): Ultra-Luxurious Liquid Glass Executive Card with glowing arc gauge & specular sheen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonnelLuxuryGlassCard(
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
    val isLivingLuxury = LocalLivingLuxuryMode.current && animationsEnabled
    val primaryAccent = preset?.primary ?: if (effectiveDark) ViewModeLavenderDark else ViewModeLavender

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays
    val visual = rememberStatusVisualSpec(status, isEligible, effectiveDark)
    val localizedName = remember(personnel, currentLang) { personnel.getLocalizedName(currentLang) }
    val localizedRank = remember(personnel.rank, currentLang) { formatRank(personnel.rank, currentLang) }
    val localizedWilaya = remember(personnel.wilaya, currentLang) {
        formatWilaya(personnel.wilaya, currentLang, includeCode = false)
    }
    val daysBadgeText = remember(effectiveDaysSinceDuty) {
        if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
    }
    val cycleRatio = remember(effectiveDaysSinceDuty, dutyThresholdDays) {
        if (dutyThresholdDays <= 0) 0f
        else (effectiveDaysSinceDuty.coerceAtLeast(0L).toFloat() / dutyThresholdDays.toFloat()).coerceIn(0f, 1f)
    }

    val breath = if (isLivingLuxury) {
        val inf = rememberInfiniteTransition(label = "glassExec_${personnel.id}")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glassExecBreath"
        )
        v
    } else 0f

    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(24.dp)
    val ctaLabel = when {
        !isReadOnly && status == LeaveStatus.ON_DUTY -> AppStrings.get("personnel_card_btn_leave", currentLang)
        !isReadOnly -> AppStrings.get("personnel_card_btn_manage", currentLang)
        else -> AppStrings.get("personnel_card_btn_view", currentLang)
    }

    val surfaceBrush = if (effectiveDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF1A2440).copy(alpha = 0.92f),
                Color(0xFF131B32).copy(alpha = 0.96f),
                lerp(Color(0xFF141D35), visual.color, 0.08f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF6F7FE),
                lerp(Color(0xFFF7F8FD), visual.color, 0.06f)
            )
        )
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (effectiveDark) (0.28f + 0.14f * breath) else 0.98f),
            visual.color.copy(alpha = if (effectiveDark) (0.46f + 0.16f * breath) else 0.38f),
            primaryAccent.copy(alpha = if (effectiveDark) 0.34f else 0.28f)
        )
    )

    SwipePinCardContainer(
        personnel = personnel,
        cornerRadius = 24.dp,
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
                    elevation = if (effectiveDark) 8.dp else 7.dp,
                    shape = cardShape,
                    clip = false,
                    ambientColor = if (effectiveDark) Color(0x66000000) else Color(0x140F172A),
                    spotColor = visual.color.copy(alpha = if (effectiveDark) 0.30f else 0.22f)
                )
                .clip(cardShape)
                .background(surfaceBrush)
                .drawBehind {
                    // Ambient luminous corner orb behind gauge
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                visual.color.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.14f, size.height * 0.24f),
                            radius = size.width * 0.42f
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.24f),
                        radius = size.width * 0.42f
                    )
                }
                .drawWithContent {
                    drawContent()
                    // Specular top glass highlight line
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (effectiveDark) 0.34f else 0.90f),
                                visual.color.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.08f, 1.5.dp.toPx()),
                        end = Offset(size.width * 0.92f, 1.5.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
                .border(BorderStroke(1.2.dp, borderBrush), cardShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetails()
                }
                .padding(16.dp)
                .testTag("personnel_glass_card_${personnel.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personnel_item_${personnel.id}"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Circular Arc Days Gauge
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .testTag("personnel_days_counter_${personnel.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 4.5.dp.toPx()
                            drawArc(
                                color = visual.color.copy(alpha = if (effectiveDark) 0.18f else 0.14f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            val sweep = (cycleRatio * 360f).coerceAtLeast(if (effectiveDaysSinceDuty > 0L) 24f else 0f)
                            if (sweep > 0f) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(visual.color, lerp(visual.color, primaryAccent, 0.55f), visual.color)
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = daysBadgeText,
                                fontSize = if (daysBadgeText.length > 3) 14.sp else 17.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = visual.color,
                                maxLines = 1
                            )
                            Text(
                                text = AppStrings.get("days", currentLang),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = localizedName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (personnel.isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = AppStrings.get("pinned_badge", currentLang),
                                    tint = AmberWarning,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .rotate(30f)
                                        .testTag("pinned_badge_${personnel.id}")
                                )
                            }
                        }
                        Text(
                            text = "$localizedRank • ${personnel.registrationNumber}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Status frosted pill
                    Surface(
                        shape = CircleShape,
                        color = visual.bgTint,
                        border = BorderStroke(1.dp, visual.color.copy(alpha = 0.34f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = null,
                                tint = visual.color,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = AppStrings.get(visual.badgeKey, currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = visual.color,
                                maxLines = 1
                            )
                        }
                    }

                    if (localizedWilaya.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = if (effectiveDark) Color(0xFF1F2B47) else Color.White.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (effectiveDark) Color(0xFF2D3F63) else Color(0xFFE3E7F5)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = AppStrings.get("wilaya_label", currentLang),
                                    tint = CoralRedAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = localizedWilaya,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (lastShortLeaveInfo != null) {
                        val shortAccent = if (lastShortLeaveInfo.isCurrentlyOnShortLeave) SkyLeaveBlue else primaryAccent
                        val shortCounterText = if (lastShortLeaveInfo.daysCounter < 0L) {
                            "\u200E${lastShortLeaveInfo.daysCounter}\u200E"
                        } else {
                            "${lastShortLeaveInfo.daysCounter}"
                        }
                        Surface(
                            shape = CircleShape,
                            color = shortAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                            border = BorderStroke(1.dp, shortAccent.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "${AppStrings.get("short_leave_compact_label", currentLang)}: $shortCounterText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = shortAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dateInfo = if (personnel.startDateMillis > 0L && personnel.returnDateMillis > 0L) {
                        "${DateFormats.formatIsoDateBidiSafe(personnel.startDateMillis)} → ${DateFormats.formatIsoDateBidiSafe(personnel.returnDateMillis)}"
                    } else {
                        AppStrings.get("personnel_details_label", currentLang)
                    }
                    Text(
                        text = dateInfo,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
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
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(primaryAccent, lerp(primaryAccent, visual.color, 0.35f))
                                    )
                                )
                                .padding(horizontal = 15.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ctaLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
