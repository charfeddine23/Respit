package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppThemeMode
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainTopBar(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isLivingLuxuryMode: Boolean,
    isFitToScreenEnabled: Boolean,
    isExpandedListDetail: Boolean,
    selectedNavPage: AppNavPage,
    notificationsCount: Int,
    appUpdateState: AppUpdateState,
    backdropLayer: GraphicsLayer,
    backdropOffsetInRoot: Offset,
    onOpenNotifications: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    recordsHeroSubtitle: String = "",
    recordsHeroTitle: String = "",
    isRecordsSearchActive: Boolean = false,
    onToggleRecordsSearch: () -> Unit = {},
    currentThemeMode: AppThemeMode = if (isDarkMode) AppThemeMode.DARK else AppThemeMode.LIGHT,
    isCustomThemeSelected: Boolean = false
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        val topPreset = LocalThemePreset.current
        val isSapphireHome = selectedNavPage == AppNavPage.DASHBOARD
        val effectiveTopDark = isSapphireHome || (topPreset?.isDark ?: isDarkMode)
        val topActiveAccent = if (isSapphireHome) SapphireHomePalette.ElectricBlue else (topPreset?.primary ?: if (effectiveTopDark) CyanGlow else VibrantCyan)
        val isLivingHeader = isLivingLuxuryMode && isDynamicAnimationsEnabled
        val contentPrimary = if (isSapphireHome) Color.White else (topPreset?.textPrimary ?: if (effectiveTopDark) Color.White else SlateTextPrimary)
        val contentSecondary = if (isSapphireHome) SapphireHomePalette.SlateCool else (topPreset?.textSecondary ?: if (effectiveTopDark) Color(0xFF94A3B8) else SlateTextSecondary)
        val logoTint = if (effectiveTopDark) Color.White else contentPrimary
        val unifiedLogoBoxSize = 50.dp
        val unifiedLogoImgSize = 42.dp

        val localDensity = LocalDensity.current
        val liveStatusBarTopPx = WindowInsets.statusBars.getTop(localDensity)
        val ignoringVisStatusBarTopPx = WindowInsets.statusBarsIgnoringVisibility.getTop(localDensity)
        val cutoutTopPx = WindowInsets.displayCutout.getTop(localDensity)
        var cachedStatusBarTopPx by remember { mutableIntStateOf(0) }
        val observedStatusBarTopPx = maxOf(liveStatusBarTopPx, ignoringVisStatusBarTopPx)
        if (observedStatusBarTopPx > cachedStatusBarTopPx) {
            cachedStatusBarTopPx = observedStatusBarTopPx
        }
        val preservedStatusBarTopDp = remember(
            observedStatusBarTopPx,
            cachedStatusBarTopPx,
            cutoutTopPx,
            isFitToScreenEnabled,
            localDensity
        ) {
            val fallbackTopPx = if (observedStatusBarTopPx == 0 && cachedStatusBarTopPx == 0 && isFitToScreenEnabled) {
                with(localDensity) { 24.dp.roundToPx() }
            } else {
                0
            }
            val effectiveTopPx = maxOf(observedStatusBarTopPx, cachedStatusBarTopPx, cutoutTopPx, fallbackTopPx)
            with(localDensity) { effectiveTopPx.toDp() }
        }

        val headerBreath = if (isLivingHeader) {
            val inf = rememberInfiniteTransition(label = "livingHeaderLogo")
            val p by inf.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "headerLogoBreath"
            )
            p
        } else 0f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Transparent)
        ) {
            TopBarFadeToBlurOverlay(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("top_bar_fade_to_blur"),
                isDarkMode = effectiveTopDark,
                backdropLayer = backdropLayer,
                backdropOffsetInRoot = backdropOffsetInRoot
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = preservedStatusBarTopDp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                val isCompactWidth = maxWidth < 380.dp
                LiquidGlassFloatingCapsule(
                    modifier = Modifier
                        .widthIn(max = if (isExpandedListDetail) 1240.dp else 680.dp)
                        .fillMaxWidth()
                        .testTag("top_bar_glass_capsule"),
                    isDarkMode = effectiveTopDark,
                    activeAccent = topActiveAccent,
                    isLiving = isLivingHeader,
                    backdropLayer = backdropLayer,
                    backdropOffsetInRoot = backdropOffsetInRoot,
                    isSapphireStyle = isSapphireHome
                ) {
                    val hasAvailableUpdate = appUpdateState is AppUpdateState.UpdateAvailable ||
                        appUpdateState is AppUpdateState.Downloading ||
                        appUpdateState is AppUpdateState.ReadyToInstall
                    val compactTopMode = isCompactWidth || hasAvailableUpdate
                    val isArabicTitle = currentLang == AppLanguage.ARABIC
                    val unifiedRowHorizPadding = if (compactTopMode) 10.dp else 12.dp
                    val unifiedRowVertPadding = 8.dp
                    val unifiedRowSpacing = if (compactTopMode) 4.dp else 6.dp
                    val unifiedLogoTitleSpacing = if (compactTopMode) 8.dp else 10.dp
                    val unifiedActionsSpacing = if (compactTopMode) 2.dp else 4.dp
                    val unifiedSubtitleFontSize = if (compactTopMode) 11.sp else 11.5.sp
                    val unifiedTitleStyle = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = if (isArabicTitle) KufiArabicBrandFontFamily else FontFamily.Default,
                        fontSize = when {
                            compactTopMode && isArabicTitle -> 16.5.sp
                            compactTopMode -> 15.5.sp
                            isArabicTitle -> 19.sp
                            else -> 18.5.sp
                        },
                        lineHeight = when {
                            compactTopMode && isArabicTitle -> 21.sp
                            compactTopMode -> 20.sp
                            isArabicTitle -> 24.sp
                            else -> 23.sp
                        }
                    )

                    if (selectedNavPage == AppNavPage.RECORDS) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = unifiedRowHorizPadding,
                                    vertical = unifiedRowVertPadding
                                )
                                .testTag("personnel_hero_header"),
                            horizontalArrangement = Arrangement.spacedBy(unifiedRowSpacing),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(unifiedLogoTitleSpacing),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(unifiedLogoBoxSize)
                                        .graphicsLayer {
                                            if (isLivingHeader) {
                                                val s = 1f + 0.036f * headerBreath
                                                scaleX = s
                                                scaleY = s
                                            }
                                        }
                                        .testTag("top_bar_app_logo"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.app_logo),
                                        contentDescription = AppStrings.get("app_icon_desc", currentLang),
                                        contentScale = ContentScale.Fit,
                                        colorFilter = ColorFilter.tint(logoTint),
                                        modifier = Modifier.size(unifiedLogoImgSize)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = recordsHeroSubtitle.ifBlank {
                                            AppStrings.get("personnel_header_greeting", currentLang)
                                        },
                                        fontSize = unifiedSubtitleFontSize,
                                        fontWeight = FontWeight.Medium,
                                        color = contentSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = recordsHeroTitle.ifBlank {
                                            AppStrings.get("app_title", currentLang)
                                        },
                                        style = unifiedTitleStyle,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(unifiedActionsSpacing)
                            ) {
                                HeroLiquidGlassIconButton(
                                    onClick = onToggleRecordsSearch,
                                    isDarkMode = effectiveTopDark,
                                    activeAccent = topActiveAccent,
                                    isSelected = isRecordsSearchActive,
                                    backdropLayer = backdropLayer,
                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                    modifier = Modifier.testTag("records_search_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = AppStrings.get("search_label", currentLang),
                                        tint = if (isRecordsSearchActive) topActiveAccent else contentPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                HeroLiquidGlassIconButton(
                                    onClick = onOpenNotifications,
                                    isDarkMode = effectiveTopDark,
                                    activeAccent = if (notificationsCount > 0) RedDanger else topActiveAccent,
                                    isSelected = false,
                                    backdropLayer = backdropLayer,
                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                    modifier = Modifier.testTag("records_notifications_button")
                                ) {
                                    if (notificationsCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = RedDanger,
                                                    contentColor = Color.White
                                                ) {
                                                    Text(
                                                        text = if (notificationsCount > 99) "99+" else "$notificationsCount",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Notifications,
                                                contentDescription = AppStrings.get("notifications_page_title", currentLang),
                                                tint = contentPrimary,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = AppStrings.get("notifications_page_title", currentLang),
                                            tint = contentPrimary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val pageLabelKey = when (selectedNavPage) {
                            AppNavPage.DASHBOARD -> "page_home_title"
                            AppNavPage.RECORDS -> "page_records_title"
                            AppNavPage.PERMANENCE -> "permanence_title"
                            AppNavPage.DATABASE -> "page_database_title"
                            AppNavPage.ANALYTICS -> "page_statistics_title"
                            AppNavPage.ELIGIBLE -> "page_eligible_title"
                            AppNavPage.SETTINGS -> "page_settings_title"
                            AppNavPage.NOTIFICATIONS -> "notifications_page_title"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = unifiedRowHorizPadding,
                                    vertical = unifiedRowVertPadding
                                ),
                            horizontalArrangement = Arrangement.spacedBy(unifiedRowSpacing),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(unifiedLogoTitleSpacing),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("app_title_row")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(unifiedLogoBoxSize)
                                        .graphicsLayer {
                                            if (isLivingHeader) {
                                                val s = 1f + 0.036f * headerBreath
                                                scaleX = s
                                                scaleY = s
                                            }
                                        }
                                        .testTag("top_bar_app_logo"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.app_logo),
                                        contentDescription = AppStrings.get("app_icon_desc", currentLang),
                                        contentScale = ContentScale.Fit,
                                        colorFilter = ColorFilter.tint(logoTint),
                                        modifier = Modifier.size(unifiedLogoImgSize)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = AppStrings.get(pageLabelKey, currentLang),
                                        fontSize = unifiedSubtitleFontSize,
                                        fontWeight = FontWeight.Medium,
                                        color = contentSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (selectedNavPage == AppNavPage.PERMANENCE) {
                                            Modifier.testTag("permanence_screen_title")
                                        } else {
                                            Modifier
                                        }
                                    )
                                    Text(
                                        text = AppStrings.get("app_title", currentLang),
                                        style = unifiedTitleStyle,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (compactTopMode) 2.dp else 4.dp)
                            ) {

                                AnimatedVisibility(
                                    visible = hasAvailableUpdate,
                                    enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + scaleIn(
                                        initialScale = 0.86f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    ),
                                    exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.86f)
                                ) {
                                    HeaderUpdateDownloadButton(
                                        updateState = appUpdateState,
                                        isDarkMode = effectiveTopDark,
                                        accentColor = topActiveAccent,
                                        contentTint = contentPrimary,
                                        backdropLayer = backdropLayer,
                                        backdropOffsetInRoot = backdropOffsetInRoot,
                                        contentDescription = AppStrings.get("update_top_banner_desc", currentLang),
                                        onClick = onOpenUpdateDialog
                                    )
                                }

                                val isNotifOpen = selectedNavPage == AppNavPage.NOTIFICATIONS
                                HeroLiquidGlassIconButton(
                                    onClick = onOpenNotifications,
                                    isDarkMode = effectiveTopDark,
                                    activeAccent = if (isNotifOpen || notificationsCount > 0) RedDanger else topActiveAccent,
                                    isSelected = isNotifOpen,
                                    backdropLayer = backdropLayer,
                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                    modifier = Modifier.testTag("header_notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (notificationsCount > 0) {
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
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isNotifOpen) Icons.Default.NotificationsActive else Icons.Outlined.Notifications,
                                            contentDescription = AppStrings.get("header_notifications_desc", currentLang),
                                            tint = if (isNotifOpen) RedDanger else contentPrimary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                val isCustomThemeActive = isCustomThemeSelected && topPreset != null
                                val isAutoModeActive = !isCustomThemeActive && currentThemeMode == AppThemeMode.AUTO
                                val isDarkModeActive = !isCustomThemeActive && !isAutoModeActive && (currentThemeMode == AppThemeMode.DARK || effectiveTopDark)
                                HeroLiquidGlassIconButton(
                                    onClick = onCycleTheme,
                                    isDarkMode = effectiveTopDark,
                                    activeAccent = when {
                                        isCustomThemeActive -> topPreset.primary
                                        isAutoModeActive -> topActiveAccent
                                        isDarkModeActive -> AmberWarning
                                        else -> topActiveAccent
                                    },
                                    isSelected = isCustomThemeActive,
                                    backdropLayer = backdropLayer,
                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                    modifier = Modifier.testTag("header_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isCustomThemeActive -> Icons.Outlined.Palette
                                            isAutoModeActive -> Icons.Outlined.BrightnessAuto
                                            isDarkModeActive -> Icons.Outlined.DarkMode
                                            else -> Icons.Outlined.WbSunny
                                        },
                                        contentDescription = when {
                                            isCustomThemeActive -> AppStrings.get("theme_custom_mode", currentLang)
                                            isAutoModeActive -> AppStrings.get("theme_auto_btn", currentLang)
                                            isDarkModeActive -> AppStrings.get("theme_dark", currentLang)
                                            else -> AppStrings.get("theme_light", currentLang)
                                        },
                                        tint = when {
                                            isSapphireHome -> Color(0xFFFACC15)
                                            isCustomThemeActive -> topPreset.primary
                                            isAutoModeActive -> topActiveAccent
                                            isDarkModeActive -> AmberWarning
                                            else -> contentPrimary
                                        },
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun stripLeadingEmojiPrefix(label: String): String {
    val trimmed = label.trim()
    val firstSpace = trimmed.indexOf(' ')
    if (firstSpace <= 0) return trimmed
    val prefix = trimmed.substring(0, firstSpace)
    return if (prefix.none { it.isLetterOrDigit() }) {
        trimmed.substring(firstSpace + 1).trimStart()
    } else {
        trimmed
    }
}

@Composable
private fun HeaderUpdateDownloadButton(
    updateState: AppUpdateState,
    isDarkMode: Boolean,
    accentColor: Color,
    contentTint: Color,
    backdropLayer: GraphicsLayer,
    backdropOffsetInRoot: Offset,
    contentDescription: String,
    onClick: () -> Unit
) {
    val isReady = updateState is AppUpdateState.ReadyToInstall
    val isDownloading = updateState is AppUpdateState.Downloading
    val resolvedAccent = if (isReady) EmeraldSuccess else accentColor

    HeroLiquidGlassIconButton(
        onClick = onClick,
        isDarkMode = isDarkMode,
        activeAccent = resolvedAccent,
        isSelected = isReady || isDownloading,
        backdropLayer = backdropLayer,
        backdropOffsetInRoot = backdropOffsetInRoot,
        modifier = Modifier.testTag("header_update_download_button")
    ) {
        when {
            isDownloading -> {
                if (updateState.totalBytes > 0L) {
                    val smoothProgress by animateFloatAsState(
                        targetValue = updateState.progress.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                        label = "topBarDownloadProgress"
                    )
                    CircularProgressIndicator(
                        progress = { smoothProgress },
                        color = contentTint,
                        trackColor = contentTint.copy(alpha = 0.28f),
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = contentTint,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = contentDescription,
                    tint = contentTint,
                    modifier = Modifier.size(14.dp)
                )
            }
            isReady -> {
                Icon(
                    imageVector = Icons.Default.DownloadDone,
                    contentDescription = contentDescription,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(20.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = contentDescription,
                    tint = contentTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

