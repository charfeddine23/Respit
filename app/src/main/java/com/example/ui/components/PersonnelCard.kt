package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedContainer
import com.example.ui.theme.EligibleDeepRedContainerDark
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.tanh

object SwipeDeleteGestureHelper {
    const val HOLD_ARM_DURATION_MS = 500L
    const val FLING_VELOCITY_THRESHOLD_PX = 780f

    /** Physical screen X direction sign: -1f (Left) for Arabic/RTL, +1f (Right) for English/French. */
    fun expectedDirectionSign(lang: AppLanguage): Float =
        if (lang == AppLanguage.ARABIC || lang.isRtl) -1f else 1f

    /**
     * Applies physically realistic drag displacement:
     * - Smooth 1:1 motion in the valid delete direction.
     * - Gentle asymptotic rubber-band resistance (max ~22px) if nudged in the opposite direction.
     */
    fun applyElasticDrag(rawDeltaX: Float, lang: AppLanguage): Float {
        val dirSign = expectedDirectionSign(lang)
        val alongValidDir = rawDeltaX * dirSign
        return if (alongValidDir >= 0f) {
            rawDeltaX
        } else {
            val maxOppositeElastic = 22f
            val damped = maxOppositeElastic * tanh(abs(alongValidDir) / (maxOppositeElastic * 2.4f))
            -dirSign * damped
        }
    }

    fun deleteThresholdPx(cardWidthPx: Float): Float {
        return if (cardWidthPx > 0f) maxOf(110f, cardWidthPx * 0.28f) else 220f
    }

    fun shouldTriggerDelete(dragOffsetX: Float, cardWidthPx: Float, lang: AppLanguage): Boolean {
        val directionalProgress = dragOffsetX * expectedDirectionSign(lang)
        return directionalProgress >= deleteThresholdPx(cardWidthPx)
    }

    /**
     * Evaluates both displacement and flick velocity so tossing a card feels responsive and real,
     * while flicking back toward origin cancels even if the card briefly crossed the threshold.
     */
    fun shouldTriggerDeleteWithVelocity(
        dragOffsetX: Float,
        velocityX: Float,
        cardWidthPx: Float,
        lang: AppLanguage
    ): Boolean {
        val dirSign = expectedDirectionSign(lang)
        val directionalDist = dragOffsetX * dirSign
        val directionalVel = velocityX * dirSign
        val threshold = deleteThresholdPx(cardWidthPx)

        // If user strongly flicks BACK toward rest, cancel delete cleanly
        if (directionalVel < -FLING_VELOCITY_THRESHOLD_PX * 0.85f) return false
        // Fast intentional flick in delete direction after meaningful drag (>= 38% of threshold)
        if (directionalVel >= FLING_VELOCITY_THRESHOLD_PX && directionalDist >= threshold * 0.38f) return true
        return directionalDist >= threshold
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonnelCard(
    personnel: Personnel,
    dutyThresholdDays: Int,
    onOpenDetails: () -> Unit = {},
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = false,
    animationsEnabled: Boolean = true,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    effectiveDaysSinceDuty: Long = personnel.daysSinceDutyReturn,
    lastShortLeaveInfo: LastShortLeaveInfo? = null,
    upcomingScheduledLeaves: List<LeaveRecord> = emptyList(),
    onTogglePin: () -> Unit = {},
    onSwipeDelete: () -> Unit = {},
    isReadOnly: Boolean = false
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays

    val visual = when {
        status == LeaveStatus.AT_HOME -> {
            val atHomeAccent = if (effectiveDark) Color(0xFF38BDF8) else SkyLeaveBlue
            PersonnelCardStatusVisual(
                color = atHomeAccent,
                bgTint = atHomeAccent.copy(alpha = if (effectiveDark) 0.16f else 0.12f),
                icon = Icons.Default.Home,
                badgeKey = "badge_at_home"
            )
        }
        status == LeaveStatus.RETURNING_TODAY -> PersonnelCardStatusVisual(
            color = AmberWarning,
            bgTint = if (effectiveDark) Color(0x29D97706) else Color(0xFFFEF3C7),
            icon = Icons.Default.NotificationsActive,
            badgeKey = "badge_returning_today"
        )
        status == LeaveStatus.OVERDUE -> PersonnelCardStatusVisual(
            color = RedDanger,
            bgTint = if (effectiveDark) Color(0x29DC2626) else Color(0xFFFEE2E2),
            icon = Icons.Default.Warning,
            badgeKey = "badge_overdue"
        )
        status == LeaveStatus.ON_DUTY && isEligible -> PersonnelCardStatusVisual(
            color = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed,
            bgTint = if (effectiveDark) EligibleDeepRedContainerDark else EligibleDeepRedContainer,
            icon = Icons.Default.Star,
            badgeKey = "badge_eligible"
        )
        status == LeaveStatus.ON_DUTY -> PersonnelCardStatusVisual(
            color = EmeraldSuccess,
            bgTint = if (effectiveDark) Color(0x29059669) else Color(0xFFE6F7F0),
            icon = Icons.Default.Shield,
            badgeKey = "badge_on_duty"
        )
        else -> PersonnelCardStatusVisual(
            color = if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
            bgTint = if (effectiveDark) Color(0x2464748B) else Color(0xFFF1F5F9),
            icon = Icons.Default.Schedule,
            badgeKey = "badge_upcoming"
        )
    }

    val localizedRank = formatRank(personnel.rank, currentLang)
    val localizedWilaya = formatWilaya(personnel.wilaya, currentLang, includeCode = false)

    val isLivingLuxury = LocalLivingLuxuryMode.current
    val isLivingActive = isLivingLuxury && animationsEnabled
    val cardBreath = if (isLivingActive) {
        val inf = rememberInfiniteTransition(label = "livingCard_${personnel.id}")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cardBreath"
        )
        p
    } else 0f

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

    // Single source of truth for card X offset: direct CPU write while finger is down (0ms lag)
    // and velocity-aware Animatable spring/fling once released.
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
            isHorizontalDragging -> 1.012f // Subtle physical lift off the deck while sliding
            isSwipeArmed -> 0.985f
            holdProgress > 0.02f -> 0.988f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pinHoldScale"
    )

