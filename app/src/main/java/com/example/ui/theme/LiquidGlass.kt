package com.example.ui.theme

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.LiquidGlassOpticsConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object LiquidGlassDefaults {
    val CardShape = RoundedCornerShape(20.dp)
    val SmallShape = RoundedCornerShape(14.dp)
    val DialogShape = RoundedCornerShape(24.dp)
}

/**
 * Clean, calm ambient canvas background:
 * Smooth gradient tinted subtly by the active ThemePreset with one very soft top highlight
 * (zero distracting moving orbs, bokeh confetti, or heavy animations).
 */
@Composable
fun DynamicAuroraBackground(
    isDark: Boolean = false,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val optics = LocalLiquidGlassOptics.current
    val fullGlassActive = optics.isFullAppGlassEnabled
    val isLivingLuxury = (LocalLivingLuxuryMode.current || fullGlassActive) && animationsEnabled

    val breathPhase: Float
    val driftAngle: Float
    if (isLivingLuxury) {
        val infiniteTransition = rememberInfiniteTransition(label = "livingLuxuryAurora")
        val breath by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "auroraBreath"
        )
        val drift by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraDrift"
        )
        breathPhase = breath
        driftAngle = drift
    } else {
        breathPhase = 0f
        driftAngle = 0f
    }

    val staticBrush = remember(effectiveDark, preset?.id) {
        if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    preset.backgroundTop,
                    preset.backgroundMid,
                    preset.backgroundBottom
                )
            )
        } else if (effectiveDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF0A141A),
                    Color(0xFF0E1A22),
                    Color(0xFF12212B)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    AuroraCyanTop,
                    AuroraWhiteMid,
                    AuroraPurpleBottom
                )
            )
        }
    }

    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: if (effectiveDark) SkyLeaveBlue else TealPrimary
    val tertiaryAccent = preset?.tertiary ?: if (effectiveDark) Color(0xFF38BDF8) else Color(0xFF14B8A6)

    val glassBoost = if (fullGlassActive) 2.15f else 1f
    val topAlphaMultiplier = (if (isLivingLuxury) 1f + 0.58f * breathPhase else 1f) * glassBoost
    val bottomAlphaMultiplier = (if (isLivingLuxury) 1f + 0.55f * (1f - breathPhase) else 1f) * glassBoost

    val topGlow = listOf(
        primaryAccent.copy(alpha = ((if (effectiveDark) 0.10f else 0.068f) * topAlphaMultiplier).coerceAtMost(0.42f)),
        Color.Transparent
    )
    val bottomGlow = listOf(
        secondaryAccent.copy(alpha = ((if (effectiveDark) 0.085f else 0.050f) * bottomAlphaMultiplier).coerceAtMost(0.38f)),
        Color.Transparent
    )
    val midVeilGlow = if (isLivingLuxury || fullGlassActive) {
        listOf(
            tertiaryAccent.copy(
                alpha = ((if (effectiveDark) 0.085f else 0.052f) * (0.65f + 0.35f * breathPhase) * glassBoost)
                    .coerceAtMost(0.34f)
            ),
            Color.Transparent
        )
    } else null

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(brush = staticBrush)
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val baseRadius = (sqrt(w * h) * 0.7f).coerceAtLeast(1f)
            val topX = if (isLivingLuxury) w * (0.16f + 0.09f * cos(driftAngle)) else w * 0.15f
            val topY = if (isLivingLuxury) h * (0.08f + 0.05f * sin(driftAngle)) else h * 0.06f
            val topR = baseRadius * (if (isLivingLuxury) 0.96f + 0.18f * breathPhase else 1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = topGlow,
                    center = Offset(topX, topY),
                    radius = topR
                ),
                center = Offset(topX, topY),
                radius = topR
            )

            val botX = if (isLivingLuxury) w * (0.84f - 0.09f * cos(driftAngle * 0.85f)) else w * 0.88f
            val botY = if (isLivingLuxury) h * (0.82f + 0.06f * sin(driftAngle * 1.1f)) else h * 0.85f
            val botR = baseRadius * (if (isLivingLuxury) 0.85f + 0.16f * (1f - breathPhase) else 0.85f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = bottomGlow,
                    center = Offset(botX, botY),
                    radius = botR
                ),
                center = Offset(botX, botY),
                radius = botR
            )

            if (midVeilGlow != null) {
                val midX = w * (0.50f + 0.14f * sin(driftAngle))
                val midY = h * (0.44f + 0.07f * cos(driftAngle))
                val midR = baseRadius * (0.66f + 0.10f * breathPhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = midVeilGlow,
                        center = Offset(midX, midY),
                        radius = midR
                    ),
                    center = Offset(midX, midY),
                    radius = midR
                )
            }
        }
    }
}

