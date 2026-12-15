package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuroraCyanTop
import com.example.ui.theme.AuroraPurpleBottom
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalLiquidGlassOptics
import com.example.ui.theme.LocalLivingLuxuryMode
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassOpticsLayer
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppNavPage {
    DASHBOARD,
    RECORDS,
    PERMANENCE,
    DATABASE,
    ANALYTICS,
    SETTINGS,
    NOTIFICATIONS
}

private data class DockTabSpec(
    val page: AppNavPage,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelKey: String,
    val testTag: String
)

private val dockTabs = listOf(
    DockTabSpec(AppNavPage.DASHBOARD, Icons.Filled.GridView, Icons.Outlined.GridView, "nav_dashboard", "bottom_nav_dashboard"),
    DockTabSpec(AppNavPage.RECORDS, Icons.Filled.Group, Icons.Outlined.Group, "nav_records", "bottom_nav_records"),
    DockTabSpec(AppNavPage.PERMANENCE, Icons.AutoMirrored.Filled.EventNote, Icons.AutoMirrored.Outlined.EventNote, "nav_permanence", "bottom_nav_permanence"),
    DockTabSpec(AppNavPage.DATABASE, Icons.AutoMirrored.Filled.FormatListBulleted, Icons.AutoMirrored.Filled.FormatListBulleted, "nav_database", "bottom_nav_database"),
    DockTabSpec(AppNavPage.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings", "bottom_nav_settings")
)

@Composable
fun AppBottomNavigationPanel(
    selectedPage: AppNavPage,
    onSelectPage: (AppNavPage) -> Unit,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    currentLang: AppLanguage,
    modifier: Modifier = Modifier,
    isReadOnly: Boolean = false,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val isLivingLuxury = LocalLivingLuxuryMode.current && animationsEnabled
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val activeAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

    val dockBreath = if (isLivingLuxury) {
        val inf = rememberInfiniteTransition(label = "livingDock")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dockBreath"
        )
        p
    } else 0f

    val visibleTabs = remember(isReadOnly) {
        if (isReadOnly) dockTabs.filter { it.page != AppNavPage.DATABASE } else dockTabs
    }
    val tabBounds = remember(isReadOnly) { mutableStateMapOf<AppNavPage, Pair<Float, Float>>() }

    val selectedTabKey = if (selectedPage == AppNavPage.NOTIFICATIONS || selectedPage == AppNavPage.ANALYTICS || (isReadOnly && selectedPage == AppNavPage.DATABASE)) null else selectedPage
    val targetBounds = selectedTabKey?.let { tabBounds[it] }
    val hasMeasuredBounds = targetBounds != null && targetBounds.second > 0f
    var hasSnappedInitialPill by remember(isRtl, isReadOnly) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(hasMeasuredBounds) {
        if (hasMeasuredBounds && !hasSnappedInitialPill) {
            hasSnappedInitialPill = true
        }
    }

    val pillAnimSpec: androidx.compose.animation.core.AnimationSpec<Float> = if (animationsEnabled && hasSnappedInitialPill) {
        spring(
            dampingRatio = if (isLivingLuxury) 0.78f else Spring.DampingRatioNoBouncy,
            stiffness = if (isLivingLuxury) 360f else 420f
        )
    } else {
        androidx.compose.animation.core.snap()
    }

    val lensX by animateFloatAsState(
        targetValue = targetBounds?.first ?: 0f,
        animationSpec = pillAnimSpec,
        label = "cleanNavPillX"
    )
    val lensWidth by animateFloatAsState(
        targetValue = targetBounds?.second ?: 0f,
        animationSpec = pillAnimSpec,
        label = "cleanNavPillWidth"
    )

    val optics = LocalLiquidGlassOptics.current.clamped()
    val fullGlassActive = optics.isFullAppGlassEnabled
    val capsuleDarkFill = Color(0xFF1D1E23)
    val activeWhitePill = Color.White
    val activeDarkIcon = Color(0xFF1D1E23)
    val inactiveLightIcon = Color(0xFFA2A6B4)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        if (fullGlassActive) {
            BottomDockFadeToBlurOverlay(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("bottom_dock_fade_to_blur"),
                isDarkMode = effectiveDark,
                backdropLayer = backdropLayer,
                backdropOffsetInRoot = backdropOffsetInRoot
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to (if (effectiveDark) Color(0xFF0F1117) else Color(0xFFF5F6FA)).copy(alpha = 0.72f),
                            1.0f to (if (effectiveDark) Color(0xFF0F1117) else Color(0xFFF5F6FA)).copy(alpha = 0.96f)
                        )
                    )
                    .testTag("bottom_dock_fade_to_blur")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (fullGlassActive) {
                LiquidGlassFloatingCapsule(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .height(66.dp)
                        .testTag("bottom_nav_panel"),
                    isDarkMode = true,
                    activeAccent = activeAccent,
                    isLiving = isLivingLuxury,
                    backdropLayer = backdropLayer,
                    backdropOffsetInRoot = backdropOffsetInRoot,
                    cornerRadiusOverride = 34.dp
                ) {
                    BottomDockCapsuleContent(
                        visibleTabs = visibleTabs,
                        selectedPage = selectedPage,
                        hasMeasuredBounds = hasMeasuredBounds,
                        lensX = lensX,
                        lensWidth = lensWidth,
                        pillColor = activeWhitePill,
                        activeIconTint = activeDarkIcon,
                        inactiveIconTint = Color.White.copy(alpha = 0.78f),
                        animationsEnabled = animationsEnabled,
                        isLivingLuxury = isLivingLuxury,
                        dockBreath = dockBreath,
                        currentLang = currentLang,
                        isRtl = isRtl,
                        tabBounds = tabBounds,
                        onSelectPage = { page ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(page)
                        }
                    )
                }
            } else {
                val dockShape = RoundedCornerShape(34.dp)
                Box(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .height(66.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = dockShape,
                            clip = false,
                            ambientColor = Color(0x33000000),
                            spotColor = Color(0x40000000)
                        )
                        .clip(dockShape)
                        .background(capsuleDarkFill)
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.08f),
                            shape = dockShape
                        )
                        .testTag("bottom_nav_panel")
                ) {
                    BottomDockCapsuleContent(
                        visibleTabs = visibleTabs,
                        selectedPage = selectedPage,
                        hasMeasuredBounds = hasMeasuredBounds,
                        lensX = lensX,
                        lensWidth = lensWidth,
                        pillColor = activeWhitePill,
                        activeIconTint = activeDarkIcon,
                        inactiveIconTint = inactiveLightIcon,
                        animationsEnabled = animationsEnabled,
                        isLivingLuxury = isLivingLuxury,
                        dockBreath = dockBreath,
                        currentLang = currentLang,
                        isRtl = isRtl,
                        tabBounds = tabBounds,
                        onSelectPage = { page ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(page)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDockCapsuleContent(
    visibleTabs: List<DockTabSpec>,
    selectedPage: AppNavPage,
    hasMeasuredBounds: Boolean,
    lensX: Float,
    lensWidth: Float,
    pillColor: Color,
    activeIconTint: Color,
    inactiveIconTint: Color,
    animationsEnabled: Boolean,
    isLivingLuxury: Boolean,
    dockBreath: Float,
    currentLang: AppLanguage,
    isRtl: Boolean,
    tabBounds: MutableMap<AppNavPage, Pair<Float, Float>>,
    onSelectPage: (AppNavPage) -> Unit
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 7.dp, vertical = 7.dp)
    ) {
        if (hasMeasuredBounds && lensWidth > 0f) {
            val lensWidthDp = with(density) { lensWidth.toDp() }
            val pillShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset(lensX.roundToInt(), 0) }
                    .width(lensWidthDp)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(pillColor)
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleTabs.forEach { tab ->
                val isSelected = selectedPage == tab.page
                BottomNavItem(
                    icon = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                    label = AppStrings.get(tab.labelKey, currentLang),
                    isSelected = isSelected,
                    badgeCount = 0,
                    activeColor = activeIconTint,
                    inactiveColor = inactiveIconTint,
                    animationsEnabled = animationsEnabled,
                    isLivingLuxury = isLivingLuxury,
                    dockBreath = dockBreath,
                    onClick = { onSelectPage(tab.page) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val rawX = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            val parentW = coords.parentLayoutCoordinates?.size?.width?.toFloat() ?: 0f
                            val startRelativeX = if (isRtl && parentW > 0f) {
                                (parentW - (rawX + w)).coerceAtLeast(0f)
                            } else {
                                rawX
                            }
                            val existing = tabBounds[tab.page]
                            if (existing == null || abs(existing.first - startRelativeX) > 0.5f || abs(existing.second - w) > 0.5f) {
                                tabBounds[tab.page] = startRelativeX to w
                            }
                        },
                    testTag = tab.testTag
                )
            }
        }
    }
}

