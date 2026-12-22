package com.example.ui.theme

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.LiquidGlassOpticsConfig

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