/**
 * Frosted glassmorphic card container with translucent fill, luminous top specular highlight,
 * and soft neutral shadow. Adapts cleanly to ThemePreset, Living Breathing Luxury, and Light/Dark modes.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = LiquidGlassDefaults.CardShape,
    elevation: Dp = 4.dp,
    borderAlpha: Float = 0.9f,
    isDark: Boolean = false,
    cornerRadius: Dp = 20.dp
): Modifier {
    val preset = LocalThemePreset.current
    val optics = LocalLiquidGlassOptics.current.clamped()
    val effectiveDark = preset?.isDark ?: isDark
    val fullGlassActive = optics.isFullAppGlassEnabled
    val isLivingLuxury = LocalLivingLuxuryMode.current && LocalAnimationsEnabled.current
    val accent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondary = preset?.secondary ?: RoyalBlueAccent

    if (fullGlassActive) {
        val dynamicCorner = optics.cornerRadiusDp.dp
        val dynamicShape = if (shape is RoundedCornerShape) RoundedCornerShape(dynamicCorner) else shape
        val glassBorderBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.34f + optics.specularRim * 0.62f).coerceIn(0.25f, 0.98f)),
                accent.copy(alpha = (0.22f + optics.accentGlow * 0.52f).coerceIn(0.18f, 0.78f))
            )
        )
        val glassAmbient = if (effectiveDark) Color(0x66000000) else Color(0x180F172A)
        val glassSpot = accent.copy(alpha = (0.14f + optics.accentGlow * 0.24f).coerceIn(0.12f, 0.42f))
        return this
            .shadow(
                elevation = (elevation + (optics.blurIntensity * 0.14f).dp).coerceAtMost(10.dp),
                shape = dynamicShape,
                clip = false,
                ambientColor = glassAmbient,
                spotColor = glassSpot
            )
            .clip(dynamicShape)
            .agslOpticalGlassSurface(
                config = optics,
                cornerRadius = dynamicCorner,
                isDark = effectiveDark,
                accentColor = accent,
                secondaryColor = secondary,
                minSurfaceAlpha = if (effectiveDark) 0.34f else 0.38f,
                maxSurfaceAlpha = if (effectiveDark) 0.72f else 0.78f
            )
            .border(
                BorderStroke((0.9f + optics.specularRim * 0.55f).dp, glassBorderBrush),
                dynamicShape
            )
    }

    val breathPhase = if (isLivingLuxury) {
        val transition = rememberInfiniteTransition(label = "livingGlassCard")
        val breath by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glassCardBreath"
        )
        breath
    } else 0f

    val fillBrush = remember(effectiveDark, preset?.id) {
        if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    preset.surfacePrimary.copy(alpha = if (effectiveDark) 0.86f else 0.88f),
                    preset.surfacePrimary.copy(alpha = if (effectiveDark) 0.78f else 0.78f)
                )
            )
        } else if (effectiveDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xD9152430),
                    Color(0xC9101C26)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xEBFFFFFF),
                    Color(0xD4F8FCFB)
                )
            )
        }
    }

    val topBorderAlpha = if (isLivingLuxury) {
        if (effectiveDark) (0.20f + 0.14f * breathPhase) * borderAlpha else 0.94f + 0.06f * breathPhase
    } else {
        if (effectiveDark) 0.18f * borderAlpha else 0.95f
    }

    val borderBrush = if (preset != null) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = topBorderAlpha.coerceIn(0f, 1f)),
                if (isLivingLuxury) {
                    accent.copy(alpha = 0.24f + 0.16f * breathPhase)
                } else {
                    preset.borderAccent.copy(alpha = (0.34f * borderAlpha).coerceIn(0.14f, 0.50f))
                }
            )
        )
    } else if (effectiveDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = topBorderAlpha.coerceIn(0f, 1f)),
                if (isLivingLuxury) accent.copy(alpha = 0.18f + 0.14f * breathPhase) else Color(0xFF233645)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = topBorderAlpha.coerceIn(0f, 1f)),
                if (isLivingLuxury) accent.copy(alpha = 0.18f + 0.12f * breathPhase) else Color(0xFFD5E3E2)
            )
        )
    }

    val ambientShadow = if (effectiveDark) Color(0x55000000) else Color(0x120F172A)
    val spotShadow = if (effectiveDark) Color(0x66000000) else Color(0x180D9488)

    val sheenModifier = if (isLivingLuxury) {
        Modifier.drawWithContent {
            drawContent()
            val sheenAlpha = (if (effectiveDark) 0.12f else 0.34f) * (0.55f + 0.45f * breathPhase)
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = sheenAlpha),
                        accent.copy(alpha = sheenAlpha * 0.65f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.10f, 1.5.dp.toPx()),
                end = Offset(size.width * 0.90f, 1.5.dp.toPx()),
                strokeWidth = 1.6.dp.toPx()
            )
        }
    } else Modifier

    return this
        .shadow(
            elevation = elevation.coerceAtMost(6.dp),
            shape = shape,
            clip = false,
            ambientColor = ambientShadow,
            spotColor = spotShadow
        )
        .clip(shape)
        .background(fillBrush)
        .then(sheenModifier)
        .border(BorderStroke(if (isLivingLuxury) 1.15.dp else 1.dp, borderBrush), shape)
}

@Composable
fun Modifier.liquidGlassInteractive(
    shape: Shape = LiquidGlassDefaults.SmallShape,
    isDark: Boolean = false,
    glowColor: Color = VibrantCyan,
    cornerRadius: Dp = 14.dp
): Modifier {
    val preset = LocalThemePreset.current
    val optics = LocalLiquidGlassOptics.current.clamped()
    val effectiveDark = preset?.isDark ?: isDark

    if (optics.isFullAppGlassEnabled) {
        val scaledCorner = (optics.cornerRadiusDp * 0.65f).coerceIn(10f, 24f).dp
        val dynamicShape = if (shape is RoundedCornerShape) RoundedCornerShape(scaledCorner) else shape
        val borderBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.30f + optics.specularRim * 0.62f).coerceIn(0.24f, 0.96f)),
                glowColor.copy(alpha = (0.20f + optics.accentGlow * 0.48f).coerceIn(0.16f, 0.72f))
            )
        )
        return this
            .clip(dynamicShape)
            .agslOpticalGlassSurface(
                config = optics,
                cornerRadius = scaledCorner,
                isDark = effectiveDark,
                accentColor = glowColor,
                secondaryColor = preset?.secondary ?: RoyalBlueAccent,
                minSurfaceAlpha = if (effectiveDark) 0.30f else 0.34f,
                maxSurfaceAlpha = if (effectiveDark) 0.66f else 0.74f
            )
            .border(BorderStroke((0.85f + optics.specularRim * 0.45f).dp, borderBrush), dynamicShape)
    }

    val bg = preset?.surfacePrimary?.copy(alpha = if (effectiveDark) 0.84f else 0.86f)
        ?: if (effectiveDark) Color(0xD4162531) else Color(0xDCFFFFFF)
    val borderBrush = if (effectiveDark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color(0xFF273A4A)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color(0xFFD6E4E3)))
    }

    return this
        .clip(shape)
        .background(bg)
        .border(BorderStroke(1.dp, borderBrush), shape)
}

/**
 * Enables Android 12+ gentle blur-behind + subtle dim on Compose Dialog windows
 * while safely no-oping on older SDKs or Robolectric test environments.
 */