/**
 * Clean frosted floating capsule bar with subtle optional Android 12+ backdrop blur
 * and neutral hairline border (zero chromatic tint wash or lens distortion).
 */
@Composable
fun LiquidGlassFloatingCapsule(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    activeAccent: Color,
    isLiving: Boolean = false,
    showBorder: Boolean = true,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero,
    cornerRadiusOverride: Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val optics = LocalLiquidGlassOptics.current.clamped()
    val fullGlassActive = optics.isFullAppGlassEnabled
    val capsuleRadiusDp = cornerRadiusOverride
        ?: if (fullGlassActive) optics.cornerRadiusDp.coerceIn(14f, 34f).dp else 24.dp
    val capsuleShape = RoundedCornerShape(capsuleRadiusDp)
    var capsulePositionInRoot by remember { mutableStateOf(Offset.Zero) }

    val supportsHardwareBlur = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    val hasLiveBlur = backdropLayer != null && supportsHardwareBlur
    val fillColor = if (fullGlassActive) {
        val baseTint = if (isDarkMode) Color(0xFF101C28) else Color.White
        baseTint.copy(alpha = (0.14f + optics.tintScrim * 0.42f).coerceIn(0.14f, 0.56f))
    } else if (isDarkMode) {
        Color(0xFF151E30).copy(alpha = if (hasLiveBlur) 0.46f else 0.94f)
    } else {
        Color.White.copy(alpha = if (hasLiveBlur) 0.52f else 0.94f)
    }

    val capsuleBreath = if (isLiving) {
        val inf = rememberInfiniteTransition(label = "livingCapsule")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "capsuleBreath"
        )
        p
    } else 0f

    val borderBrush = if (fullGlassActive) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.34f + optics.specularRim * 0.62f).coerceIn(0.25f, 0.98f)),
                activeAccent.copy(alpha = (0.24f + optics.accentGlow * 0.54f).coerceIn(0.20f, 0.82f))
            )
        )
    } else if (isDarkMode) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isLiving) 0.18f + 0.12f * capsuleBreath else 0.14f),
                if (isLiving) activeAccent.copy(alpha = 0.22f + 0.14f * capsuleBreath) else Color(0xFF24324B)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFF4F6FB),
                if (isLiving) activeAccent.copy(alpha = 0.18f + 0.12f * capsuleBreath) else Color(0xFFE7ECF5)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (fullGlassActive) 12.dp else if (isLiving) 10.dp else 8.dp,
                shape = capsuleShape,
                clip = false,
                ambientColor = if (isDarkMode) Color(0x66000000) else Color(0x140F172A),
                spotColor = if (fullGlassActive || isLiving) activeAccent.copy(alpha = 0.28f) else if (isDarkMode) Color(0x77000000) else Color(0x164F46E5)
            )
            .clip(capsuleShape)
            .onGloballyPositioned { coords ->
                capsulePositionInRoot = coords.positionInRoot()
            }
    ) {
        if (backdropLayer != null && (supportsHardwareBlur || fullGlassActive)) {
            val backdropTint = if (isDarkMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
            val canvasModifier = if (fullGlassActive) {
                Modifier
                    .matchParentSize()
                    .liquidGlassOpticsLayer(
                        config = optics,
                        tintColor = backdropTint,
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
                .then(
                    if (isLiving || fullGlassActive) {
                        Modifier.drawWithContent {
                            drawContent()
                            val sheenAlpha = if (fullGlassActive) {
                                (0.20f + optics.specularRim * 0.45f).coerceIn(0.12f, 0.72f)
                            } else {
                                (if (isDarkMode) 0.14f else 0.36f) * (0.55f + 0.45f * capsuleBreath)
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
                                start = Offset(size.width * 0.12f, 1.5.dp.toPx()),
                                end = Offset(size.width * 0.88f, 1.5.dp.toPx()),
                                strokeWidth = 1.6.dp.toPx()
                            )
                        }
                    } else Modifier
                )
                .then(
                    if (showBorder) {
                        Modifier.border(
                            if (fullGlassActive) (1.0f + optics.specularRim * 0.55f).dp else if (isLiving) 1.2.dp else 1.dp,
                            borderBrush,
                            capsuleShape
                        )
                    } else {
                        Modifier
                    }
                )
        )

        content()
    }
}

private enum class FadeBlurEdge {
    TOP,
    BOTTOM
}

@Composable
fun TopBarFadeToBlurOverlay(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero
) {
    EdgeFadeToBlurOverlay(
        edge = FadeBlurEdge.TOP,
        modifier = modifier,
        isDarkMode = isDarkMode,
        backdropLayer = backdropLayer,
        backdropOffsetInRoot = backdropOffsetInRoot
    )
}

@Composable
fun BottomDockFadeToBlurOverlay(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero
) {
    EdgeFadeToBlurOverlay(
        edge = FadeBlurEdge.BOTTOM,
        modifier = modifier,
        isDarkMode = isDarkMode,
        backdropLayer = backdropLayer,
        backdropOffsetInRoot = backdropOffsetInRoot
    )
}

@Composable
private fun EdgeFadeToBlurOverlay(
    edge: FadeBlurEdge,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    backdropLayer: GraphicsLayer? = null,
    backdropOffsetInRoot: Offset = Offset.Zero
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val mistColor = when (edge) {
        FadeBlurEdge.TOP -> preset?.backgroundTop ?: if (effectiveDark) Color(0xFF0B1220) else AuroraCyanTop
        FadeBlurEdge.BOTTOM -> preset?.backgroundBottom ?: if (effectiveDark) Color(0xFF111B2E) else AuroraPurpleBottom
    }

    var overlayPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    val supportsHardwareBlur = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    val blurFadeMask = remember(edge) {
        if (edge == FadeBlurEdge.TOP) {
            Brush.verticalGradient(
                0.00f to Color.Black,
                0.42f to Color.Black.copy(alpha = 0.92f),
                0.72f to Color.Black.copy(alpha = 0.48f),
                1.00f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.28f to Color.Black.copy(alpha = 0.48f),
                0.58f to Color.Black.copy(alpha = 0.92f),
                1.00f to Color.Black
            )
        }
    }

    val atmosphericVeil = remember(edge, mistColor, effectiveDark, supportsHardwareBlur) {
        val peakAlpha = if (supportsHardwareBlur) {
            if (effectiveDark) 0.34f else 0.28f
        } else {
            if (effectiveDark) 0.72f else 0.68f
        }
        val midAlpha = if (supportsHardwareBlur) {
            if (effectiveDark) 0.14f else 0.11f
        } else {
            if (effectiveDark) 0.38f else 0.34f
        }
        if (edge == FadeBlurEdge.TOP) {
            Brush.verticalGradient(
                0.00f to mistColor.copy(alpha = peakAlpha),
                0.45f to mistColor.copy(alpha = midAlpha),
                1.00f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.55f to mistColor.copy(alpha = midAlpha),
                1.00f to mistColor.copy(alpha = peakAlpha)
            )
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { coords ->
                overlayPositionInRoot = coords.positionInRoot()
            }
    ) {
        if (backdropLayer != null && supportsHardwareBlur) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = blurFadeMask,
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(radius = 20.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                ) {
                    val layerSize = backdropLayer.size
                    if (layerSize.width > 0 && layerSize.height > 0) {
                        val dx = backdropOffsetInRoot.x - overlayPositionInRoot.x
                        val dy = backdropOffsetInRoot.y - overlayPositionInRoot.y
                        withTransform({
                            translate(left = dx, top = dy)
                        }) {
                            drawLayer(backdropLayer)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(atmosphericVeil)
        )
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    badgeCount: Int,
    activeColor: Color,
    inactiveColor: Color,
    animationsEnabled: Boolean,
    isLivingLuxury: Boolean = false,
    dockBreath: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val itemColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        animationSpec = if (animationsEnabled) tween(180, easing = FastOutSlowInEasing) else tween(0),
        label = "navColor"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val baseScale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else if (isSelected && isLivingLuxury) 1.04f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(
                dampingRatio = if (isLivingLuxury) 0.72f else Spring.DampingRatioNoBouncy,
                stiffness = 420f
            )
        } else tween(0),
        label = "navScale"
    )
    val livingIconScale = if (isSelected && isLivingLuxury && !isPressed) {
        1f + 0.045f * dockBreath
    } else 1f

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = baseScale
                scaleY = baseScale
            }
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = RedDanger,
                        contentColor = Color.White
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else "$badgeCount",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = itemColor,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = livingIconScale
                            scaleY = livingIconScale
                        }
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = itemColor,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = livingIconScale
                        scaleY = livingIconScale
                    }
            )
        }
    }
}
