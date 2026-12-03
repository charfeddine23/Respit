package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalLiquidGlassOptics
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.agslOpticalGlassSurface
import com.example.util.AppLanguage
import com.example.util.AppStrings

enum class AppWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

fun windowWidthClassFor(maxWidth: Dp): AppWindowWidthClass {
    return when {
        maxWidth >= 840.dp -> AppWindowWidthClass.EXPANDED
        maxWidth >= 600.dp -> AppWindowWidthClass.MEDIUM
        else -> AppWindowWidthClass.COMPACT
    }
}

private data class RailTabSpec(
    val page: AppNavPage,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelKey: String,
    val testTag: String
)

private val railTabs = listOf(
    RailTabSpec(AppNavPage.DASHBOARD, Icons.Filled.GridView, Icons.Outlined.GridView, "nav_dashboard", "nav_rail_dashboard"),
    RailTabSpec(AppNavPage.RECORDS, Icons.Filled.Group, Icons.Outlined.Group, "nav_records", "nav_rail_records"),
    RailTabSpec(AppNavPage.PERMANENCE, Icons.AutoMirrored.Filled.EventNote, Icons.AutoMirrored.Outlined.EventNote, "nav_permanence", "nav_rail_permanence"),
    RailTabSpec(AppNavPage.DATABASE, Icons.AutoMirrored.Filled.FormatListBulleted, Icons.AutoMirrored.Filled.FormatListBulleted, "nav_database", "nav_rail_database"),
    RailTabSpec(AppNavPage.NOTIFICATIONS, Icons.Filled.NotificationsActive, Icons.Outlined.Notifications, "nav_notifications", "nav_rail_notifications"),
    RailTabSpec(AppNavPage.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings", "nav_rail_settings")
)

@Composable
fun AppNavigationRail(
    selectedPage: AppNavPage,
    onSelectPage: (AppNavPage) -> Unit,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    currentLang: AppLanguage,
    notificationsCount: Int,
    isReadOnly: Boolean,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val activeAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val inactiveColor = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val haptic = LocalHapticFeedback.current

    val visibleTabs = remember(isReadOnly) {
        if (isReadOnly) railTabs.filter { it.page != AppNavPage.DATABASE } else railTabs
    }

    val optics = LocalLiquidGlassOptics.current.clamped()
    val fullGlassActive = optics.isFullAppGlassEnabled
    val railRadiusDp = if (fullGlassActive) optics.cornerRadiusDp.dp else 26.dp
    val railShape = RoundedCornerShape(railRadiusDp)

    val containerBg = if (effectiveDark) {
        Color(0xFF0E1824).copy(alpha = 0.84f)
    } else {
        Color.White.copy(alpha = 0.86f)
    }
    val borderBrush = if (fullGlassActive) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.34f + optics.specularRim * 0.62f).coerceIn(0.25f, 0.98f)),
                activeAccent.copy(alpha = (0.24f + optics.accentGlow * 0.52f).coerceIn(0.20f, 0.80f))
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (effectiveDark) 0.16f else 0.92f),
                activeAccent.copy(alpha = if (effectiveDark) 0.22f else 0.16f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
            .width(92.dp)
            .clip(railShape)
            .then(
                if (fullGlassActive) {
                    Modifier.agslOpticalGlassSurface(
                        config = optics,
                        cornerRadius = railRadiusDp,
                        isDark = effectiveDark,
                        accentColor = activeAccent,
                        secondaryColor = preset?.secondary ?: RoyalBlueAccent,
                        minSurfaceAlpha = if (effectiveDark) 0.34f else 0.38f,
                        maxSurfaceAlpha = if (effectiveDark) 0.72f else 0.78f
                    )
                } else {
                    Modifier.background(containerBg)
                }
            )
            .border(
                if (fullGlassActive) (1.0f + optics.specularRim * 0.45f).dp else 1.dp,
                borderBrush,
                railShape
            )
            .testTag("app_navigation_rail"),
        contentAlignment = Alignment.Center
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            contentColor = activeAccent,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
                visibleTabs.forEach { tab ->
                    val isSelected = selectedPage == tab.page
                    val labelText = AppStrings.get(tab.labelKey, currentLang)
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) activeAccent else inactiveColor,
                        animationSpec = if (animationsEnabled) tween(160, easing = FastOutSlowInEasing) else tween(0),
                        label = "railTint_${tab.page.name}"
                    )
                    NavigationRailItem(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(tab.page)
                        },
                        modifier = Modifier.testTag(tab.testTag),
                        icon = {
                            if (tab.page == AppNavPage.NOTIFICATIONS && notificationsCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = RedDanger,
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = if (notificationsCount > 99) "99+" else "$notificationsCount",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = labelText,
                                        tint = tint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = labelText,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = labelText,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        },
                        alwaysShowLabel = true,
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = activeAccent,
                            selectedTextColor = activeAccent,
                            indicatorColor = activeAccent.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                            unselectedIconColor = inactiveColor,
                            unselectedTextColor = inactiveColor
                        )
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