@Composable
fun SyncDialogLiquidGlassWindow(
    dimAmount: Float = 0.36f,
    blurRadiusPx: Int = 28
) {
    val optics = LocalLiquidGlassOptics.current.clamped()
    val effectiveBlurPx = if (optics.isFullAppGlassEnabled) {
        (optics.blurIntensity * 1.6f).toInt().coerceIn(10, 64)
    } else {
        blurRadiusPx
    }
    val view = LocalView.current
    DisposableEffect(view, dimAmount, effectiveBlurPx) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        if (dialogWindow != null) {
            runCatching {
                dialogWindow.setDimAmount(dimAmount)
                val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
                if (!isRobolectric && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val params = dialogWindow.attributes
                    params.blurBehindRadius = effectiveBlurPx
                    dialogWindow.attributes = params
                }
            }
        }
        onDispose { }
    }
}

/**
 * Clean frosted dialog shell with subtle translucent glass tint and specular edge highlight.
 */
@Composable
fun Modifier.liquidGlassDialogShell(
    shape: Shape = LiquidGlassDefaults.DialogShape,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 12.dp,
    isDark: Boolean = false,
    primaryAccent: Color = CyanGlow,
    secondaryAccent: Color = RoyalBlueAccent,
    minOpacity: Float = 0.955f
): Modifier {
    val preset = LocalThemePreset.current
    val optics = LocalLiquidGlassOptics.current.clamped()
    val effectiveDark = preset?.isDark ?: isDark
    val guaranteedOpacity = minOpacity.coerceIn(0.95f, 0.99f)

    if (optics.isFullAppGlassEnabled) {
        val dynamicCorner = optics.cornerRadiusDp.dp
        val dynamicShape = if (shape is RoundedCornerShape) RoundedCornerShape(dynamicCorner) else shape
        val glassBorder = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.40f + optics.specularRim * 0.56f).coerceIn(0.32f, 0.98f)),
                primaryAccent.copy(alpha = (0.28f + optics.accentGlow * 0.48f).coerceIn(0.22f, 0.82f))
            )
        )
        return this
            .shadow(
                elevation = (elevation + 2.dp).coerceAtMost(18.dp),
                shape = dynamicShape,
                clip = false,
                ambientColor = if (effectiveDark) Color(0x88000000) else Color(0x220F172A),
                spotColor = primaryAccent.copy(alpha = (0.18f + optics.accentGlow * 0.28f).coerceIn(0.16f, 0.48f))
            )
            .clip(dynamicShape)
            .agslOpticalGlassSurface(
                config = optics,
                cornerRadius = dynamicCorner,
                isDark = effectiveDark,
                accentColor = primaryAccent,
                secondaryColor = secondaryAccent,
                minSurfaceAlpha = guaranteedOpacity,
                maxSurfaceAlpha = (guaranteedOpacity + 0.03f).coerceAtMost(0.995f)
            )
            .border(BorderStroke((1.0f + optics.specularRim * 0.5f).dp, glassBorder), dynamicShape)
    }

    val bgColor = remember(effectiveDark, preset?.id, guaranteedOpacity) {
        preset?.surfacePrimary?.copy(alpha = guaranteedOpacity)
            ?: if (effectiveDark) Color(0xFF13202B).copy(alpha = guaranteedOpacity) else Color.White.copy(alpha = guaranteedOpacity)
    }

    val borderBrush = remember(effectiveDark, preset?.id) {
        if (preset != null) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (effectiveDark) 0.18f else 0.9f),
                    preset.borderAccent.copy(alpha = 0.35f)
                )
            )
        } else if (effectiveDark) {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color(0xFF283B4A)))
        } else {
            Brush.verticalGradient(listOf(Color.White, Color(0xFFD5E3E2)))
        }
    }

    return this
        .shadow(
            elevation = elevation.coerceAtMost(14.dp),
            shape = shape,
            clip = false,
            ambientColor = if (effectiveDark) Color(0x88000000) else Color(0x220F172A),
            spotColor = if (effectiveDark) Color(0x88000000) else Color(0x240D9488)
        )
        .clip(shape)
        .background(bgColor)
        .border(BorderStroke(1.dp, borderBrush), shape)
}

