package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class ThemeCategory {
    CLASSIC_DARK,
    CLASSIC_LIGHT,
    LIQUID_GLASS
}

data class AppThemePreset(
    val id: String,
    val name: String,
    val category: ThemeCategory,
    val isDark: Boolean,
    val isLiquidGlass: Boolean,
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val surfacePrimary: Color,
    val surfaceSecondary: Color,
    val surfaceVariant: Color,
    val cardTintTop: Color,
    val cardTintBottom: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderHighlight: Color,
    val borderAccent: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color
) {
    val onPrimary: Color
        get() = if (primary.luminance() > 0.45f) Color(0xFF0B1120) else Color.White

    val onSecondary: Color
        get() = if (secondary.luminance() > 0.45f) Color(0xFF0B1120) else Color.White

    val onTertiary: Color
        get() = if (tertiary.luminance() > 0.45f) Color(0xFF0B1120) else Color.White

    val previewSwatches: List<Color>
        get() = listOf(backgroundMid, surfacePrimary, primary, secondary)
}

val LocalThemePreset = staticCompositionLocalOf<AppThemePreset?> { null }

object ThemeEngine {

    const val DEFAULT_ID = ""
    const val DEFAULT_DARK_THEME_ID = "obsidian_liquid_glass"

    val allThemes: List<AppThemePreset> = classicThemePresets + liquidGlassThemePresets

    private val themeById: Map<String, AppThemePreset> = allThemes.associateBy { it.id }

    fun findById(id: String?): AppThemePreset? {
        if (id.isNullOrBlank()) return null
        return themeById[id]
    }

    internal fun darkPreset(
        id: String,
        name: String,
        bgTop: Color,
        bgMid: Color,
        bgBot: Color,
        surface: Color,
        surfaceAlt: Color,
        primary: Color,
        secondary: Color,
        tertiary: Color,
        textPrimary: Color,
        textSecondary: Color
    ) = AppThemePreset(
        id = id,
        name = name,
        category = ThemeCategory.CLASSIC_DARK,
        isDark = true,
        isLiquidGlass = false,
        backgroundTop = bgTop,
        backgroundMid = bgMid,
        backgroundBottom = bgBot,
        surfacePrimary = surface,
        surfaceSecondary = bgMid,
        surfaceVariant = surfaceAlt,
        cardTintTop = surface.copy(alpha = 0.92f),
        cardTintBottom = bgMid.copy(alpha = 0.88f),
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        borderHighlight = Color.White.copy(alpha = 0.18f),
        borderAccent = primary.copy(alpha = 0.45f),
        orb1 = primary.copy(alpha = 0.22f),
        orb2 = secondary.copy(alpha = 0.18f),
        orb3 = tertiary.copy(alpha = 0.14f)
    )

    internal fun lightPreset(
        id: String,
        name: String,
        bgTop: Color,
        bgMid: Color,
        bgBot: Color,
        surface: Color,
        surfaceAlt: Color,
        primary: Color,
        secondary: Color,
        tertiary: Color,
        textPrimary: Color,
        textSecondary: Color
    ) = AppThemePreset(
        id = id,
        name = name,
        category = ThemeCategory.CLASSIC_LIGHT,
        isDark = false,
        isLiquidGlass = false,
        backgroundTop = bgTop,
        backgroundMid = bgMid,
        backgroundBottom = bgBot,
        surfacePrimary = surface,
        surfaceSecondary = bgMid,
        surfaceVariant = surfaceAlt,
        cardTintTop = surface.copy(alpha = 0.95f),
        cardTintBottom = bgTop.copy(alpha = 0.90f),
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        borderHighlight = Color.White.copy(alpha = 0.92f),
        borderAccent = primary.copy(alpha = 0.28f),
        orb1 = primary.copy(alpha = 0.18f),
        orb2 = secondary.copy(alpha = 0.15f),
        orb3 = tertiary.copy(alpha = 0.12f)
    )

    internal fun liquidGlassDarkPreset(
        id: String,
        name: String,
        bgTop: Color,
        bgMid: Color,
        bgBot: Color,
        surface: Color,
        primary: Color,
        secondary: Color,
        tertiary: Color,
        borderAccent: Color
    ) = AppThemePreset(
        id = id,
        name = name,
        category = ThemeCategory.LIQUID_GLASS,
        isDark = true,
        isLiquidGlass = true,
        backgroundTop = bgTop,
        backgroundMid = bgMid,
        backgroundBottom = bgBot,
        surfacePrimary = surface,
        surfaceSecondary = bgMid,
        surfaceVariant = surface.copy(alpha = 0.95f),
        cardTintTop = surface.copy(alpha = 0.80f),
        cardTintBottom = bgMid.copy(alpha = 0.72f),
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFB6C2D6),
        borderHighlight = Color.White.copy(alpha = 0.34f),
        borderAccent = borderAccent.copy(alpha = 0.65f),
        orb1 = primary.copy(alpha = 0.32f),
        orb2 = secondary.copy(alpha = 0.26f),
        orb3 = tertiary.copy(alpha = 0.20f)
    )

    internal fun liquidGlassLightPreset(
        id: String,
        name: String,
        bgTop: Color,
        bgMid: Color,
        bgBot: Color,
        surface: Color,
        primary: Color,
        secondary: Color,
        tertiary: Color,
        textPrimary: Color,
        textSecondary: Color
    ) = AppThemePreset(
        id = id,
        name = name,
        category = ThemeCategory.LIQUID_GLASS,
        isDark = false,
        isLiquidGlass = true,
        backgroundTop = bgTop,
        backgroundMid = bgMid,
        backgroundBottom = bgBot,
        surfacePrimary = surface,
        surfaceSecondary = bgMid,
        surfaceVariant = bgBot,
        cardTintTop = surface.copy(alpha = 0.84f),
        cardTintBottom = bgMid.copy(alpha = 0.74f),
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        borderHighlight = Color.White.copy(alpha = 0.98f),
        borderAccent = primary.copy(alpha = 0.42f),
        orb1 = primary.copy(alpha = 0.25f),
        orb2 = secondary.copy(alpha = 0.22f),
        orb3 = tertiary.copy(alpha = 0.18f)
    )
}
