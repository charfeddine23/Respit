package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.util.AppLanguage
import com.example.util.AppStrings

internal data class PersonnelCardStatusVisual(
    val color: Color,
    val bgTint: Color,
    val icon: ImageVector,
    val badgeKey: String
)

@Composable
internal fun BoxScope.PersonnelCardSwipeBackdrop(
    currentLang: AppLanguage,
    cardWidthPx: Float,
    currentOffsetX: () -> Float,
    isPastDeleteThreshold: Boolean,
    trashIconPopScale: Float,
    trashIconTilt: Float
) {
    val isRtlSwipeLeft = SwipeDeleteGestureHelper.expectedDirectionSign(currentLang) < 0f
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(24.dp))
                .drawBehind {
                    val thresh = SwipeDeleteGestureHelper.deleteThresholdPx(cardWidthPx)
                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(currentLang)
                    val directionalPx = (currentOffsetX() * dirSign).coerceAtLeast(0f)
                    val ratio = (directionalPx / thresh).coerceIn(0f, 1.35f)

                    // Base warm crimson track
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                RedDanger.copy(alpha = 0.22f + 0.55f * ratio.coerceAtMost(1f)),
                                CoralRedAccent.copy(alpha = 0.28f + 0.55f * ratio.coerceAtMost(1f))
                            )
                        )
                    )

                    // Expanding circular radial wave anchored at the revealed side
                    val anchorX = if (isRtlSwipeLeft) size.width - 42.dp.toPx() else 42.dp.toPx()
                    val maxRadius = size.width * 1.15f
                    val waveRadius = (24.dp.toPx() + maxRadius * (ratio * ratio * 0.72f)).coerceAtMost(maxRadius)
                    drawCircle(
                        color = if (ratio >= 1f) RedDanger.copy(alpha = 0.92f) else CoralRedAccent.copy(alpha = 0.42f * ratio),
                        radius = waveRadius,
                        center = Offset(anchorX, size.height / 2f)
                    )
                }
                .padding(horizontal = 22.dp),
            contentAlignment = if (isRtlSwipeLeft) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.graphicsLayer {
                    val thresh = SwipeDeleteGestureHelper.deleteThresholdPx(cardWidthPx)
                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(currentLang)
                    val ratio = ((currentOffsetX() * dirSign) / thresh).coerceIn(0f, 1.15f)
                    alpha = (0.35f + ratio * 0.65f).coerceIn(0f, 1f)
                }
            ) {
                if (!isRtlSwipeLeft) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer {
                                scaleX = trashIconPopScale
                                scaleY = trashIconPopScale
                                rotationZ = trashIconTilt
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isPastDeleteThreshold) 0.28f else 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = AppStrings.get(
                        if (isPastDeleteThreshold) "swipe_delete_release"
                        else if (isRtlSwipeLeft) "swipe_delete_hint_rtl" else "swipe_delete_hint_ltr",
                        currentLang
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.5.sp
                )
                if (isRtlSwipeLeft) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer {
                                scaleX = trashIconPopScale
                                scaleY = trashIconPopScale
                                rotationZ = -trashIconTilt
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isPastDeleteThreshold) 0.28f else 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonnelCardBodyContent(
    personnel: Personnel,
    visual: PersonnelCardStatusVisual,
    daysBadgeText: String,
    localizedRank: String,
    localizedWilaya: String,
    lastShortLeaveInfo: LastShortLeaveInfo?,
    upcomingScheduledLeaves: List<LeaveRecord>,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    primaryAccent: Color,
    neutralChipBg: Color,
    neutralChipBorder: Color,
    dividerColor: Color,
    isLivingActive: Boolean,
    cardBreath: Float,
    currentLang: AppLanguage
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header Row: [Circular Monogram/Days Avatar] [Name + Reg#] [Status Dot Pill]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = visual.color.copy(alpha = if (effectiveDark) 0.18f else 0.11f),
                border = BorderStroke(
                    1.5.dp,
                    visual.color.copy(alpha = if (effectiveDark) 0.42f else 0.28f)
                ),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("personnel_days_counter_${personnel.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = daysBadgeText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = when {
                            daysBadgeText.length >= 4 -> 12.5.sp
                            daysBadgeText.length == 3 -> 14.5.sp
                            else -> 17.5.sp
                        },
                        color = visual.color,
                        maxLines = 1
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = personnel.getLocalizedName(currentLang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (personnel.isPinned) {
                        Surface(
                            shape = CircleShape,
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                            modifier = Modifier
                                .size(22.dp)
                                .testTag("pinned_badge_${personnel.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .rotate(30f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = personnel.registrationNumber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Trailing Tinted Status Dot Pill ("• On Duty")
            Surface(
                shape = CircleShape,
                color = visual.bgTint,
                border = BorderStroke(
                    1.dp,
                    visual.color.copy(alpha = if (effectiveDark) 0.30f else 0.18f)
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(if (isLivingActive) 12.dp else 7.dp)
                    ) {
                        if (isLivingActive) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .graphicsLayer {
                                        val haloScale = 0.85f + 0.50f * cardBreath
                                        scaleX = haloScale
                                        scaleY = haloScale
                                        alpha = (1f - cardBreath) * 0.48f
                                    }
                                    .clip(CircleShape)
                                    .background(visual.color)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .graphicsLayer {
                                    if (isLivingActive) {
                                        val s = 1f + 0.16f * cardBreath
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                                .clip(CircleShape)
                                .background(visual.color)
                        )
                    }
                    Text(
                        text = AppStrings.get(visual.badgeKey, currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = visual.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Middle Metadata Chips Row: [Rank Chip] [📍 Wilaya Pill] [Short Leave] [Upcoming]
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                border = BorderStroke(
                    1.dp,
                    primaryAccent.copy(alpha = if (effectiveDark) 0.30f else 0.18f)
                )
            ) {
                Text(
                    text = localizedRank,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (localizedWilaya.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = neutralChipBg,
                    border = BorderStroke(1.dp, neutralChipBorder),
                    modifier = Modifier.testTag("personnel_wilaya_${personnel.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = AppStrings.get("wilaya_label", currentLang),
                            tint = CoralRedAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = localizedWilaya,
                            fontSize = 11.5.sp,
                            color = textPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                val shortCounterText = if (lastShortLeaveInfo.daysCounter < 0L) {
                    "\u200E${lastShortLeaveInfo.daysCounter}\u200E"
                } else {
                    "${lastShortLeaveInfo.daysCounter}"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = shortAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                    border = BorderStroke(
                        1.dp,
                        shortAccent.copy(alpha = if (effectiveDark) 0.34f else 0.22f)
                    ),
                    modifier = Modifier.testTag("personnel_short_leave_badge_${personnel.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = AppStrings.get("last_short_leave_counter", currentLang),
                            tint = shortAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${AppStrings.get("short_leave_compact_label", currentLang)}: $shortCounterText",
                            fontSize = 11.5.sp,
                            color = shortAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (upcomingScheduledLeaves.isNotEmpty()) {
                val nextUpcoming = upcomingScheduledLeaves.first()
                val upcomingTint = if (effectiveDark) Color(0xFFC084FC) else PurpleAccent
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PurpleAccent.copy(alpha = if (effectiveDark) 0.20f else 0.11f),
                    border = BorderStroke(
                        1.dp,
                        PurpleAccent.copy(alpha = if (effectiveDark) 0.42f else 0.26f)
                    ),
                    modifier = Modifier.testTag("personnel_upcoming_badge_${personnel.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = AppStrings.get("upcoming_scheduled_leaves_title", currentLang),
                            tint = upcomingTint,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${AppStrings.get("future_scheduled_badge_prefix", currentLang)}: ${nextUpcoming.formattedStartDate}" +
                                if (upcomingScheduledLeaves.size > 1) " (${upcomingScheduledLeaves.size})" else "",
                            fontSize = 11.sp,
                            color = upcomingTint,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Hairline Divider + View Full Details Footer Row
        HorizontalDivider(
            thickness = 1.dp,
            color = dividerColor
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = AppStrings.get("click_to_view_details", currentLang),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = AppStrings.get("personnel_details_label", currentLang),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BoxScope.PersonnelCardFloatingHoldPill(
    showFloatingPill: Boolean,
    animationsEnabled: Boolean,
    isReadOnly: Boolean,
    isDarkMode: Boolean,
    holdProgress: Float,
    isPinned: Boolean,
    currentLang: AppLanguage
) {
    AnimatedVisibility(
        visible = showFloatingPill,
        enter = if (animationsEnabled) fadeIn(animationSpec = tween(140)) else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut(animationSpec = tween(100)) else ExitTransition.None,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 6.dp)
    ) {
        val isRtlSwipeLeft = SwipeDeleteGestureHelper.expectedDirectionSign(currentLang) < 0f
        val pillBorderColor = if (isReadOnly) {
            AmberWarning.copy(alpha = 0.78f)
        } else {
            CoralRedAccent.copy(alpha = 0.75f)
        }
        val pillBgColor = if (isReadOnly) {
            if (isDarkMode) Color(0xEA1E1B24) else Color(0xF5FFFBEB)
        } else {
            if (isDarkMode) Color(0xEA1E1B24) else Color(0xF2FFF1F2)
        }
        Surface(
            shape = RoundedCornerShape(50.dp),
            color = pillBgColor,
            border = BorderStroke(1.dp, pillBorderColor),
            shadowElevation = 6.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                if (!isReadOnly) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = CoralRedAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = AppStrings.get(
                                if (isRtlSwipeLeft) "swipe_delete_hint_rtl" else "swipe_delete_hint_ltr",
                                currentLang
                            ),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkMode) Color(0xFFFDA4AF) else RedDanger,
                            maxLines = 1
                        )
                    }
                }
                if (holdProgress > 0.02f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { holdProgress },
                            modifier = Modifier
                                .width(88.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50.dp)),
                            color = AmberWarning,
                            trackColor = AmberWarning.copy(alpha = 0.22f)
                        )
                        Text(
                            text = AppStrings.get(
                                if (isPinned) "unpin_hold_hint" else "pin_hold_hint",
                                currentLang
                            ),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberWarning,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