/**
 * Frosted inner container / tile / pill surface with restrained tonal tint and specular hairline border.
 */
@Composable
fun Modifier.liquidGlassPanel(
    shape: Shape = LiquidGlassDefaults.SmallShape,
    cornerRadius: Dp = 14.dp,
    isDark: Boolean = false,
    accent: Color = VibrantCyan,
    secondaryAccent: Color = RoyalBlueAccent,
    isSelected: Boolean = false,
    softTintWhenSelected: Boolean = true,
    borderWidth: Dp = if (isSelected) 1.2.dp else 1.dp
): Modifier {
    val preset = LocalThemePreset.current
    val optics = LocalLiquidGlassOptics.current.clamped()
    val effectiveDark = preset?.isDark ?: isDark

    if (optics.isFullAppGlassEnabled) {
        val scaledCorner = if (cornerRadius >= 40.dp) {
            cornerRadius
        } else {
            (optics.cornerRadiusDp * 0.62f).coerceIn(10f, 26f).dp
        }
        val dynamicShape = if (shape is RoundedCornerShape && cornerRadius < 40.dp) {
            RoundedCornerShape(scaledCorner)
        } else {
            shape
        }
        val effectiveBorderColor = when {
            isSelected && !softTintWhenSelected -> accent
            isSelected -> accent.copy(alpha = (0.45f + optics.accentGlow * 0.40f).coerceIn(0.40f, 0.90f))
            else -> Color.White.copy(alpha = (0.24f + optics.specularRim * 0.50f).coerceIn(0.18f, 0.85f))
        }
        return this
            .clip(dynamicShape)
            .then(
                if (isSelected && !softTintWhenSelected) {
                    Modifier.background(accent.copy(alpha = 0.86f))
                } else {
                    Modifier.agslOpticalGlassSurface(
                        config = optics,
                        cornerRadius = scaledCorner,
                        isDark = effectiveDark,
                        accentColor = if (isSelected) accent else (preset?.primary ?: accent),
                        secondaryColor = secondaryAccent,
                        minSurfaceAlpha = if (isSelected) (if (effectiveDark) 0.24f else 0.18f) else (if (effectiveDark) 0.26f else 0.30f),
                        maxSurfaceAlpha = if (effectiveDark) 0.62f else 0.68f,
                        selectedTintBoost = isSelected
                    )
                }
            )
            .border(BorderStroke(borderWidth, effectiveBorderColor), dynamicShape)
    }

    val borderColor = remember(effectiveDark, accent, isSelected, softTintWhenSelected) {
        when {
            isSelected && !softTintWhenSelected -> accent
            isSelected -> accent.copy(alpha = if (effectiveDark) 0.55f else 0.42f)
            effectiveDark -> Color(0xFF253746)
            else -> Color(0xFFD9E6E5)
        }
    }

    return this
        .clip(shape)
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)
            val fillColor = when {
                isSelected && !softTintWhenSelected -> accent
                isSelected -> accent.copy(alpha = if (effectiveDark) 0.18f else 0.11f)
                effectiveDark -> Color(0xBF172633)
                else -> Color(0xCCF6FBFB)
            }
            drawRoundRect(color = fillColor, cornerRadius = cr)
        }
        .border(BorderStroke(borderWidth, borderColor), shape)
}

