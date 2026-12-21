package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalLiquidGlassOptics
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

internal val DirectoryLavenderPrimary = Color(0xFF7467C9)
internal val DirectoryLavenderDark = Color(0xFF6D62D6)
private val DirectoryLavenderIconTint = Color(0xFF6F63C8)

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
