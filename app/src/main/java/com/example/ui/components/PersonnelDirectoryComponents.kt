package com.example.ui.components

import android.os.Build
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalLiquidGlassOptics
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.liquidGlassOpticsLayer
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

// Reference Personnel Hero & Lavender Accent Palette
private val PersonnelHeroTopLight = Color(0xFF282B4E)
private val PersonnelHeroMidLight = Color(0xFF474878)
private val PersonnelHeroBottomLight = Color(0xFF7B7CAE)

private val PersonnelHeroTopDark = Color(0xFF12152C)
private val PersonnelHeroMidDark = Color(0xFF23264A)
private val PersonnelHeroBottomDark = Color(0xFF3A3E70)

private val DirectoryLavenderPrimary = Color(0xFF7467C9)
private val DirectoryLavenderDark = Color(0xFF6D62D6)
private val DirectoryLavenderIconTint = Color(0xFF6F63C8)

fun heroTopStopColor(isDark: Boolean, preset: AppThemePreset?): Color {
    val baseTop = if (isDark) PersonnelHeroTopDark else PersonnelHeroTopLight
    return if (preset != null) lerp(baseTop, preset.primary, 0.18f) else baseTop
}

@Composable
fun rememberPersonnelHeroBrush(
    isDark: Boolean,
    preset: AppThemePreset? = LocalThemePreset.current
): Brush {
    return remember(isDark, preset) {
        val baseTop = if (isDark) PersonnelHeroTopDark else PersonnelHeroTopLight
        val baseMid = if (isDark) PersonnelHeroMidDark else PersonnelHeroMidLight
        val baseBottom = if (isDark) PersonnelHeroBottomDark else PersonnelHeroBottomLight
        if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    lerp(baseTop, preset.primary, 0.16f),
                    lerp(baseMid, preset.secondary, 0.20f),
                    lerp(baseBottom, preset.primary, 0.24f)
                )
            )
        } else {
            Brush.verticalGradient(listOf(baseTop, baseMid, baseBottom))
        }
    }
}

/**
 * Adds soft luminous optical orbs behind the Hero Top Bar inside the recorded backdropLayer
 * so the floating Liquid Glass capsule and circular buttons refract rich specular light.
 */
fun Modifier.heroAtmosphericGlow(
    isDark: Boolean,
    accentColor: Color,
    secondaryColor: Color = DirectoryLavenderPrimary
): Modifier = this.drawBehind {
    val w = size.width
    val heroBandHeight = (190.dp.toPx()).coerceAtMost(size.height)
    if (w <= 1f || heroBandHeight <= 1f) return@drawBehind

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.26f else 0.30f),
                Color.Transparent
            ),
            center = Offset(w * 0.16f, heroBandHeight * 0.26f),
            radius = w * 0.44f
        ),
        center = Offset(w * 0.16f, heroBandHeight * 0.26f),
        radius = w * 0.44f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                secondaryColor.copy(alpha = if (isDark) 0.24f else 0.28f),
                Color.Transparent
            ),
            center = Offset(w * 0.84f, heroBandHeight * 0.34f),
            radius = w * 0.48f
        ),
        center = Offset(w * 0.84f, heroBandHeight * 0.34f),
        radius = w * 0.48f
    )
}

/**
 * Translucent Liquid Glass Hero Capsule matching AppBottomNavigationPanel's optical behavior
 * (live Android 12+ backdrop blur & frosted indigo glass by default, switching to full
 * AGSL Shader refraction + chromatic dispersion when Liquid Glass Lab is enabled).
 */