private const val LIQUID_GLASS_SURFACE_AGSL = """
    uniform float2 uSize;
    uniform float uCornerRadius;
    uniform float uEdgeFalloff;
    uniform float uLensZoom;
    uniform float uRefraction;
    uniform float uRefractionCurve;
    uniform float uDispersion;
    uniform float uSpecularRim;
    uniform float uTintScrim;
    uniform float uAccentGlow;
    uniform float4 uTintColor;
    uniform float4 uAccentColor;
    uniform float4 uSecondaryAccent;
    uniform float uBaseAlpha;

    half4 main(float2 fragCoord) {
        float2 halfSize = max(0.5 * uSize, float2(1.0));
        float2 centered = fragCoord - halfSize;
        float maxCorner = max(min(halfSize.x, halfSize.y) - 1.0, 1.0);
        float radius = clamp(uCornerRadius, 1.0, maxCorner);

        float2 boxInner = halfSize - float2(radius);
        float2 d = abs(centered) - boxInner;
        float2 posD = max(d, float2(0.0));
        float posLen = length(posD);
        float sdf = posLen + min(max(d.x, d.y), 0.0) - radius;

        float distInside = max(-sdf, 0.0);
        float minDim = max(min(uSize.x, uSize.y), 2.0);
        float falloffWidth = max(minDim * clamp(uEdgeFalloff, 0.05, 0.75), 2.0);
        float edgeFactor = clamp(1.0 - (distInside / falloffWidth), 0.0, 1.0);
        float curvedEdge = pow(edgeFactor, max(uRefractionCurve, 0.25));

        float2 sx = float2(centered.x >= 0.0 ? 1.0 : -1.0, centered.y >= 0.0 ? 1.0 : -1.0);
        float2 axisNormal = (d.x > d.y) ? float2(sx.x, 0.0) : float2(0.0, sx.y);
        float2 edgeNormal = (posLen > 0.001) ? (sx * (posD / posLen)) : axisNormal;

        float2 normPos = centered / max(halfSize, float2(1.0));
        float radialLens = clamp(dot(normPos, normPos), 0.0, 1.5);
        float zoomSheen = (clamp(uLensZoom, 0.90, 1.15) - 1.0) * 1.8;

        float diagWave = 0.5 + 0.5 * dot(edgeNormal, normalize(float2(-0.65, -0.76)));
        float refractStrength = uRefraction * curvedEdge * (0.32 + 0.68 * diagWave);

        // Chromatic RGB dispersion split along curved optical edge normal
        float disp = uDispersion * curvedEdge;
        float prismAngle = atan(edgeNormal.y, edgeNormal.x);
        half3 prismShift = half3(
            0.55 + 0.45 * sin(prismAngle + 0.4),
            0.48 + 0.40 * sin(prismAngle + 2.4),
            0.60 + 0.45 * sin(prismAngle + 4.3)
        ) * half(disp * 1.35);

        half3 baseCol = mix(uTintColor.rgb, uAccentColor.rgb, half(clamp(0.06 + uAccentGlow * 0.14 + radialLens * abs(zoomSheen), 0.0, 0.45)));
        half3 secondaryMix = mix(baseCol, half3(uSecondaryAccent.rgb), half(curvedEdge * uRefraction * 0.24));
        half3 refracted = secondaryMix + half3(1.0, 1.0, 1.0) * half(refractStrength * 0.34) + prismShift;

        float glowMask = pow(edgeFactor, 1.35) * uAccentGlow * 0.42;
        refracted += half3(uAccentColor.rgb) * half(glowMask);

        float rimBand = smoothstep(3.5, 0.0, distInside);
        float topBias = clamp(0.68 - (centered.y / max(uSize.y, 1.0)), 0.12, 1.0);
        refracted += half3(1.0, 1.0, 1.0) * half(rimBand * topBias * uSpecularRim * 0.68);

        float edgeAlphaBoost = curvedEdge * (0.14 + uRefraction * 0.12 + uSpecularRim * 0.08);
        float outAlpha = clamp(uBaseAlpha + edgeAlphaBoost, 0.18, 0.99);

        return half4(clamp(refracted, half3(0.0), half3(1.0)) * half(outAlpha), half(outAlpha));
    }
"""