    val trashIconPopScale by animateFloatAsState(
        targetValue = if (isPastDeleteThreshold) 1.24f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "trashIconPop"
    )

    val trashIconTilt by animateFloatAsState(
        targetValue = if (isPastDeleteThreshold) -12f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "trashIconTilt"
    )

    val cardCornerDp = 22.dp
    val cardShape = RoundedCornerShape(cardCornerDp)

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
                        // Exact 0.5s (500ms) hold arms directional swipe-to-delete for Admin only
                        delay(SwipeDeleteGestureHelper.HOLD_ARM_DURATION_MS)
                        if (finished) return@launch
                        if (!latestIsReadOnly) {
                            isSwipeArmed = true
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                        // Continuing stationary hold toggles local Pin after an extra 700ms (both Admin & User)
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
                                if (hypot(totalDx, totalDy) > slop) {
                                    break
                                }
                            } else {
                                if (!dragging) {
                                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                                    val directionalDx = totalDx * dirSign
                                    if (directionalDx > slop * 0.55f && abs(totalDx) > abs(totalDy) * 0.65f) {
                                        dragging = true
                                        isHorizontalDragging = true
                                        isFingerTracking = true
                                        // Anchor at current finger position on the stationary outer box -> zero jump & zero coordinate loop!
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
                                    val rawDeltaFromAnchor = matching.position.x - dragOriginX
                                    val physicalX = SwipeDeleteGestureHelper.applyElasticDrag(rawDeltaFromAnchor, latestLang)
                                    lastDragX = physicalX
                                    // Direct synchronous state write from stationary coordinates: 0ms lag, 0 trembling!
                                    fingerDragX = physicalX

                                    val nowPastDetent = SwipeDeleteGestureHelper.shouldTriggerDelete(
                                        physicalX,
                                        cardWidthPx,
                                        latestLang
                                    )
                                    if (nowPastDetent != wasPastDetent) {
                                        wasPastDetent = nowPastDetent
                                        // Physical magnetic detent feedback when crossing delete threshold!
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
                                    // Smooth damped spring rebound inheriting actual finger release velocity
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
        // Directional Trash Bin Reveal Backdrop
        if (showBackdrop) {
            PersonnelCardSwipeBackdrop(
                currentLang = currentLang,
                cardWidthPx = cardWidthPx,
                currentOffsetX = ::currentOffsetX,
                isPastDeleteThreshold = isPastDeleteThreshold,
                trashIconPopScale = trashIconPopScale,
                trashIconTilt = trashIconTilt
            )
        }

        // Foreground Draggable Crisp White Editorial Card
        val cardFillBrush = if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    preset.surfacePrimary.copy(alpha = if (effectiveDark) 0.92f else 0.98f),
                    preset.surfacePrimary.copy(alpha = if (effectiveDark) 0.86f else 0.94f)
                )
            )
        } else if (effectiveDark) {
            Brush.verticalGradient(listOf(Color(0xFF172135), Color(0xFF131C2D)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFCFDFF)))
        }

