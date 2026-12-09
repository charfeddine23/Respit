package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.PersonnelViewMode
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.DateFormats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private val DirectoryLavender = Color(0xFF7467C9)
private val DirectoryLavenderDark = Color(0xFF818CF8)

internal data class PersonnelStatusVisualSpec(
    val color: Color,
    val bgTint: Color,
    val icon: ImageVector,
    val badgeKey: String
)

@Composable
internal fun rememberStatusVisualSpec(
    status: LeaveStatus,
    isEligible: Boolean,
    effectiveDark: Boolean
): PersonnelStatusVisualSpec {
    return when {
        status == LeaveStatus.AT_HOME -> {
            val accent = if (effectiveDark) Color(0xFF38BDF8) else SkyLeaveBlue
            PersonnelStatusVisualSpec(
                color = accent,
                bgTint = accent.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                icon = Icons.Default.Home,
                badgeKey = "badge_at_home"
            )
        }
        status == LeaveStatus.RETURNING_TODAY -> PersonnelStatusVisualSpec(
            color = AmberWarning,
            bgTint = if (effectiveDark) Color(0x2BD97706) else Color(0xFFFEF3C7),
            icon = Icons.Default.NotificationsActive,
            badgeKey = "badge_returning_today"
        )
        status == LeaveStatus.OVERDUE -> PersonnelStatusVisualSpec(
            color = RedDanger,
            bgTint = if (effectiveDark) Color(0x2BDC2626) else Color(0xFFFEE2E2),
            icon = Icons.Default.Warning,
            badgeKey = "badge_overdue"
        )
        status == LeaveStatus.ON_DUTY && isEligible -> PersonnelStatusVisualSpec(
            color = AmberWarning,
            bgTint = if (effectiveDark) Color(0x2BD97706) else Color(0xFFFEF3C7),
            icon = Icons.Default.Star,
            badgeKey = "badge_eligible"
        )
        status == LeaveStatus.ON_DUTY -> PersonnelStatusVisualSpec(
            color = EmeraldSuccess,
            bgTint = if (effectiveDark) Color(0x2B059669) else Color(0xFFE6F7F0),
            icon = Icons.Default.Shield,
            badgeKey = "badge_on_duty"
        )
        else -> PersonnelStatusVisualSpec(
            color = if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
            bgTint = if (effectiveDark) Color(0x2464748B) else Color(0xFFF1F5F9),
            icon = Icons.Default.Schedule,
            badgeKey = "badge_upcoming"
        )
    }
}

fun PersonnelViewMode.iconVector(): ImageVector = when (this) {
    PersonnelViewMode.GRID -> Icons.Default.GridView
    PersonnelViewMode.DETAILED_CARDS -> Icons.Default.ViewAgenda
    PersonnelViewMode.GLASS_EXECUTIVE -> Icons.Default.AutoAwesome
    PersonnelViewMode.COMPACT_LIST -> Icons.AutoMirrored.Filled.ViewList
    PersonnelViewMode.TIMELINE_ROSTER -> Icons.Default.Timeline
}

fun PersonnelViewMode.labelKey(): String = when (this) {
    PersonnelViewMode.GRID -> "view_mode_grid"
    PersonnelViewMode.DETAILED_CARDS -> "view_mode_detailed"
    PersonnelViewMode.GLASS_EXECUTIVE -> "view_mode_glass_executive"
    PersonnelViewMode.COMPACT_LIST -> "view_mode_compact"
    PersonnelViewMode.TIMELINE_ROSTER -> "view_mode_timeline"
}

/**
 * Compact header pill button positioned on the trailing/right side of the Personnel List title bar.
 */