@Composable
fun Modifier.agslOpticalGlassSurface(
    config: LiquidGlassOpticsConfig,
    cornerRadius: Dp,
    isDark: Boolean,
    accentColor: Color,
    secondaryColor: Color = RoyalBlueAccent,
    minSurfaceAlpha: Float = if (isDark) 0.34f else 0.38f,
    maxSurfaceAlpha: Float = if (isDark) 0.72f else 0.78f,
    selectedTintBoost: Boolean = false
): Modifier {
    val preset = LocalThemePreset.current
    val clamped = config.clamped()
    val tintBase = if (selectedTintBoost) {
        accentColor
    } else {
        preset?.surfacePrimary ?: if (isDark) Color(0xFF101C28) else Color(0xFFF6FCFC)
    }
    val tintFraction = (clamped.tintScrim / 0.75f).coerceIn(0f, 1f)
    val baseAlpha = (minSurfaceAlpha + (maxSurfaceAlpha - minSurfaceAlpha) * tintFraction).coerceIn(0.16f, 0.99f)

    if (supportsAgslRuntimeShader() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val surfaceShader = remember {
            runCatching { RuntimeShader(LIQUID_GLASS_SURFACE_AGSL) }.getOrNull()
        }
        val surfaceBrush = remember(surfaceShader) {
            surfaceShader?.let { ShaderBrush(it) }
        }
        if (surfaceShader != null && surfaceBrush != null) {
            return this.drawBehind {
                if (size.width > 1f && size.height > 1f) {
                    val rPx = cornerRadius.toPx().coerceAtLeast(1f)
                    surfaceShader.setFloatUniform("uSize", size.width, size.height)
                    surfaceShader.setFloatUniform("uCornerRadius", rPx)
                    surfaceShader.setFloatUniform("uEdgeFalloff", clamped.edgeFalloff)
                    surfaceShader.setFloatUniform("uLensZoom", clamped.lensZoom)
                    surfaceShader.setFloatUniform("uRefraction", clamped.refraction)
                    surfaceShader.setFloatUniform("uRefractionCurve", clamped.refractionCurve)
                    surfaceShader.setFloatUniform("uDispersion", clamped.dispersion)
                    surfaceShader.setFloatUniform("uSpecularRim", clamped.specularRim)
                    surfaceShader.setFloatUniform("uTintScrim", clamped.tintScrim)
                    surfaceShader.setFloatUniform("uAccentGlow", clamped.accentGlow)
                    surfaceShader.setFloatUniform("uTintColor", tintBase.red, tintBase.green, tintBase.blue, 1f)
                    surfaceShader.setFloatUniform("uAccentColor", accentColor.red, accentColor.green, accentColor.blue, 1f)
                    surfaceShader.setFloatUniform("uSecondaryAccent", secondaryColor.red, secondaryColor.green, secondaryColor.blue, 1f)
                    surfaceShader.setFloatUniform("uBaseAlpha", baseAlpha)
                    drawRoundRect(
                        brush = surfaceBrush,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                }
            }
        }
    }

    return this.drawBehind {
        if (size.width > 1f && size.height > 1f) {
            val rPx = cornerRadius.toPx().coerceAtLeast(1f)
            val cr = CornerRadius(rPx, rPx)
            val fallbackTop = tintBase.copy(alpha = (baseAlpha + 0.02f).coerceIn(minSurfaceAlpha, 0.99f))
            val fallbackBot = tintBase.copy(alpha = baseAlpha.coerceIn(minSurfaceAlpha, 0.985f))
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(fallbackTop, fallbackBot)),
                cornerRadius = cr
            )
            val sheenAlpha = (0.04f + clamped.accentGlow * 0.14f).coerceIn(0.03f, 0.16f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = sheenAlpha),
                        Color.Transparent,
                        secondaryColor.copy(alpha = sheenAlpha * 0.7f)
                    )
                ),
                cornerRadius = cr
            )
        }
    }
}

