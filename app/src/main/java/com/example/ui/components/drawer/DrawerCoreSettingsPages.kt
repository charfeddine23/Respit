package com.example.ui.components

import android.content.Context
import com.example.ui.theme.AppThemePreset

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppThemeMode
import com.example.data.LiquidGlassOpticsConfig
import com.example.ui.DashboardStats
import com.example.ui.UndoAction
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.ThemeEngine
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings


@Composable
internal fun SettingsHomePage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    activeThemePreset: AppThemePreset?,
    accentCyan: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    isReadOnly: Boolean,
    isSuperAdmin: Boolean,
    isUserPersonaLocked: Boolean,
    openErrorsCount: Int = 0,
    lastUndo: UndoAction?,
    stats: DashboardStats,
    haptic: HapticFeedback,
    onUndo: () -> Unit,
    onOpenTrashBin: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenDeveloper: () -> Unit,
    onChangeUserPersona: (() -> Unit)?,
    onSelectAccessRoleTab: (AccessRoleHubTab) -> Unit,
    onNavigateTo: (SettingsRoute) -> Unit
) {
val homeScroll = rememberScrollState()
Column(
    modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth()
        .verticalScroll(homeScroll)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(9.dp)
) {
    if (isFullScreenPage && topBarClearance > 0.dp) {
        Spacer(modifier = Modifier.height(topBarClearance))
    }
    val headerPrimary = accentCyan

    val roleItemAccent = when {
        isReadOnly -> EmeraldSuccess
        isSuperAdmin -> PurpleAccent
        else -> RoyalBlueAccent
    }
    val chevronTint = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    DrawerNavigationItem(
        icon = if (isReadOnly) Icons.Default.Person else Icons.Default.AdminPanelSettings,
        iconTint = roleItemAccent,
        title = AppStrings.get("role_switch_title", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = {
            onSelectAccessRoleTab(AccessRoleHubTab.OVERVIEW)
            onNavigateTo(SettingsRoute.ACCESS_ROLE)
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_switch_role"
    )

    if (isReadOnly && !isUserPersonaLocked && onChangeUserPersona != null) {
        DrawerNavigationItem(
            icon = Icons.Default.Person,
            iconTint = accentCyan,
            title = AppStrings.get("user_select_persona_change_title", currentLang),
            subtitle = null,
            isDarkMode = isDarkMode,
            haptic = haptic,
            onClick = onChangeUserPersona,
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = chevronTint,
                    modifier = Modifier.size(20.dp)
                )
            },
            testTag = "settings_nav_user_persona"
        )
    }

    // Conditional Undo pill only when an undo action exists and not read-only
    AnimatedVisibility(
        visible = !isReadOnly && lastUndo != null,
        enter = fadeIn(tween(200)) + expandVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 380f,
                visibilityThreshold = IntSize.VisibilityThreshold
            )
        ),
        exit = fadeOut(tween(140)) + shrinkVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 440f,
                visibilityThreshold = IntSize.VisibilityThreshold
            )
        )
    ) {
        DrawerNavigationItem(
            icon = Icons.AutoMirrored.Filled.Undo,
            iconTint = AmberWarning,
            title = AppStrings.get("undo_btn", currentLang),
            subtitle = null,
            isDarkMode = isDarkMode,
            haptic = haptic,
            onClick = onUndo,
            testTag = "drawer_undo_item"
        )
    }

    DrawerNavigationItem(
        icon = Icons.Default.Language,
        iconTint = accentCyan,
        title = AppStrings.get("settings_cat_language", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = { onNavigateTo(SettingsRoute.LANGUAGE) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_language"
    )

    // SECTION 2: Security, Alerts & Data Management
    LiquidGlassSectionHighlight(
        title = AppStrings.get("settings_sec_security", currentLang),
        icon = Icons.Default.Shield,
        accent = EmeraldSuccess,
        isDark = effectiveDark
    )

    DrawerNavigationItem(
        icon = Icons.Default.Shield,
        iconTint = EmeraldSuccess,
        title = AppStrings.get("settings_cat_security", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = { onNavigateTo(SettingsRoute.SECURITY) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_security"
    )

    DrawerNavigationItem(
        icon = Icons.Default.NotificationsActive,
        iconTint = headerPrimary,
        title = AppStrings.get("settings_cat_notifications", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = { onNavigateTo(SettingsRoute.NOTIFICATIONS) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_notifications"
    )

    if (!isReadOnly) {
        DrawerNavigationItem(
            icon = Icons.Default.DeleteSweep,
            iconTint = CoralRedAccent,
            title = AppStrings.get("trash_bin_title", currentLang),
            subtitle = null,
            isDarkMode = isDarkMode,
            haptic = haptic,
            onClick = onOpenTrashBin,
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = chevronTint,
                    modifier = Modifier.size(20.dp)
                )
            },
            testTag = "settings_nav_trash_bin"
        )
    }

    DrawerNavigationItem(
        icon = Icons.Default.Palette,
        iconTint = headerPrimary,
        title = AppStrings.get("settings_cat_appearance", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = { onNavigateTo(SettingsRoute.APPEARANCE) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_appearance"
    )

    DrawerNavigationItem(
        icon = Icons.Default.CloudSync,
        iconTint = RoyalBlueAccent,
        title = AppStrings.get("settings_cat_backup", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = { onNavigateTo(SettingsRoute.BACKUP_RESTORE) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "settings_nav_backup_restore"
    )

    // SECTION 4: Updates & About
    LiquidGlassSectionHighlight(
        title = AppStrings.get("settings_sec_about", currentLang),
        icon = Icons.Default.Info,
        accent = accentCyan,
        isDark = effectiveDark
    )

    DrawerNavigationItem(
        icon = Icons.Default.RocketLaunch,
        iconTint = accentCyan,
        title = AppStrings.get("update_menu_title", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = onCheckUpdate,
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "drawer_update_item"
    )

    DrawerNavigationItem(
        icon = Icons.Default.Info,
        iconTint = RoyalBlueAccent,
        title = AppStrings.get("developer_info", currentLang),
        subtitle = null,
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = onOpenDeveloper,
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "drawer_developer_item"
    )

    if (isSuperAdmin && !isReadOnly) {
        DrawerNavigationItem(
            icon = Icons.Default.BugReport,
            iconTint = RedDanger,
            title = AppStrings.get("super_admin_errors_tab", currentLang),
            subtitle = null,
            isDarkMode = isDarkMode,
            haptic = haptic,
            onClick = { onNavigateTo(SettingsRoute.ERRORS) },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (openErrorsCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = RedDanger.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                        ) {
                            Text(
                                text = openErrorsCount.toString(),
                                color = RedDanger,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = chevronTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            testTag = "drawer_errors_item"
        )
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Compact Liquid Glass Unit Overview Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(20.dp),
                elevation = 4.dp,
                isDark = effectiveDark,
                cornerRadius = 20.dp
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(headerPrimary)
            )
            Text(
                text = AppStrings.get("drawer_quick_stats", currentLang),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SidebarStatBadge(AppStrings.get("stat_total", currentLang), "${stats.total}", headerPrimary, isDarkMode, Modifier.weight(1f))
            SidebarStatBadge(AppStrings.get("stat_on_leave", currentLang), "${stats.atHome}", RoyalBlueAccent, isDarkMode, Modifier.weight(1f))
            SidebarStatBadge(AppStrings.get("stat_returning_today", currentLang), "${stats.returningToday}", AmberWarning, isDarkMode, Modifier.weight(1f))
            SidebarStatBadge(AppStrings.get("stat_overdue", currentLang), "${stats.overdue}", Color(0xFFDC2626), isDarkMode, Modifier.weight(1f))
        }
    }

    if (isFullScreenPage) {
        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
    }
}
}

@Composable
internal fun SettingsLanguagePage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    activeThemePreset: AppThemePreset?,
    accentCyan: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    haptic: HapticFeedback,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
val langScroll = rememberScrollState()
Column(
    modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth()
        .verticalScroll(langScroll)
        .padding(16.dp)
        .testTag("settings_language_page"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
) {
    if (isFullScreenPage && topBarClearance > 0.dp) {
        Spacer(modifier = Modifier.height(topBarClearance))
    }
    SettingsSubPageHeader(
        title = AppStrings.get("language", currentLang),
        subtitle = AppStrings.get("select_language", currentLang),
        icon = Icons.Default.Language,
        accentColor = accentCyan,
        isDarkMode = isDarkMode,
        backContentDesc = AppStrings.get("back", currentLang),
        haptic = haptic,
        onBack = onBack
    )

    val languageChoices = listOf(
        Triple(
            AppLanguage.ARABIC,
            AppStrings.get("lang_ar_title", currentLang),
            AppStrings.get("lang_ar_sub", currentLang)
        ),
        Triple(
            AppLanguage.TAMAZIGHT,
            AppStrings.get("lang_tzm_title", currentLang),
            AppStrings.get("lang_tzm_sub", currentLang)
        ),
        Triple(
            AppLanguage.FRENCH,
            AppStrings.get("lang_fr_title", currentLang),
            AppStrings.get("lang_fr_sub", currentLang)
        ),
        Triple(
            AppLanguage.ENGLISH,
            AppStrings.get("lang_en_title", currentLang),
            AppStrings.get("lang_en_sub", currentLang)
        )
    )

    languageChoices.forEach { (lang, title, subtitle) ->
        val isSelected = currentLang == lang
        val badgeCode = when (lang) {
            AppLanguage.ARABIC -> "AR"
            AppLanguage.TAMAZIGHT -> "ⵜⵎ"
            AppLanguage.FRENCH -> "FR"
            AppLanguage.ENGLISH -> "EN"
        }
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectLanguage(lang)
            },
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .liquidGlassPanel(
                    shape = RoundedCornerShape(18.dp),
                    cornerRadius = 18.dp,
                    isDark = activeThemePreset?.isDark ?: isDarkMode,
                    accent = accentCyan,
                    secondaryAccent = RoyalBlueAccent,
                    isSelected = isSelected,
                    softTintWhenSelected = true
                )
                .testTag("lang_option_${lang.code}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(13.dp),
                            cornerRadius = 13.dp,
                            isDark = activeThemePreset?.isDark ?: isDarkMode,
                            accent = accentCyan,
                            secondaryAccent = RoyalBlueAccent,
                            isSelected = isSelected,
                            softTintWhenSelected = !isSelected
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCode,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isSelected) Color.White else accentCyan
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeThemePreset?.textPrimary ?: if (isDarkMode) Color.White else SlateTextPrimary
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = activeThemePreset?.textSecondary ?: if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = AppStrings.get("theme_engine_active", currentLang),
                        tint = accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (isFullScreenPage) {
        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
    }
}
}