@Composable
fun PersonnelViewModeHeaderButton(
    currentMode: PersonnelViewMode,
    isExpanded: Boolean,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) DirectoryLavenderDark else DirectoryLavender
    val containerColor = when {
        isExpanded -> accent.copy(alpha = if (effectiveDark) 0.28f else 0.16f)
        effectiveDark -> Color(0xFF172135)
        else -> Color.White
    }
    val borderColor = when {
        isExpanded -> accent
        effectiveDark -> Color(0xFF283754)
        else -> Color(0xFFE5E9F4)
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("records_view_mode_button"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(if (isExpanded) 1.3.dp else 1.dp, borderColor),
            shadowElevation = if (effectiveDark) 0.dp else 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = currentMode.iconVector(),
                    contentDescription = AppStrings.get("view_mode_btn", currentLang),
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = AppStrings.get(currentMode.labelKey(), currentLang),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (effectiveDark) Color.White else SlateTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Animated frosted selector strip presenting all 5 view modes (Default Grid + 4 New Luxurious Modes).
 */
@Composable
fun PersonnelViewModeSelectorBar(
    visible: Boolean,
    currentMode: PersonnelViewMode,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    currentLang: AppLanguage,
    onSelectMode: (PersonnelViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) DirectoryLavenderDark else DirectoryLavender
    val secondaryAccent = preset?.secondary ?: if (effectiveDark) CyanGlow else RoyalBlueAccent
    val haptic = LocalHapticFeedback.current

    AnimatedVisibility(
        visible = visible,
        enter = if (animationsEnabled) {
            fadeIn(tween(180)) + expandVertically(tween(220, easing = FastOutSlowInEasing))
        } else {
            androidx.compose.animation.EnterTransition.None
        },
        exit = if (animationsEnabled) {
            fadeOut(tween(140)) + shrinkVertically(tween(180))
        } else {
            androidx.compose.animation.ExitTransition.None
        },
        modifier = modifier
    ) {
        val shellShape = RoundedCornerShape(22.dp)
        val shellBg = if (effectiveDark) {
            Brush.linearGradient(listOf(Color(0xFF172238), Color(0xFF121B2E)))
        } else {
            Brush.linearGradient(listOf(Color.White, Color(0xFFF6F8FF)))
        }
        val shellBorder = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (effectiveDark) 0.18f else 0.95f),
                accent.copy(alpha = if (effectiveDark) 0.34f else 0.28f)
            )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (effectiveDark) 6.dp else 5.dp,
                    shape = shellShape,
                    clip = false,
                    ambientColor = if (effectiveDark) Color(0x66000000) else Color(0x160F172A),
                    spotColor = accent.copy(alpha = 0.22f)
                )
                .clip(shellShape)
                .background(shellBg)
                .border(BorderStroke(1.dp, shellBorder), shellShape)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("view_mode_selector_bar"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = AppStrings.get("view_mode_title", currentLang),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (effectiveDark) Color.White else SlateTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PersonnelViewMode.entries.forEach { mode ->
                    val isSelected = mode == currentMode
                    val chipBrush = if (isSelected) {
                        Brush.horizontalGradient(listOf(accent, lerp(accent, secondaryAccent, 0.42f)))
                    } else if (effectiveDark) {
                        Brush.horizontalGradient(listOf(Color(0xFF1D2942), Color(0xFF192338)))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFFF4F6FC), Color(0xFFEDF0FA)))
                    }
                    val chipBorder = if (isSelected) {
                        Color.White.copy(alpha = 0.36f)
                    } else if (effectiveDark) {
                        Color(0xFF2B3B59)
                    } else {
                        Color(0xFFE0E5F2)
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(chipBrush)
                            .border(BorderStroke(1.dp, chipBorder), RoundedCornerShape(15.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            }
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                            .testTag("view_mode_option_${mode.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = mode.iconVector(),
                                contentDescription = AppStrings.get(mode.labelKey(), currentLang),
                                tint = if (isSelected) Color.White else accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = AppStrings.get(mode.labelKey(), currentLang),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = when {
                                    isSelected -> Color.White
                                    effectiveDark -> Color(0xFFE2E8F0)
                                    else -> SlateTextPrimary
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared elastic Swipe-to-Delete (Admin) + Long-Press Pin gesture wrapper for full-width cards.
 */
@Composable
private fun SwipePinCardContainer(
    personnel: Personnel,
    cornerRadius: Dp,
    currentLang: AppLanguage,
    animationsEnabled: Boolean,
    isReadOnly: Boolean,
    onTogglePin: () -> Unit,
    onSwipeDelete: () -> Unit,
    modifier: Modifier = Modifier,
    foregroundContent: @Composable BoxScope.(Modifier) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val holdScope = rememberCoroutineScope()
    val latestOnTogglePin by rememberUpdatedState(onTogglePin)
    val latestOnSwipeDelete by rememberUpdatedState(onSwipeDelete)
    val latestLang by rememberUpdatedState(currentLang)
    val latestIsReadOnly by rememberUpdatedState(isReadOnly)

    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isSwipeArmed by remember { mutableStateOf(false) }
    var isHorizontalDragging by remember { mutableStateOf(false) }
    var isFingerTracking by remember(personnel.id) { mutableStateOf(false) }
    var fingerDragX by remember(personnel.id) { mutableFloatStateOf(0f) }
    var cardWidthPx by remember { mutableFloatStateOf(0f) }
    val releaseOffsetAnim = remember(personnel.id) { Animatable(0f) }

    fun currentOffsetX(): Float = if (isFingerTracking) fingerDragX else releaseOffsetAnim.value

    val showBackdrop by remember {
        derivedStateOf { isHorizontalDragging || abs(currentOffsetX()) > 2f }
    }
    val isPastDeleteThreshold by remember(currentLang) {
        derivedStateOf {
            SwipeDeleteGestureHelper.shouldTriggerDelete(currentOffsetX(), cardWidthPx, currentLang)
        }
    }

    val cardPressScale by animateFloatAsState(
        targetValue = when {
            isHorizontalDragging -> 1.012f
            isSwipeArmed -> 0.985f
            holdProgress > 0.02f -> 0.988f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "viewModeCardScale"
    )
    val trashIconPopScale by animateFloatAsState(
        targetValue = if (isPastDeleteThreshold) 1.24f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "viewModeTrashPop"
    )

    val cardShape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { cardWidthPx = it.width.toFloat() }
            .pointerInput(personnel.id, currentLang, isReadOnly) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startPos = down.position
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPointerInputChange(down)

                    var triggeredPin = false
                    var dragging = false
                    var finished = false
                    var handedOffRelease = false
                    var dragOriginX = startPos.x
                    var lastDragX = 0f
                    var wasPastDetent = false

                    val holdJob = holdScope.launch {
                        delay(SwipeDeleteGestureHelper.HOLD_ARM_DURATION_MS)
                        if (finished) return@launch
                        if (!latestIsReadOnly) {
                            isSwipeArmed = true
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                        var elapsed = 0L
                        val pinRemainingMs = 700L
                        while (!finished && !dragging) {
                            val p = (elapsed.toFloat() / pinRemainingMs.toFloat()).coerceIn(0f, 1f)
                            holdProgress = p
                            if (p >= 1f) {
                                triggeredPin = true
                                holdProgress = 0f
                                isSwipeArmed = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnTogglePin()
                                break
                            }
                            delay(16L)
                            elapsed += 16L
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val matching = event.changes.firstOrNull { it.id == down.id }
                            if (matching == null || !matching.pressed) {
                                if (triggeredPin || dragging) {
                                    event.changes.forEach { it.consume() }
                                }
                                break
                            }
                            velocityTracker.addPointerInputChange(matching)

                            if (triggeredPin) {
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            val totalDx = matching.position.x - startPos.x
                            val totalDy = matching.position.y - startPos.y

                            if (!isSwipeArmed) {
                                if (hypot(totalDx, totalDy) > slop) break
                            } else {
                                if (!dragging) {
                                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                                    val directionalDx = totalDx * dirSign
                                    if (directionalDx > slop * 0.55f && abs(totalDx) > abs(totalDy) * 0.65f) {
                                        dragging = true
                                        isHorizontalDragging = true
                                        isFingerTracking = true
                                        dragOriginX = matching.position.x
                                        fingerDragX = 0f
                                        lastDragX = 0f
                                        holdProgress = 0f
                                        holdJob.cancel()
                                    } else if (abs(totalDy) > slop * 2.2f && directionalDx <= slop) {
                                        break
                                    }
                                }
                                if (dragging) {
                                    event.changes.forEach { it.consume() }
                                    val rawDelta = matching.position.x - dragOriginX
                                    val physicalX = SwipeDeleteGestureHelper.applyElasticDrag(rawDelta, latestLang)
                                    lastDragX = physicalX
                                    fingerDragX = physicalX

                                    val nowPastDetent = SwipeDeleteGestureHelper.shouldTriggerDelete(
                                        physicalX,
                                        cardWidthPx,
                                        latestLang
                                    )
                                    if (nowPastDetent != wasPastDetent) {
                                        wasPastDetent = nowPastDetent
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        }

                        finished = true
                        holdJob.cancel()
                        holdProgress = 0f

                        if (dragging) {
                            handedOffRelease = true
                            val releaseVelX = velocityTracker.calculateVelocity().x
                            val shouldDelete = SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
                                dragOffsetX = lastDragX,
                                velocityX = releaseVelX,
                                cardWidthPx = cardWidthPx,
                                lang = latestLang
                            )
                            isHorizontalDragging = false
                            isSwipeArmed = false

                            holdScope.launch {
                                releaseOffsetAnim.snapTo(lastDragX)
                                isFingerTracking = false
                                fingerDragX = 0f

                                if (shouldDelete) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                                    val exitX = dirSign * (cardWidthPx.coerceAtLeast(650f) * 1.18f)
                                    releaseOffsetAnim.animateTo(
                                        targetValue = exitX,
                                        animationSpec = tween(durationMillis = 165, easing = FastOutLinearInEasing),
                                        initialVelocity = if (releaseVelX * dirSign > 0f) releaseVelX else dirSign * 650f
                                    )
                                    latestOnSwipeDelete()
                                    releaseOffsetAnim.snapTo(0f)
                                } else {
                                    releaseOffsetAnim.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = releaseVelX,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                    } finally {
                        finished = true
                        holdJob.cancel()
                        holdProgress = 0f
                        if (!handedOffRelease) {
                            isHorizontalDragging = false
                            isFingerTracking = false
                            fingerDragX = 0f
                            isSwipeArmed = false
                        }
                    }
                }
            }
    ) {
        if (showBackdrop) {
            val isRtlSwipeLeft = SwipeDeleteGestureHelper.expectedDirectionSign(currentLang) < 0f
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(cardShape)
                        .drawBehind {
                            val thresh = SwipeDeleteGestureHelper.deleteThresholdPx(cardWidthPx)
                            val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                            val directionalPx = (currentOffsetX() * dirSign).coerceAtLeast(0f)
                            val ratio = (directionalPx / thresh).coerceIn(0f, 1.35f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        RedDanger.copy(alpha = 0.24f + 0.56f * ratio.coerceAtMost(1f)),
                                        CoralRedAccent.copy(alpha = 0.28f + 0.56f * ratio.coerceAtMost(1f))
                                    )
                                )
                            )
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (isRtlSwipeLeft) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = trashIconPopScale
                                scaleY = trashIconPopScale
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isPastDeleteThreshold) 0.28f else 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        val slideModifier = Modifier.graphicsLayer {
            val x = currentOffsetX()
            val safeWidth = cardWidthPx.coerceAtLeast(600f)
            val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
            val progress = ((x * dirSign) / safeWidth).coerceIn(0f, 1.2f)
            translationX = x
            rotationZ = (x / safeWidth) * 4.2f
            alpha = if (progress > 0.72f) {
                (1f - ((progress - 0.72f) * 1.15f)).coerceIn(0.25f, 1f)
            } else {
                1f
            }
            if (animationsEnabled) {
                scaleX = cardPressScale
                scaleY = cardPressScale
            }
        }

        foregroundContent(slideModifier)
    }
}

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
    val primaryAccent = preset?.primary ?: if (effectiveDark) DirectoryLavenderDark else DirectoryLavender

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
    val primaryAccent = preset?.primary ?: if (effectiveDark) DirectoryLavenderDark else DirectoryLavender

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
    val primaryAccent = preset?.primary ?: if (effectiveDark) DirectoryLavenderDark else DirectoryLavender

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