const val LIQUID_GLASS_OPTICS_AGSL = """
    uniform shader background;
    uniform float2 uSize;
    uniform float uCornerRadius;
    uniform float uEdgeFalloff;
    uniform float uLensZoom;
    uniform float uRefraction;
    uniform float uRefractionCurve;
    uniform float uDispersion;
    uniform float uSpecularRim;
    uniform float uTintScrim;
    uniform float uAccentGlow;
    uniform float4 uTintColor;
    uniform float4 uAccentColor;

    half4 main(float2 fragCoord) {
        float2 halfSize = max(0.5 * uSize, float2(1.0));
        float2 centered = fragCoord - halfSize;
        float maxCorner = max(min(halfSize.x, halfSize.y) - 1.0, 1.0);
        float radius = clamp(uCornerRadius, 1.0, maxCorner);

        float2 boxInner = halfSize - float2(radius);
        float2 d = abs(centered) - boxInner;
        float2 posD = max(d, float2(0.0));
        float posLen = length(posD);
        float sdf = posLen + min(max(d.x, d.y), 0.0) - radius;

        float distInside = max(-sdf, 0.0);
        float minDim = max(min(uSize.x, uSize.y), 2.0);
        float falloffWidth = max(minDim * clamp(uEdgeFalloff, 0.05, 0.75), 2.0);
        float edgeFactor = clamp(1.0 - (distInside / falloffWidth), 0.0, 1.0);
        float curvedEdge = pow(edgeFactor, max(uRefractionCurve, 0.25));

        float2 sx = float2(centered.x >= 0.0 ? 1.0 : -1.0, centered.y >= 0.0 ? 1.0 : -1.0);
        float2 axisNormal = (d.x > d.y) ? float2(sx.x, 0.0) : float2(0.0, sx.y);
        float2 edgeNormal = (posLen > 0.001) ? (sx * (posD / posLen)) : axisNormal;

        float safeZoom = clamp(uLensZoom, 0.75, 1.40);
        float2 baseCoord = halfSize + (centered / safeZoom);
        float2 warpOffset = edgeNormal * (uRefraction * 48.0 * curvedEdge);
        float2 dispOffset = edgeNormal * (uDispersion * 28.0 * curvedEdge);

        float2 maxCoord = max(uSize - float2(1.0), float2(1.0));
        float2 uvR = clamp(baseCoord - warpOffset + dispOffset, float2(0.0), maxCoord);
        float2 uvG = clamp(baseCoord - warpOffset, float2(0.0), maxCoord);
        float2 uvB = clamp(baseCoord - warpOffset - dispOffset, float2(0.0), maxCoord);

        half4 sampleR = background.eval(uvR);
        half4 sampleG = background.eval(uvG);
        half4 sampleB = background.eval(uvB);

        half3 refracted = half3(sampleR.r, sampleG.g, sampleB.b);
        half3 tinted = mix(refracted, half3(uTintColor.rgb), half(clamp(uTintScrim, 0.0, 0.85)));

        float glowMask = pow(edgeFactor, 1.35) * uAccentGlow * 0.45;
        tinted += half3(uAccentColor.rgb) * half(glowMask);

        float rimBand = smoothstep(3.2, 0.0, distInside);
        float topBias = clamp(0.65 - (centered.y / max(uSize.y, 1.0)), 0.15, 1.0);
        float specularMask = rimBand * topBias * uSpecularRim * 0.78;
        tinted += half3(1.0, 1.0, 1.0) * half(specularMask);

        return half4(clamp(tinted, half3(0.0), half3(1.0)), max(sampleG.a, half(0.92)));
    }
"""

