package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiquidGlassOpticsConfig
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassOpticsLayer
import com.example.ui.theme.liquidGlassPanel
import com.example.ui.theme.supportsAgslRuntimeShader
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Locale
import kotlin.math.roundToInt

private data class OpticalBackdropCardSpec(
    val title: String,
    val subtitle: String,
    val tag: String,
    val gradient: List<Color>,
    val stripeColor: Color
)

@Composable
fun LiquidGlassLabScreen(
    config: LiquidGlassOpticsConfig,
    onUpdateConfig: ((LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig) -> Unit,
    onResetConfig: () -> Unit,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    onBack: () -> Unit,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentColor = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val optics = remember(config) { config.clamped() }
    val backdropLayer = rememberGraphicsLayer()
    var backdropOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var lensOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var showControlsSheet by remember { mutableStateOf(true) }
    val agslActive = remember { supportsAgslRuntimeShader() }

    val specimenCards = remember {
        listOf(
            OpticalBackdropCardSpec(
                title = "PRISM SPECTRUM 01",
                subtitle = "Cyan • Azure • Magenta dispersion test stripes",
                tag = "RGB 480nm",
                gradient = listOf(Color(0xFF06B6D4), Color(0xFF2563EB), Color(0xFFD946EF)),
                stripeColor = Color(0xFFFEF08A)
            ),
            OpticalBackdropCardSpec(
                title = "SOLAR CORONA 02",
                subtitle = "Amber • Crimson • Violet edge bending gradient",
                tag = "CURVE 2.2",
                gradient = listOf(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF7C3AED)),
                stripeColor = Color(0xFF67E8F9)
            ),
            OpticalBackdropCardSpec(
                title = "AURORA EMERALD 03",
                subtitle = "Emerald • Teal • Cobalt lens magnification grid",
                tag = "ZOOM 1.04x",
                gradient = listOf(Color(0xFF10B981), Color(0xFF0D9488), Color(0xFF1D4ED8)),
                stripeColor = Color(0xFFFDA4AF)
            ),
            OpticalBackdropCardSpec(
                title = "ULTRA VIOLET 04",
                subtitle = "Indigo • Rose • Amber high-contrast refraction bars",
                tag = "FALLOFF 28%",
                gradient = listOf(Color(0xFF4F46E5), Color(0xFFEC4899), Color(0xFFF97316)),
                stripeColor = Color(0xFFA7F3D0)
            ),
            OpticalBackdropCardSpec(
                title = "NEON SPECTRUM 05",
                subtitle = "Sky • Lime • Fuchsia chromatic edge test bands",
                tag = "60-90 FPS",
                gradient = listOf(Color(0xFF0EA5E9), Color(0xFF22C55E), Color(0xFFE11D48)),
                stripeColor = Color.White
            )
        )
    }

    val lensShape = RoundedCornerShape(optics.cornerRadiusDp.dp)
    val lensTintColor = if (effectiveDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("liquid_glass_lab_screen")
    ) {
        val availableHeight = maxHeight
        val previewLensHeight = (availableHeight * 0.21f).coerceIn(128.dp, 166.dp)
        val controlsSheetMaxHeight = (availableHeight * 0.33f).coerceIn(150.dp, 260.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            if (topBarClearance > 0.dp) {
                Spacer(modifier = Modifier.height(topBarClearance))
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 5.dp,
                    isDark = effectiveDark,
                    cornerRadius = 22.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPanel(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            isDark = effectiveDark,
                            accent = accentColor,
                            secondaryAccent = RoyalBlueAccent
                        )
                        .testTag("liquid_glass_lab_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("back", currentLang),
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            isDark = effectiveDark,
                            accent = accentColor,
                            secondaryAccent = RoyalBlueAccent,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.get("liquid_glass_lab_title", currentLang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppStrings.get(
                            if (agslActive) "optics_agsl_active_badge" else "optics_agsl_fallback_badge",
                            currentLang
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (agslActive) EmeraldSuccess else accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showControlsSheet = !showControlsSheet
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("optics_controls_toggle")
                ) {
                    Icon(
                        imageVector = if (showControlsSheet) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(
                            if (showControlsSheet) "optics_toggle_hide" else "optics_toggle_show",
                            currentLang
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Full-App AGSL Glass Activation Toggle Banner
        Surface(
            onClick = {
                val nextEnabled = !optics.isFullAppGlassEnabled
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onUpdateConfig { it.copy(isFullAppGlassEnabled = nextEnabled) }
                Toast.makeText(
                    context,
                    AppStrings.get(
                        if (nextEnabled) "full_app_glass_enabled_toast" else "full_app_glass_disabled_toast",
                        currentLang
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            },
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(20.dp),
                    elevation = 4.dp,
                    isDark = effectiveDark,
                    cornerRadius = 20.dp
                )
                .testTag("liquid_glass_full_app_toggle_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassPanel(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                isDark = effectiveDark,
                                accent = if (optics.isFullAppGlassEnabled) RoyalBlueAccent else accentColor,
                                secondaryAccent = accentColor,
                                isSelected = optics.isFullAppGlassEnabled,
                                softTintWhenSelected = true
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = AppStrings.get("full_app_glass_title", currentLang),
                            tint = if (optics.isFullAppGlassEnabled) RoyalBlueAccent else accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = AppStrings.get("full_app_glass_title", currentLang),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = AppStrings.get(
                                if (optics.isFullAppGlassEnabled) "full_app_glass_active_sub" else "full_app_glass_inactive_sub",
                                currentLang
                            ),
                            fontSize = 10.5.sp,
                            fontWeight = if (optics.isFullAppGlassEnabled) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (optics.isFullAppGlassEnabled) RoyalBlueAccent else textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = optics.isFullAppGlassEnabled,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateConfig { it.copy(isFullAppGlassEnabled = enabled) }
                        Toast.makeText(
                            context,
                            AppStrings.get(
                                if (enabled) "full_app_glass_enabled_toast" else "full_app_glass_disabled_toast",
                                currentLang
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RoyalBlueAccent
                    ),
                    modifier = Modifier.testTag("liquid_glass_full_app_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Optical Stage: Colorful scrolling backdrop cards + real-time AGSL refractive lens floating on top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 180.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            // 1) Scrolling colorful cards recorded into backdropLayer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        backdropOriginInRoot = coords.positionInRoot()
                    }
                    .drawWithContent {
                        backdropLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(backdropLayer)
                    }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("liquid_glass_lab_backdrop_list"),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "scroll_hint") {
                        Text(
                            text = AppStrings.get("optics_scroll_hint", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    itemsIndexed(specimenCards, key = { index, item -> "${item.title}_$index" }) { _, card ->
                        OpticalSpecimenCard(card = card)
                    }
                    item(key = "extra_bottom_spacer") {
                        Spacer(modifier = Modifier.height(120.dp))
                    }
                }
            }

            // 2) Floating AGSL Liquid Glass Lens specimen suspended in the center
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.88f)
                    .height(previewLensHeight)
                    .shadow(
                        elevation = 14.dp,
                        shape = lensShape,
                        clip = false,
                        ambientColor = Color(0x44000000),
                        spotColor = accentColor.copy(alpha = 0.35f)
                    )
                    .clip(lensShape)
                    .onGloballyPositioned { coords ->
                        lensOriginInRoot = coords.positionInRoot()
                    }
                    .testTag("liquid_glass_lens_preview")
            ) {
                // Backdrop sampling + AGSL RuntimeShader optics pass (refracted edges + dispersion + lens zoom)
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .liquidGlassOpticsLayer(
                            config = optics,
                            tintColor = lensTintColor,
                            accentColor = accentColor
                        )
                ) {
                    val layerSize = backdropLayer.size
                    if (layerSize.width > 0 && layerSize.height > 0) {
                        val dx = backdropOriginInRoot.x - lensOriginInRoot.x
                        val dy = backdropOriginInRoot.y - lensOriginInRoot.y
                        withTransform({
                            translate(left = dx, top = dy)
                        }) {
                            drawLayer(backdropLayer)
                        }
                    }
                }

                // Soft fallback scrim / specular rim when on older API or Robolectric
                if (!agslActive) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(lensTintColor.copy(alpha = (optics.tintScrim + 0.16f).coerceIn(0.15f, 0.72f)))
                            .border(
                                width = (1.2f + optics.specularRim * 1.4f).dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = optics.specularRim.coerceIn(0.2f, 1f)),
                                        accentColor.copy(alpha = (optics.accentGlow * 0.7f).coerceIn(0.15f, 0.9f))
                                    )
                                ),
                                shape = lensShape
                            )
                    )
                }

                // Crisp legible center HUD overlay (unaffected by edge shader warp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "AGSL OPTICS LENS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "Zoom %.2fx • Curve %.1f",
                                optics.lensZoom,
                                optics.refractionCurve
                            ),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column {
                        Text(
                            text = AppStrings.get("liquid_glass_lab_title", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "Falloff %d%% • Dispersion %d%% • Refraction %d%%",
                                (optics.edgeFalloff * 100f).roundToInt(),
                                (optics.dispersion * 100f).roundToInt(),
                                (optics.refraction * 100f).roundToInt()
                            ),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Optics & Shader Controls Bottom Sheet / Panel
        AnimatedVisibility(
            visible = showControlsSheet,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .heightIn(max = controlsSheetMaxHeight)
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 8.dp,
                        isDark = effectiveDark,
                        cornerRadius = 24.dp
                    )
                    .testTag("optics_controls_sheet")
            ) {
                val sheetScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = AppStrings.get("optics_shader_controls_title", currentLang),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResetConfig()
                                Toast.makeText(
                                    context,
                                    AppStrings.get("optics_reset_toast", currentLang),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor.copy(alpha = 0.16f),
                                contentColor = accentColor
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("optics_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = AppStrings.get("optics_reset_btn", currentLang),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = AppStrings.get("optics_reset_btn", currentLang),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(sheetScroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Quick Optical Presets Strip
                        val presetChips = remember {
                            listOf(
                                Triple("optics_preset_soft", "optics_preset_soft_chip") { c: LiquidGlassOpticsConfig ->
                                    c.copy(
                                        cornerRadiusDp = 30f,
                                        blurIntensity = 28f,
                                        refraction = 0.20f,
                                        specularRim = 0.24f,
                                        tintScrim = 0.12f,
                                        accentGlow = 0.22f,
                                        edgeFalloff = 0.28f,
                                        lensZoom = 1.06f,
                                        refractionCurve = 2.0f,
                                        dispersion = 0.08f
                                    )
                                },
                                Triple("optics_preset_crystal", "optics_preset_crystal_chip") { c: LiquidGlassOpticsConfig ->
                                    c.copy(
                                        cornerRadiusDp = 24f,
                                        blurIntensity = 16f,
                                        refraction = 0.34f,
                                        specularRim = 0.42f,
                                        tintScrim = 0.06f,
                                        accentGlow = 0.28f,
                                        edgeFalloff = 0.16f,
                                        lensZoom = 1.12f,
                                        refractionCurve = 3.1f,
                                        dispersion = 0.20f
                                    )
                                },
                                Triple("optics_preset_subtle", "optics_preset_subtle_chip") { c: LiquidGlassOpticsConfig ->
                                    c.copy(
                                        cornerRadiusDp = 26f,
                                        blurIntensity = 22f,
                                        refraction = 0.10f,
                                        specularRim = 0.14f,
                                        tintScrim = 0.14f,
                                        accentGlow = 0.10f,
                                        edgeFalloff = 0.36f,
                                        lensZoom = 1.02f,
                                        refractionCurve = 1.6f,
                                        dispersion = 0.04f
                                    )
                                }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presetChips.forEach { (labelKey, tag, transform) ->
                                val target = transform(optics)
                                val isPresetActive =
                                    kotlin.math.abs(optics.blurIntensity - target.blurIntensity) < 0.5f &&
                                        kotlin.math.abs(optics.refraction - target.refraction) < 0.02f &&
                                        kotlin.math.abs(optics.dispersion - target.dispersion) < 0.02f
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateConfig(transform)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isPresetActive) {
                                        accentColor.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                                    } else {
                                        if (effectiveDark) Color(0x331E293B) else Color(0x66FFFFFF)
                                    },
                                    border = BorderStroke(
                                        width = if (isPresetActive) 1.5.dp else 1.dp,
                                        color = if (isPresetActive) {
                                            accentColor
                                        } else {
                                            if (effectiveDark) Color(0x4464748B) else Color(0x66CBD5E1)
                                        }
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag(tag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = AppStrings.get(labelKey, currentLang),
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isPresetActive) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = if (isPresetActive) accentColor else textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Existing 6 Controls
                    OpticSliderRow(
                        label = AppStrings.get("optics_corner_radius", currentLang),
                        valueText = "${optics.cornerRadiusDp.roundToInt()} dp",
                        value = optics.cornerRadiusDp,
                        valueRange = 12f..36f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_corner_radius",
                        onValueChange = { v -> onUpdateConfig { it.copy(cornerRadiusDp = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_blur_intensity", currentLang),
                        valueText = "${optics.blurIntensity.roundToInt()} px",
                        value = optics.blurIntensity,
                        valueRange = 0f..40f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_blur",
                        onValueChange = { v -> onUpdateConfig { it.copy(blurIntensity = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_refraction", currentLang),
                        valueText = "${(optics.refraction * 100f).roundToInt()}%",
                        value = optics.refraction,
                        valueRange = 0f..1f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_refraction",
                        onValueChange = { v -> onUpdateConfig { it.copy(refraction = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_specular_rim", currentLang),
                        valueText = "${(optics.specularRim * 100f).roundToInt()}%",
                        value = optics.specularRim,
                        valueRange = 0f..1f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_specular_rim",
                        onValueChange = { v -> onUpdateConfig { it.copy(specularRim = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_tint_scrim", currentLang),
                        valueText = "${(optics.tintScrim * 100f).roundToInt()}%",
                        value = optics.tintScrim,
                        valueRange = 0f..0.75f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_tint_scrim",
                        onValueChange = { v -> onUpdateConfig { it.copy(tintScrim = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_accent_glow", currentLang),
                        valueText = "${(optics.accentGlow * 100f).roundToInt()}%",
                        value = optics.accentGlow,
                        valueRange = 0f..1f,
                        accentColor = accentColor,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_accent_glow",
                        onValueChange = { v -> onUpdateConfig { it.copy(accentGlow = v) } }
                    )

                    // 4 New Real-Time Optical Refraction & Dispersion Uniforms
                    OpticSliderRow(
                        label = AppStrings.get("optics_edge_falloff", currentLang),
                        valueText = "${(optics.edgeFalloff * 100f).roundToInt()}%",
                        value = optics.edgeFalloff,
                        valueRange = 0.10f..0.60f,
                        accentColor = RoyalBlueAccent,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_edge_falloff",
                        onValueChange = { v -> onUpdateConfig { it.copy(edgeFalloff = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_lens_zoom", currentLang),
                        valueText = String.format(Locale.US, "%.2fx", optics.lensZoom),
                        value = optics.lensZoom,
                        valueRange = 0.90f..1.15f,
                        accentColor = RoyalBlueAccent,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_lens_zoom",
                        onValueChange = { v -> onUpdateConfig { it.copy(lensZoom = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_refraction_curve", currentLang),
                        valueText = String.format(Locale.US, "%.1f", optics.refractionCurve),
                        value = optics.refractionCurve,
                        valueRange = 1.0f..4.0f,
                        accentColor = RoyalBlueAccent,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_refraction_curve",
                        onValueChange = { v -> onUpdateConfig { it.copy(refractionCurve = v) } }
                    )
                    OpticSliderRow(
                        label = AppStrings.get("optics_chromatic_dispersion", currentLang),
                        valueText = "${(optics.dispersion * 100f).roundToInt()}%",
                        value = optics.dispersion,
                        valueRange = 0.00f..0.30f,
                        accentColor = RoyalBlueAccent,
                        isDark = effectiveDark,
                        sliderTag = "optics_slider_chromatic_dispersion",
                        onValueChange = { v -> onUpdateConfig { it.copy(dispersion = v) } }
                    )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 14.dp, 96.dp)))
    }
    }
}

@Composable
private fun OpticalSpecimenCard(card: OpticalBackdropCardSpec) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(card.gradient))
            .padding(14.dp)
    ) {
        // High-contrast vertical optical bars to accentuate refraction & chromatic RGB split
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeCount = 8
            val spacing = size.width / stripeCount
            for (i in 0 until stripeCount) {
                val x = spacing * i + spacing * 0.5f
                drawLine(
                    color = card.stripeColor.copy(alpha = 0.28f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = Color.Black.copy(alpha = 0.28f)
                ) {
                    Text(
                        text = card.tag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = card.subtitle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OpticSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    isDark: Boolean,
    sliderTag: String,
    onValueChange: (Float) -> Unit
) {
    val preset = LocalThemePreset.current
    val textPrimary = preset?.textPrimary ?: if (isDark) Color.White else SlateTextPrimary
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = accentColor.copy(alpha = if (isDark) 0.22f else 0.12f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = valueText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = if (isDark) Color(0x33475569) else Color(0xFFE2E8F0)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}
