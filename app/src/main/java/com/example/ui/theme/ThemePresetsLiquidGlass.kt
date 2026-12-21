package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============ 20 LIQUID & REFRACTIVE GLASS THEMES ============
internal val liquidGlassThemePresets: List<AppThemePreset> = listOf(
    // 41. Obsidian Liquid Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "obsidian_liquid_glass",
        name = "Obsidian Liquid Glass",
        bgTop = Color(0xFF070709),
        bgMid = Color(0xFF0E1015),
        bgBot = Color(0xFF050608),
        surface = Color(0xFF161922),
        primary = Color(0xFF38BDF8),
        secondary = Color(0xFFA78BFA),
        tertiary = Color(0xFF34D399),
        borderAccent = Color(0xFF38BDF8)
    ),
    // 42. Frosted Arctic Glass
    ThemeEngine.liquidGlassLightPreset(
        id = "frosted_arctic_glass",
        name = "Frosted Arctic Glass",
        bgTop = Color(0xFFE0F2FE),
        bgMid = Color(0xFFF0F9FF),
        bgBot = Color(0xFFDCEEFB),
        surface = Color(0xFFF8FCFF),
        primary = Color(0xFF0284C7),
        secondary = Color(0xFF06B6D4),
        tertiary = Color(0xFF3B82F6),
        textPrimary = Color(0xFF0C2438),
        textSecondary = Color(0xFF476985)
    ),
    // 43. Cyber Neon Liquid
    ThemeEngine.liquidGlassDarkPreset(
        id = "cyber_neon_liquid",
        name = "Cyber Neon Liquid",
        bgTop = Color(0xFF070314),
        bgMid = Color(0xFF0D0826),
        bgBot = Color(0xFF05020F),
        surface = Color(0xFF161038),
        primary = Color(0xFF00F5D4),
        secondary = Color(0xFFFF007F),
        tertiary = Color(0xFFFEE440),
        borderAccent = Color(0xFF00F5D4)
    ),
    // 44. Smoked Quartz Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "smoked_quartz_glass",
        name = "Smoked Quartz Glass",
        bgTop = Color(0xFF141214),
        bgMid = Color(0xFF1E1B1E),
        bgBot = Color(0xFF0E0C0E),
        surface = Color(0xFF2A262A),
        primary = Color(0xFFE2B887),
        secondary = Color(0xFFA8A29E),
        tertiary = Color(0xFFD4A373),
        borderAccent = Color(0xFFE2B887)
    ),
    // 45. Midnight Velvet Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "midnight_velvet_glass",
        name = "Midnight Velvet Glass",
        bgTop = Color(0xFF0B0719),
        bgMid = Color(0xFF140D2E),
        bgBot = Color(0xFF070411),
        surface = Color(0xFF1F1644),
        primary = Color(0xFFC084FC),
        secondary = Color(0xFFF472B6),
        tertiary = Color(0xFF818CF8),
        borderAccent = Color(0xFFC084FC)
    ),
    // 46. Aurora Borealis Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "aurora_borealis_glass",
        name = "Aurora Borealis Glass",
        bgTop = Color(0xFF04141A),
        bgMid = Color(0xFF071F28),
        bgBot = Color(0xFF0A1228),
        surface = Color(0xFF0F2C38),
        primary = Color(0xFF2EE59D),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFFA855F7),
        borderAccent = Color(0xFF2EE59D)
    ),
    // 47. Crystal Prism Liquid
    ThemeEngine.liquidGlassLightPreset(
        id = "crystal_prism_liquid",
        name = "Crystal Prism Liquid",
        bgTop = Color(0xFFF3E8FF),
        bgMid = Color(0xFFF8FAFC),
        bgBot = Color(0xFFE0F7FA),
        surface = Color(0xFFFFFFFF),
        primary = Color(0xFF7C3AED),
        secondary = Color(0xFF06B6D4),
        tertiary = Color(0xFFEC4899),
        textPrimary = Color(0xFF1E1B4B),
        textSecondary = Color(0xFF5B5578)
    ),
    // 48. Deep Ocean Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "deep_ocean_glass",
        name = "Deep Ocean Glass",
        bgTop = Color(0xFF02111F),
        bgMid = Color(0xFF041C32),
        bgBot = Color(0xFF020D1A),
        surface = Color(0xFF082947),
        primary = Color(0xFF00D2FF),
        secondary = Color(0xFF3A7BD5),
        tertiary = Color(0xFF2DD4BF),
        borderAccent = Color(0xFF00D2FF)
    ),
    // 49. Amber Mercury Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "amber_mercury_glass",
        name = "Amber Mercury Glass",
        bgTop = Color(0xFF140D05),
        bgMid = Color(0xFF1F1508),
        bgBot = Color(0xFF0E0903),
        surface = Color(0xFF2D1F0E),
        primary = Color(0xFFF59E0B),
        secondary = Color(0xFFFBBF24),
        tertiary = Color(0xFFFB923C),
        borderAccent = Color(0xFFF59E0B)
    ),
    // 50. Titanium Mist Glass
    ThemeEngine.liquidGlassLightPreset(
        id = "titanium_mist_glass",
        name = "Titanium Mist Glass",
        bgTop = Color(0xFFE2E8F0),
        bgMid = Color(0xFFF1F5F9),
        bgBot = Color(0xFFDBE2EA),
        surface = Color(0xFFF8FAFC),
        primary = Color(0xFF334155),
        secondary = Color(0xFF0284C7),
        tertiary = Color(0xFF64748B),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569)
    ),
    // 51. Holographic Liquid Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "holographic_liquid_glass",
        name = "Holographic Liquid Glass",
        bgTop = Color(0xFF0D0B1A),
        bgMid = Color(0xFF141126),
        bgBot = Color(0xFF091420),
        surface = Color(0xFF1E1A36),
        primary = Color(0xFF67E8F9),
        secondary = Color(0xFFF0ABFC),
        tertiary = Color(0xFF6EE7B7),
        borderAccent = Color(0xFFF0ABFC)
    ),
    // 52. Carbon Blur Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "carbon_blur_glass",
        name = "Carbon Blur Glass",
        bgTop = Color(0xFF0B0C0E),
        bgMid = Color(0xFF121417),
        bgBot = Color(0xFF08090B),
        surface = Color(0xFF1C1F24),
        primary = Color(0xFF60A5FA),
        secondary = Color(0xFF94A3B8),
        tertiary = Color(0xFF22D3EE),
        borderAccent = Color(0xFF60A5FA)
    ),
    // 53. Emerald Translucent Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "emerald_translucent_glass",
        name = "Emerald Translucent Glass",
        bgTop = Color(0xFF03140E),
        bgMid = Color(0xFF062018),
        bgBot = Color(0xFF020E0A),
        surface = Color(0xFF0B3024),
        primary = Color(0xFF10B981),
        secondary = Color(0xFF34D399),
        tertiary = Color(0xFF2DD4BF),
        borderAccent = Color(0xFF10B981)
    ),
    // 54. Ultraviolet Frost Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "ultraviolet_frost_glass",
        name = "Ultraviolet Frost Glass",
        bgTop = Color(0xFF100720),
        bgMid = Color(0xFF180C2E),
        bgBot = Color(0xFF0B0417),
        surface = Color(0xFF241342),
        primary = Color(0xFFA855F7),
        secondary = Color(0xFFD946EF),
        tertiary = Color(0xFF6366F1),
        borderAccent = Color(0xFFA855F7)
    ),
    // 55. Sapphire Liquid Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "sapphire_liquid_glass",
        name = "Sapphire Liquid Glass",
        bgTop = Color(0xFF050E24),
        bgMid = Color(0xFF0A183B),
        bgBot = Color(0xFF040919),
        surface = Color(0xFF102454),
        primary = Color(0xFF3B82F6),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFF818CF8),
        borderAccent = Color(0xFF3B82F6)
    ),
    // 56. Pearlescent Dark Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "pearlescent_dark_glass",
        name = "Pearlescent Dark Glass",
        bgTop = Color(0xFF12131A),
        bgMid = Color(0xFF191B24),
        bgBot = Color(0xFF0E1016),
        surface = Color(0xFF242733),
        primary = Color(0xFFE2E8F0),
        secondary = Color(0xFFF5D0FE),
        tertiary = Color(0xFFBAE6FD),
        borderAccent = Color(0xFFE2E8F0)
    ),
    // 57. Ruby Refractive Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "ruby_refractive_glass",
        name = "Ruby Refractive Glass",
        bgTop = Color(0xFF19060B),
        bgMid = Color(0xFF260912),
        bgBot = Color(0xFF120408),
        surface = Color(0xFF380F1B),
        primary = Color(0xFFFB7185),
        secondary = Color(0xFFF43F5E),
        tertiary = Color(0xFFFBBF24),
        borderAccent = Color(0xFFFB7185)
    ),
    // 58. Chromatic Aberration Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "chromatic_aberration_glass",
        name = "Chromatic Aberration Glass",
        bgTop = Color(0xFF0A0812),
        bgMid = Color(0xFF110E1E),
        bgBot = Color(0xFF080D14),
        surface = Color(0xFF1B172E),
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFFFF2A85),
        tertiary = Color(0xFFA3E635),
        borderAccent = Color(0xFFFF2A85)
    ),
    // 59. Liquid Mercury Dark
    ThemeEngine.liquidGlassDarkPreset(
        id = "liquid_mercury_dark",
        name = "Liquid Mercury Dark",
        bgTop = Color(0xFF0E1116),
        bgMid = Color(0xFF161B22),
        bgBot = Color(0xFF090B0E),
        surface = Color(0xFF21262D),
        primary = Color(0xFFCBD5E1),
        secondary = Color(0xFF60A5FA),
        tertiary = Color(0xFF94A3B8),
        borderAccent = Color(0xFFCBD5E1)
    ),
    // 60. Bioluminescent Glass
    ThemeEngine.liquidGlassDarkPreset(
        id = "bioluminescent_glass",
        name = "Bioluminescent Glass",
        bgTop = Color(0xFF020D14),
        bgMid = Color(0xFF041724),
        bgBot = Color(0xFF020A12),
        surface = Color(0xFF082436),
        primary = Color(0xFF00FFC6),
        secondary = Color(0xFF00B4D8),
        tertiary = Color(0xFF72EFDD),
        borderAccent = Color(0xFF00FFC6)
    )
)