        val cardBorderBrush = if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (effectiveDark) (if (isLivingActive) 0.20f + 0.14f * cardBreath else 0.16f) else 0.94f),
                    if (isLivingActive) {
                        primaryAccent.copy(alpha = 0.22f + 0.18f * cardBreath)
                    } else {
                        preset.borderAccent.copy(alpha = 0.30f)
                    }
                )
            )
        } else if (effectiveDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isLivingActive) 0.18f + 0.14f * cardBreath else 0.14f),
                    if (isLivingActive) primaryAccent.copy(alpha = 0.20f + 0.16f * cardBreath) else Color(0xFF24324B)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    if (isLivingActive) Color.White else Color(0xFFF3F6FB),
                    if (isLivingActive) primaryAccent.copy(alpha = 0.20f + 0.14f * cardBreath) else Color(0xFFE7ECF5)
                )
            )
        }

        val daysBadgeText = remember(effectiveDaysSinceDuty) {
            if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
        }

        val neutralChipBg = if (effectiveDark) Color(0xFF1C2840) else Color(0xFFF6F7FB)
        val neutralChipBorder = if (effectiveDark) Color(0xFF2A3B58) else Color(0xFFE7ECF5)
        val dividerColor = if (effectiveDark) Color(0xFF223048) else Color(0xFFEDF1F7)

        val resolvedBorder = when {
            isSwipeArmed || isHorizontalDragging -> BorderStroke(1.5.dp, CoralRedAccent.copy(alpha = 0.85f))
            personnel.isPinned -> BorderStroke(1.3.dp, AmberWarning.copy(alpha = 0.65f))
            else -> BorderStroke(if (isLivingActive) 1.15.dp else 1.dp, cardBorderBrush)
        }

        val luxurySheenModifier = if (isLivingActive) {
            Modifier.drawWithContent {
                drawContent()
                val sheenAlpha = (if (effectiveDark) 0.13f else 0.34f) * (0.55f + 0.45f * cardBreath)
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = sheenAlpha),
                            primaryAccent.copy(alpha = sheenAlpha * 0.65f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.12f, 1.5.dp.toPx()),
                    end = Offset(size.width * 0.88f, 1.5.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx()
                )
            }
        } else Modifier

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val x = currentOffsetX()
                    val safeWidth = cardWidthPx.coerceAtLeast(600f)
                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                    val progress = ((x * dirSign) / safeWidth).coerceIn(0f, 1.2f)

                    translationX = x
                    rotationZ = (x / safeWidth) * 5.2f
                    rotationY = -(x / safeWidth) * 6.5f
                    cameraDistance = 14f * density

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
                .clip(cardShape)
                .background(cardFillBrush)
                .then(luxurySheenModifier)
                .border(resolvedBorder, cardShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetails()
                }
                .testTag("personnel_item_${personnel.id}")
        ) {
            PersonnelCardBodyContent(
                personnel = personnel,
                visual = visual,
                daysBadgeText = daysBadgeText,
                localizedRank = localizedRank,
                localizedWilaya = localizedWilaya,
                lastShortLeaveInfo = lastShortLeaveInfo,
                upcomingScheduledLeaves = upcomingScheduledLeaves,
                effectiveDark = effectiveDark,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                primaryAccent = primaryAccent,
                neutralChipBg = neutralChipBg,
                neutralChipBorder = neutralChipBorder,
                dividerColor = dividerColor,
                isLivingActive = isLivingActive,
                cardBreath = cardBreath,
                currentLang = currentLang
            )
        }

        // Floating zero-layout-shift armed hint & pin progress pill
        val showFloatingPill = if (isReadOnly) {
            holdProgress > 0.02f
        } else {
            (isSwipeArmed || holdProgress > 0.02f) && !isHorizontalDragging
        }
        PersonnelCardFloatingHoldPill(
            showFloatingPill = showFloatingPill,
            animationsEnabled = animationsEnabled,
            isReadOnly = isReadOnly,
            isDarkMode = isDarkMode,
            holdProgress = holdProgress,
            isPinned = personnel.isPinned,
            currentLang = currentLang
        )
    }
}
