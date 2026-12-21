package com.example.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppThemeMode
import com.example.data.LiquidGlassOpticsConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.ThemeEngine
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun SettingsAppearancePage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    activeThemePreset: AppThemePreset?,
    accentCyan: Color,
    dividerColor: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    context: Context,
    haptic: HapticFeedback,
    currentThemeMode: AppThemeMode,
    selectedThemeEngineId: String,
    isDynamicAnimationsEnabled: Boolean,
    isLivingLuxuryMode: Boolean,
    isFitToScreenEnabled: Boolean,
    liquidGlassOptics: LiquidGlassOpticsConfig,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleDynamicAnimations: (Boolean) -> Unit,
    onToggleLivingLuxuryMode: (Boolean) -> Unit,
    onToggleFitToScreen: (Boolean) -> Unit,
    onUpdateLiquidGlassOptics: ((LiquidGlassOpticsConfig) -> LiquidGlassOpticsConfig) -> Unit,
    onOpenThemeEngineDialog: () -> Unit,
    onOpenLiquidGlassLab: () -> Unit,
    onBack: () -> Unit
) {
    val appScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .verticalScroll(appScroll)
            .padding(16.dp)
            .testTag("settings_appearance_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isFullScreenPage && topBarClearance > 0.dp) {
            Spacer(modifier = Modifier.height(topBarClearance))
        }
        SettingsSubPageHeader(
            title = AppStrings.get("settings_cat_appearance", currentLang),
            subtitle = AppStrings.get("settings_cat_appearance_sub", currentLang),
            icon = Icons.Default.Palette,
            accentColor = accentCyan,
            isDarkMode = isDarkMode,
            backContentDesc = AppStrings.get("back", currentLang),
            haptic = haptic,
            onBack = onBack
        )

        // 2.1 Dark Mode Toggle + Display Theme Switcher
        val isCustomThemeActive = selectedThemeEngineId.isNotBlank()
        val isAutoModeActive = !isCustomThemeActive && currentThemeMode == AppThemeMode.AUTO
        CleanSettingsCard(isDarkMode = effectiveDark) {
            TactileSwitchSettingRow(
                icon = when {
                    isAutoModeActive -> Icons.Default.BrightnessAuto
                    effectiveDark -> Icons.Default.DarkMode
                    else -> Icons.Default.LightMode
                },
                iconTint = when {
                    isAutoModeActive -> accentCyan
                    effectiveDark -> Color(0xFFFBBF24)
                    else -> MaterialTheme.colorScheme.primary
                },
                title = when {
                    isAutoModeActive -> AppStrings.get("theme_auto_btn", currentLang)
                    effectiveDark -> AppStrings.get("theme_dark", currentLang)
                    else -> AppStrings.get("theme_light", currentLang)
                },
                subtitle = when {
                    isAutoModeActive -> AppStrings.get("drawer_auto_active", currentLang)
                    effectiveDark -> AppStrings.get("drawer_dark_active", currentLang)
                    else -> AppStrings.get("drawer_light_active", currentLang)
                },
                checked = effectiveDark,
                trackColor = MaterialTheme.colorScheme.primary,
                isDarkMode = effectiveDark,
                haptic = haptic,
                rowTag = "drawer_theme_toggle",
                onToggle = { onToggleTheme() }
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = AppStrings.get("theme_title", currentLang),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (effectiveDark) Color(0xFFE2E8F0) else Color(0xFF1E293B),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TactileSegmentedOption(
                    label = AppStrings.get("theme_light_btn", currentLang),
                    icon = Icons.Default.LightMode,
                    selected = !isCustomThemeActive && currentThemeMode == AppThemeMode.LIGHT,
                    accentColor = AmberWarning,
                    isDarkMode = effectiveDark,
                    haptic = haptic,
                    onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("appearance_theme_light_btn")
                )
                TactileSegmentedOption(
                    label = AppStrings.get("theme_auto_btn", currentLang),
                    icon = Icons.Default.BrightnessAuto,
                    selected = !isCustomThemeActive && currentThemeMode == AppThemeMode.AUTO,
                    accentColor = RoyalBlueAccent,
                    isDarkMode = effectiveDark,
                    haptic = haptic,
                    onClick = { onSelectThemeMode(AppThemeMode.AUTO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("appearance_theme_auto_btn")
                )
                TactileSegmentedOption(
                    label = AppStrings.get("theme_dark_btn", currentLang),
                    icon = Icons.Default.DarkMode,
                    selected = !isCustomThemeActive && currentThemeMode == AppThemeMode.DARK,
                    accentColor = accentCyan,
                    isDarkMode = effectiveDark,
                    haptic = haptic,
                    onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("appearance_theme_dark_btn")
                )
            }
        }

        // 2.2 Theme Engine
        CleanSettingsCard(isDarkMode = isDarkMode) {
            val engineAccent = activeThemePreset?.primary ?: accentCyan
            val engineInteraction = remember { MutableInteractionSource() }
            val enginePressed by engineInteraction.collectIsPressedAsState()
            val engineScale by animateFloatAsState(
                targetValue = if (enginePressed) 0.97f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                label = "themeEngineRowScale"
            )
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenThemeEngineDialog()
                },
                interactionSource = engineInteraction,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .graphicsLayer {
                        scaleX = engineScale
                        scaleY = engineScale
                    }
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        isDark = isDarkMode,
                        accent = engineAccent,
                        secondaryAccent = activeThemePreset?.secondary ?: RoyalBlueAccent,
                        isSelected = true,
                        softTintWhenSelected = true
                    )
                    .testTag("drawer_theme_engine_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassPanel(
                                shape = RoundedCornerShape(11.dp),
                                cornerRadius = 11.dp,
                                isDark = isDarkMode,
                                accent = engineAccent,
                                secondaryAccent = activeThemePreset?.secondary ?: RoyalBlueAccent,
                                isSelected = true,
                                softTintWhenSelected = true
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = engineAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = AppStrings.get("theme_engine_title", currentLang),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeThemePreset?.textPrimary
                                    ?: if (isDarkMode) Color.White else Color(0xFF0F172A)
                            )
                            Box(
                                modifier = Modifier.liquidGlassPanel(
                                    shape = RoundedCornerShape(50.dp),
                                    cornerRadius = 50.dp,
                                    isDark = isDarkMode,
                                    accent = engineAccent,
                                    secondaryAccent = engineAccent,
                                    isSelected = true,
                                    softTintWhenSelected = true
                                )
                            ) {
                                Text(
                                    text = "${ThemeEngine.allThemes.size}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = engineAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        val previewPreset = ThemeEngine.findById(selectedThemeEngineId)
                        Text(
                            text = previewPreset?.name ?: AppStrings.get("theme_engine_sub", currentLang),
                            fontSize = 10.5.sp,
                            color = if (previewPreset != null) engineAccent
                            else (activeThemePreset?.textSecondary ?: if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)),
                            fontWeight = if (previewPreset != null) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (previewPreset != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                previewPreset.previewSwatches.forEach { swatch ->
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                    )
                                }
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = engineAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2.3 Dynamic Animations & Living Breathing Luxury
        CleanSettingsCard(isDarkMode = isDarkMode) {
            TactileSwitchSettingRow(
                icon = Icons.Default.Speed,
                iconTint = accentCyan,
                title = AppStrings.get("dynamic_animations_title", currentLang),
                subtitle = AppStrings.get(
                    if (isDynamicAnimationsEnabled) "dynamic_animations_active" else "dynamic_animations_disabled",
                    currentLang
                ),
                subtitleColor = if (isDynamicAnimationsEnabled) EmeraldSuccess else AmberWarning,
                checked = isDynamicAnimationsEnabled,
                trackColor = accentCyan,
                isDarkMode = isDarkMode,
                haptic = haptic,
                switchTag = "drawer_dynamic_animations_toggle",
                onToggle = { enabled ->
                    onToggleDynamicAnimations(enabled)
                    Toast.makeText(
                        context,
                        AppStrings.get(
                            if (enabled) "dynamic_animations_active" else "dynamic_animations_disabled",
                            currentLang
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
            Text(
                text = AppStrings.get("dynamic_animations_desc", currentLang),
                fontSize = 10.5.sp,
                lineHeight = 14.5.sp,
                color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(4.dp))

            val luxuryAccent = activeThemePreset?.primary ?: AmberWarning
            TactileSwitchSettingRow(
                icon = Icons.Default.AutoAwesome,
                iconTint = luxuryAccent,
                title = AppStrings.get("living_luxury_title", currentLang),
                subtitle = AppStrings.get(
                    if (isLivingLuxuryMode) "living_luxury_active" else "living_luxury_inactive",
                    currentLang
                ),
                subtitleColor = if (isLivingLuxuryMode) luxuryAccent else null,
                checked = isLivingLuxuryMode,
                trackColor = luxuryAccent,
                isDarkMode = isDarkMode,
                haptic = haptic,
                switchTag = "drawer_living_luxury_toggle",
                onToggle = { enabled ->
                    onToggleLivingLuxuryMode(enabled)
                    Toast.makeText(
                        context,
                        AppStrings.get(
                            if (enabled) "living_luxury_enabled_toast" else "living_luxury_disabled_toast",
                            currentLang
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )

            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(4.dp))

            TactileSwitchSettingRow(
                icon = Icons.Default.Fullscreen,
                iconTint = RoyalBlueAccent,
                title = AppStrings.get("fit_to_screen_title", currentLang),
                subtitle = AppStrings.get(
                    if (isFitToScreenEnabled) "fit_to_screen_active" else "fit_to_screen_inactive",
                    currentLang
                ),
                subtitleColor = if (isFitToScreenEnabled) EmeraldSuccess else null,
                checked = isFitToScreenEnabled,
                trackColor = RoyalBlueAccent,
                isDarkMode = isDarkMode,
                haptic = haptic,
                switchTag = "drawer_fit_to_screen_toggle",
                onToggle = { enabled ->
                    onToggleFitToScreen(enabled)
                    Toast.makeText(
                        context,
                        AppStrings.get(
                            if (enabled) "fit_to_screen_enabled_toast" else "fit_to_screen_disabled_toast",
                            currentLang
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }

        // 2.4 Liquid Glass Lab (AGSL) Entry & Activation Toggle
        CleanSettingsCard(isDarkMode = isDarkMode) {
            TactileSwitchSettingRow(
                icon = Icons.Default.AutoAwesome,
                iconTint = RoyalBlueAccent,
                title = AppStrings.get("full_app_glass_title", currentLang),
                subtitle = AppStrings.get(
                    if (liquidGlassOptics.isFullAppGlassEnabled) "full_app_glass_active_sub" else "full_app_glass_inactive_sub",
                    currentLang
                ),
                subtitleColor = if (liquidGlassOptics.isFullAppGlassEnabled) RoyalBlueAccent else null,
                checked = liquidGlassOptics.isFullAppGlassEnabled,
                trackColor = RoyalBlueAccent,
                isDarkMode = isDarkMode,
                haptic = haptic,
                rowTag = "appearance_liquid_glass_agsl_row",
                switchTag = "appearance_liquid_glass_agsl_switch",
                onToggle = { enabled ->
                    onUpdateLiquidGlassOptics { it.copy(isFullAppGlassEnabled = enabled) }
                    Toast.makeText(
                        context,
                        AppStrings.get(
                            if (enabled) "full_app_glass_enabled_toast" else "full_app_glass_disabled_toast",
                            currentLang
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(6.dp))

            DrawerNavigationItem(
                icon = Icons.Default.Tune,
                iconTint = RoyalBlueAccent,
                title = AppStrings.get("liquid_glass_lab_title", currentLang),
                subtitle = AppStrings.get("liquid_glass_lab_sub", currentLang),
                isDarkMode = isDarkMode,
                haptic = haptic,
                onClick = onOpenLiquidGlassLab,
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(50.dp),
                                cornerRadius = 50.dp,
                                isDark = effectiveDark,
                                accent = RoyalBlueAccent,
                                secondaryAccent = accentCyan,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                        ) {
                            Text(
                                text = "AGSL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = RoyalBlueAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                testTag = "appearance_liquid_glass_lab_button"
            )
        }

        if (isFullScreenPage) {
            Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
        }
    }
}