@Composable
fun HeroLiquidGlassCapsule(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    activeAccent: Color,
    isLiving: Boolean = false,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero,
    content: @Composable BoxScope.() -> Unit
) {
    val optics = LocalLiquidGlassOptics.current.clamped()
    val fullGlassActive = optics.isFullAppGlassEnabled
    val capsuleRadiusDp = if (fullGlassActive) optics.cornerRadiusDp.coerceIn(16f, 34f).dp else 26.dp
    val capsuleShape = RoundedCornerShape(capsuleRadiusDp)
    var capsulePositionInRoot by remember { mutableStateOf(Offset.Zero) }

    val supportsHardwareBlur = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    val capsuleBreath = if (isLiving) {
        val inf = rememberInfiniteTransition(label = "livingHeroCapsule")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "heroCapsuleBreath"
        )
        p
    } else 0f

    val hasLiveBlur = backdropLayer != null && (supportsHardwareBlur || fullGlassActive)
    val baseGlassColor = if (isDarkMode) Color(0xFF131836) else Color(0xFF2B2F5A)
    val fillColor = if (fullGlassActive) {
        baseGlassColor.copy(alpha = (0.20f + optics.tintScrim * 0.42f).coerceIn(0.20f, 0.62f))
    } else {
        baseGlassColor.copy(
            alpha = if (hasLiveBlur) {
                if (isDarkMode) 0.48f else 0.40f
            } else {
                if (isDarkMode) 0.62f else 0.54f
            }
        )
    }

    val borderBrush = if (fullGlassActive) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.36f + optics.specularRim * 0.60f).coerceIn(0.28f, 0.98f)),
                activeAccent.copy(alpha = (0.26f + optics.accentGlow * 0.52f).coerceIn(0.22f, 0.85f))
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isLiving) 0.34f + 0.14f * capsuleBreath else 0.34f),
                activeAccent.copy(alpha = if (isLiving) 0.28f + 0.14f * capsuleBreath else 0.22f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (fullGlassActive) 12.dp else if (isLiving) 10.dp else 8.dp,
                shape = capsuleShape,
                clip = false,
                ambientColor = Color(0x55090B1A),
                spotColor = if (fullGlassActive || isLiving) activeAccent.copy(alpha = 0.30f) else Color(0x550B0F26)
            )
            .clip(capsuleShape)
            .onGloballyPositioned { coords ->
                capsulePositionInRoot = coords.positionInRoot()
            }
    ) {
        if (backdropLayer != null && (supportsHardwareBlur || fullGlassActive)) {
            val canvasModifier = if (fullGlassActive) {
                Modifier
                    .matchParentSize()
                    .liquidGlassOpticsLayer(
                        config = optics,
                        tintColor = baseGlassColor,
                        accentColor = activeAccent
                    )
            } else {
                Modifier
                    .matchParentSize()
                    .blur(radius = if (isLiving) 22.dp else 18.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            }
            Canvas(modifier = canvasModifier) {
                val layerSize = backdropLayer.size
                if (layerSize.width > 0 && layerSize.height > 0) {
                    val dx = backdropOffsetInRoot.x - capsulePositionInRoot.x
                    val dy = backdropOffsetInRoot.y - capsulePositionInRoot.y
                    withTransform({
                        translate(left = dx, top = dy)
                    }) {
                        drawLayer(backdropLayer)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(fillColor)
                .drawWithContent {
                    drawContent()
                    val sheenAlpha = if (fullGlassActive) {
                        (0.24f + optics.specularRim * 0.45f).coerceIn(0.16f, 0.78f)
                    } else {
                        (if (isLiving) 0.34f + 0.14f * capsuleBreath else 0.30f)
                    }
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = sheenAlpha),
                                activeAccent.copy(alpha = sheenAlpha * 0.65f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.10f, 1.5.dp.toPx()),
                        end = Offset(size.width * 0.90f, 1.5.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
                .border(
                    width = if (fullGlassActive) (1.0f + optics.specularRim * 0.55f).dp else 1.dp,
                    brush = borderBrush,
                    shape = capsuleShape
                )
        )

        content()
    }
}

/**
 * Circular Liquid Glass action button for the Hero Top Bar (keeps 48.dp touch target
 * and applies matching bottom-bar frost blur or full AGSL Shader refraction).
 */
@Composable
fun HeroLiquidGlassIconButton(
    onClick: () -> Unit,
    isDarkMode: Boolean,
    activeAccent: Color,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero,
    content: @Composable BoxScope.() -> Unit
) {
    val optics = LocalLiquidGlassOptics.current.clamped()
    val fullGlassActive = optics.isFullAppGlassEnabled
    val visualRadius = if (fullGlassActive) {
        (optics.cornerRadiusDp * 0.72f).coerceIn(12f, 22f).dp
    } else {
        21.dp
    }
    val visualShape = RoundedCornerShape(visualRadius)
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "heroBtnPressScale"
    )
    var buttonPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    val supportsHardwareBlur = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    val buttonConfig = remember(optics, visualRadius) {
        optics.copy(cornerRadiusDp = visualRadius.value)
    }
    val heroTintBase = if (isDarkMode) Color(0xFF101C28) else Color.White
    val hasLiveBlur = backdropLayer != null && supportsHardwareBlur
    val fillColor = when {
        fullGlassActive -> {
            if (isSelected) activeAccent.copy(alpha = if (isDarkMode) 0.26f else 0.22f)
            else heroTintBase.copy(alpha = (0.14f + optics.tintScrim * 0.38f).coerceIn(0.14f, 0.52f))
        }
        isSelected -> activeAccent.copy(alpha = if (isDarkMode) 0.28f else 0.18f)
        isDarkMode -> Color(0xFF151E30).copy(alpha = if (hasLiveBlur) 0.46f else 0.78f)
        else -> Color.White.copy(alpha = if (hasLiveBlur) 0.46f else 0.78f)
    }
    val borderBrush = if (fullGlassActive) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.36f + optics.specularRim * 0.60f).coerceIn(0.28f, 0.96f)),
                activeAccent.copy(alpha = (0.26f + optics.accentGlow * 0.52f).coerceIn(0.22f, 0.85f))
            )
        )
    } else if (isDarkMode) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isSelected) 0.48f else 0.24f),
                activeAccent.copy(alpha = if (isSelected) 0.42f else 0.18f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isSelected) 0.88f else 0.82f),
                activeAccent.copy(alpha = if (isSelected) 0.46f else 0.22f)
            )
        )
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(bounded = false, radius = 24.dp)
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(visualShape)
                .onGloballyPositioned { coords ->
                    buttonPositionInRoot = coords.positionInRoot()
                }
        ) {
            if (backdropLayer != null && (supportsHardwareBlur || fullGlassActive)) {
                val canvasModifier = if (fullGlassActive) {
                    Modifier
                        .matchParentSize()
                        .liquidGlassOpticsLayer(
                            config = buttonConfig,
                            tintColor = heroTintBase,
                            accentColor = activeAccent
                        )
                } else {
                    Modifier
                        .matchParentSize()
                        .blur(radius = 14.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                }
                Canvas(modifier = canvasModifier) {
                    val layerSize = backdropLayer.size
                    if (layerSize.width > 0 && layerSize.height > 0) {
                        val dx = backdropOffsetInRoot.x - buttonPositionInRoot.x
                        val dy = backdropOffsetInRoot.y - buttonPositionInRoot.y
                        withTransform({
                            translate(left = dx, top = dy)
                        }) {
                            drawLayer(backdropLayer)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(fillColor)
                    .drawWithContent {
                        drawContent()
                        val sheenAlpha = if (fullGlassActive) {
                            (0.22f + optics.specularRim * 0.45f).coerceIn(0.16f, 0.72f)
                        } else {
                            0.28f
                        }
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = sheenAlpha),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(size.width * 0.20f, 1.5.dp.toPx()),
                            end = Offset(size.width * 0.80f, 1.5.dp.toPx()),
                            strokeWidth = 1.4.dp.toPx()
                        )
                    }
                    .border(
                        width = if (fullGlassActive) (0.95f + optics.specularRim * 0.45f).dp else 1.dp,
                        brush = borderBrush,
                        shape = visualShape
                    )
            )
        }

        // Render icon + badge cleanly centered inside the 48.dp container so BadgedBox is never clipped
        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonnelHeroHeader(
    headerSubtitle: String,
    headerTitle: String,
    isDarkMode: Boolean,
    isFitToScreenEnabled: Boolean,
    currentLang: AppLanguage,
    isSearchActive: Boolean,
    notificationsCount: Int,
    maxContentWidth: Dp,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero,
    onToggleSearch: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val activeAccent = preset?.primary ?: Color(0xFF9E96F5)
    val isLiving = LocalLivingLuxuryMode.current

    val localDensity = LocalDensity.current
    val liveStatusBarTopPx = WindowInsets.statusBars.getTop(localDensity)
    val ignoringVisStatusBarTopPx = WindowInsets.statusBarsIgnoringVisibility.getTop(localDensity)
    val cutoutTopPx = WindowInsets.displayCutout.getTop(localDensity)
    var cachedStatusBarTopPx by remember { mutableIntStateOf(0) }
    val observedStatusBarTopPx = maxOf(liveStatusBarTopPx, ignoringVisStatusBarTopPx)
    if (observedStatusBarTopPx > cachedStatusBarTopPx) {
        cachedStatusBarTopPx = observedStatusBarTopPx
    }
    val preservedStatusBarTopDp = remember(
        observedStatusBarTopPx,
        cachedStatusBarTopPx,
        cutoutTopPx,
        isFitToScreenEnabled,
        localDensity
    ) {
        val fallbackTopPx = if (observedStatusBarTopPx == 0 && cachedStatusBarTopPx == 0 && isFitToScreenEnabled) {
            with(localDensity) { 24.dp.roundToPx() }
        } else {
            0
        }
        val effectiveTopPx = maxOf(observedStatusBarTopPx, cachedStatusBarTopPx, cutoutTopPx, fallbackTopPx)
        with(localDensity) { effectiveTopPx.toDp() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = preservedStatusBarTopDp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        HeroLiquidGlassCapsule(
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxWidth()
                .testTag("top_bar_glass_capsule"),
            isDarkMode = effectiveDark,
            activeAccent = activeAccent,
            isLiving = isLiving,
            backdropLayer = backdropLayer,
            backdropOffsetInRoot = backdropOffsetInRoot
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("personnel_hero_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(50.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = AppStrings.get("app_icon_desc", currentLang),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(
                            if (effectiveDark) Color.White else SlateTextPrimary
                        ),
                        modifier = Modifier.size(42.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headerSubtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerTitle,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HeroLiquidGlassIconButton(
                        onClick = onToggleSearch,
                        isDarkMode = effectiveDark,
                        activeAccent = activeAccent,
                        isSelected = isSearchActive,
                        backdropLayer = backdropLayer,
                        backdropOffsetInRoot = backdropOffsetInRoot,
                        modifier = Modifier.testTag("records_search_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = AppStrings.get("search_label", currentLang),
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    HeroLiquidGlassIconButton(
                        onClick = onOpenNotifications,
                        isDarkMode = effectiveDark,
                        activeAccent = if (notificationsCount > 0) RedDanger else activeAccent,
                        isSelected = false,
                        backdropLayer = backdropLayer,
                        backdropOffsetInRoot = backdropOffsetInRoot,
                        modifier = Modifier.testTag("records_notifications_button")
                    ) {
                        if (notificationsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = RedDanger,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (notificationsCount > 99) "99+" else "$notificationsCount",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = AppStrings.get("notifications_page_title", currentLang),
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = AppStrings.get("notifications_page_title", currentLang),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DirectoryCategoryItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isSelected: Boolean,
    val onClick: () -> Unit
)

@Composable
fun PersonnelCategoryQuickRow(
    selectedStatus: String,
    isMoreExpanded: Boolean,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    onSelectStatus: (String) -> Unit,
    onToggleMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF6B7280)
    val accentColor = if (effectiveDark) Color(0xFF818CF8) else DirectoryLavenderIconTint

    val categories = remember(selectedStatus, isMoreExpanded, currentLang) {
        listOf(
            DirectoryCategoryItem(
                key = "ALL",
                label = AppStrings.get("cat_all", currentLang),
                icon = Icons.Default.People,
                testTag = "records_quick_filter_ALL",
                isSelected = selectedStatus == "ALL" && !isMoreExpanded,
                onClick = { onSelectStatus("ALL") }
            ),
            DirectoryCategoryItem(
                key = "ON_DUTY",
                label = AppStrings.get("cat_on_duty", currentLang),
                icon = Icons.Default.Shield,
                testTag = "records_quick_filter_ON_DUTY",
                isSelected = selectedStatus == "ON_DUTY",
                onClick = { onSelectStatus("ON_DUTY") }
            ),
            DirectoryCategoryItem(
                key = "AT_HOME",
                label = AppStrings.get("cat_on_leave", currentLang),
                icon = Icons.Default.Home,
                testTag = "records_quick_filter_AT_HOME",
                isSelected = selectedStatus == "AT_HOME",
                onClick = { onSelectStatus("AT_HOME") }
            ),
            DirectoryCategoryItem(
                key = "MORE",
                label = AppStrings.get("cat_more", currentLang),
                icon = Icons.Default.GridView,
                testTag = "records_quick_filter_more",
                isSelected = isMoreExpanded || (selectedStatus != "ALL" && selectedStatus != "ON_DUTY" && selectedStatus != "AT_HOME"),
                onClick = onToggleMore
            )
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("records_quick_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        categories.forEach { cat ->
            val circleBg = when {
                cat.isSelected && effectiveDark -> Color(0xFF272B54)
                cat.isSelected -> Color(0xFFF0EEFE)
                effectiveDark -> Color(0xFF172135)
                else -> Color.White
            }
            val circleBorder = when {
                cat.isSelected -> BorderStroke(1.6.dp, accentColor.copy(alpha = 0.78f))
                effectiveDark -> BorderStroke(1.dp, Color(0xFF263550))
                else -> BorderStroke(1.dp, Color(0xFFECEEF6))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { cat.onClick() }
                    .padding(vertical = 4.dp)
                    .testTag(cat.testTag),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = circleBg,
                    border = circleBorder,
                    shadowElevation = if (effectiveDark) 0.dp else if (cat.isSelected) 4.dp else 2.dp,
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = cat.label,
                            tint = accentColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = cat.label,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (cat.isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (cat.isSelected) textPrimary else textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonnelGridCard(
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

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays

    data class GridStatusVisual(
        val color: Color,
        val icon: ImageVector
    )

    val visual = when {
        status == LeaveStatus.AT_HOME -> GridStatusVisual(
            color = if (effectiveDark) Color(0xFF38BDF8) else SkyLeaveBlue,
            icon = Icons.Default.Home
        )
        status == LeaveStatus.RETURNING_TODAY -> GridStatusVisual(
            color = AmberWarning,
            icon = Icons.Default.NotificationsActive
        )
        status == LeaveStatus.OVERDUE -> GridStatusVisual(
            color = RedDanger,
            icon = Icons.Default.Warning
        )
        status == LeaveStatus.ON_DUTY && isEligible -> GridStatusVisual(
            color = AmberWarning,
            icon = Icons.Default.Star
        )
        status == LeaveStatus.ON_DUTY -> GridStatusVisual(
            color = EmeraldSuccess,
            icon = Icons.Default.Shield
        )
        else -> GridStatusVisual(
            color = if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
            icon = Icons.Default.Schedule
        )
    }

    val localizedName = remember(personnel, currentLang) { personnel.getLocalizedName(currentLang) }
    val localizedRank = remember(personnel.rank, currentLang) { formatRank(personnel.rank, currentLang) }
    val daysBadgeText = remember(effectiveDaysSinceDuty) {
        if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
    }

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
            isHorizontalDragging -> 1.015f
            isSwipeArmed -> 0.98f
            holdProgress > 0.02f -> 0.985f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "gridCardPressScale"
    )

    val trashIconPopScale by animateFloatAsState(
        targetValue = if (isPastDeleteThreshold) 1.24f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "gridTrashIconPop"
    )

    val cardShape = RoundedCornerShape(18.dp)
    val cardBgColor = preset?.surfacePrimary ?: if (effectiveDark) Color(0xFF151E30) else Color.White
    val resolvedBorder = when {
        isSwipeArmed || isHorizontalDragging -> BorderStroke(1.5.dp, CoralRedAccent.copy(alpha = 0.85f))
        personnel.isPinned -> BorderStroke(1.4.dp, DirectoryLavenderPrimary.copy(alpha = 0.55f))
        effectiveDark -> BorderStroke(1.dp, Color(0xFF24324B))
        else -> BorderStroke(1.dp, Color(0xFFECEEF6))
    }

    val ctaLabel = when {
        !isReadOnly && status == LeaveStatus.ON_DUTY -> AppStrings.get("personnel_card_btn_leave", currentLang)
        !isReadOnly -> AppStrings.get("personnel_card_btn_manage", currentLang)
        else -> AppStrings.get("personnel_card_btn_view", currentLang)
    }
    val ctaPillColor = if (effectiveDark) DirectoryLavenderDark else DirectoryLavenderPrimary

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
                                    val exitX = dirSign * (cardWidthPx.coerceAtLeast(520f) * 1.18f)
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
                                        RedDanger.copy(alpha = 0.25f + 0.58f * ratio.coerceAtMost(1f)),
                                        CoralRedAccent.copy(alpha = 0.30f + 0.58f * ratio.coerceAtMost(1f))
                                    )
                                )
                            )
                        }
                        .padding(horizontal = 16.dp),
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
                            .background(Color.White.copy(alpha = if (isPastDeleteThreshold) 0.30f else 0.16f)),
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

        // Foreground Crisp Centered White Personnel Card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val x = currentOffsetX()
                    val safeWidth = cardWidthPx.coerceAtLeast(480f)
                    val dirSign = SwipeDeleteGestureHelper.expectedDirectionSign(latestLang)
                    val progress = ((x * dirSign) / safeWidth).coerceIn(0f, 1.2f)
                    translationX = x
                    rotationZ = (x / safeWidth) * 4.5f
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
                .then(
                    if (!effectiveDark) {
                        Modifier.shadow(
                            elevation = 2.dp,
                            shape = cardShape,
                            ambientColor = Color(0xFF1E293B).copy(alpha = 0.08f),
                            spotColor = Color(0xFF1E293B).copy(alpha = 0.08f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(cardShape)
                .background(cardBgColor)
                .border(resolvedBorder, cardShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetails()
                }
                .testTag("personnel_item_${personnel.id}")
        ) {
            // Top-end favorite/pin visual heart badge (strictly NO click action)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            ) {
                if (personnel.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = AppStrings.get("pinned_badge", currentLang),
                        tint = DirectoryLavenderPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .testTag("pinned_badge_${personnel.id}")
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = if (effectiveDark) Color(0xFF475569) else Color(0xFFCBD5E1),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Centered 64.dp Avatar Circle with Status Ring & Badge Dot
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    if (effectiveDark) Color(0xFF1F2A42) else Color(0xFFF3F4FA)
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = visual.color.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                                .testTag("personnel_days_counter_${personnel.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = daysBadgeText,
                                    fontSize = if (daysBadgeText.length > 3) 17.sp else 20.sp,
                                    lineHeight = 21.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = visual.color,
                                    maxLines = 1
                                )
                                Text(
                                    text = AppStrings.get("days", currentLang),
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    maxLines = 1
                                )
                            }
                        }

                        // Small status indicator badge on rim
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(cardBgColor)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(visual.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = visual.icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = localizedName,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = localizedRank,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 104.dp, minHeight = 48.dp)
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
                        color = ctaPillColor,
                        modifier = Modifier.defaultMinSize(minWidth = 104.dp, minHeight = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ctaLabel,
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