fun supportsAgslRuntimeShader(): Boolean {
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return false
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object AgslLiquidGlassEffectBuilder {
    fun buildComposeRenderEffect(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        config: LiquidGlassOpticsConfig,
        tintColor: Color,
        accentColor: Color
    ): ComposeRenderEffect? = runCatching {
        if (widthPx <= 1f || heightPx <= 1f) return@runCatching null
        shader.setFloatUniform("uSize", widthPx, heightPx)
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
        shader.setFloatUniform("uEdgeFalloff", config.edgeFalloff)
        shader.setFloatUniform("uLensZoom", config.lensZoom)
        shader.setFloatUniform("uRefraction", config.refraction)
        shader.setFloatUniform("uRefractionCurve", config.refractionCurve)
        shader.setFloatUniform("uDispersion", config.dispersion)
        shader.setFloatUniform("uSpecularRim", config.specularRim)
        shader.setFloatUniform("uTintScrim", config.tintScrim)
        shader.setFloatUniform("uAccentGlow", config.accentGlow)
        shader.setFloatUniform("uTintColor", tintColor.red, tintColor.green, tintColor.blue, tintColor.alpha)
        shader.setFloatUniform("uAccentColor", accentColor.red, accentColor.green, accentColor.blue, accentColor.alpha)

        val runtimeEffect = PlatformRenderEffect.createRuntimeShaderEffect(shader, "background")
        val blurPx = config.blurIntensity.coerceIn(0f, 40f)
        val finalEffect = if (blurPx > 0.5f) {
            val blurEffect = PlatformRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            PlatformRenderEffect.createChainEffect(runtimeEffect, blurEffect)
        } else {
            runtimeEffect
        }
        finalEffect.asComposeRenderEffect()
    }.getOrNull()
}

/**
 * Applies the real-time AGSL RuntimeShader optics (SDF edge falloff, lens magnification,
 * exponential refraction curve, and RGB chromatic dispersion) on Android 13+ while
 * falling back cleanly to Compose blur + frosted specular styling on older SDKs / Robolectric.
 */
@Composable
fun Modifier.liquidGlassOpticsLayer(
    config: LiquidGlassOpticsConfig,
    tintColor: Color,
    accentColor: Color
): Modifier {
    val density = LocalDensity.current
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val cornerPx = with(density) { config.cornerRadiusDp.dp.toPx() }
    val clamped = config.clamped()

    if (supportsAgslRuntimeShader() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val runtimeShader = remember {
            runCatching { RuntimeShader(LIQUID_GLASS_OPTICS_AGSL) }.getOrNull()
        }
        val composeEffect = if (runtimeShader != null && sizePx.width > 1 && sizePx.height > 1) {
            AgslLiquidGlassEffectBuilder.buildComposeRenderEffect(
                shader = runtimeShader,
                widthPx = sizePx.width.toFloat(),
                heightPx = sizePx.height.toFloat(),
                cornerRadiusPx = cornerPx,
                config = clamped,
                tintColor = tintColor,
                accentColor = accentColor
            )
        } else {
            null
        }
        return this
            .onSizeChanged { sizePx = it }
            .graphicsLayer {
                renderEffect = composeEffect
                clip = true
            }
    }

    val blurDp = (clamped.blurIntensity * 0.55f).dp
    return this
        .onSizeChanged { sizePx = it }
        .graphicsLayer {
            val z = clamped.lensZoom.coerceIn(0.90f, 1.15f)
            scaleX = z
            scaleY = z
            clip = true
        }
        .then(
            if (blurDp > 0.dp && !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(radius = blurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
        )
}
