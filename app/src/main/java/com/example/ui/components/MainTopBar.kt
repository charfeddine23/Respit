package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LiquidGlassLabHeaderButton
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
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
    onOpenUpdateDialog: () -> Unit
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        val topPreset = LocalThemePreset.current
        val effectiveTopDark = topPreset?.isDark ?: isDarkMode
        val topActiveAccent = topPreset?.primary ?: if (effectiveTopDark) CyanGlow else VibrantCyan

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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = preservedStatusBarTopDp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = if (isExpandedListDetail) 1240.dp else 680.dp)
                        .fillMaxWidth()
                        .testTag("top_bar_glass_capsule"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 2.dp)
                            .testTag("app_title_row")
                    ) {
                        val isLivingHeader = isLivingLuxuryMode && isDynamicAnimationsEnabled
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

                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = AppStrings.get("app_icon_desc", currentLang),
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(topActiveAccent),
                            modifier = Modifier
                                .size(width = 52.dp, height = 42.dp)
                                .graphicsLayer {
                                    if (isLivingHeader) {
                                        val s = 1f + 0.042f * headerBreath
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                                .testTag("top_bar_app_logo")
                        )

                        val isArabicTitle = currentLang == AppLanguage.ARABIC
                        val pageLabelKey = when (selectedNavPage) {
                            AppNavPage.DASHBOARD -> "page_home_title"
                            AppNavPage.RECORDS -> "page_records_title"
                            AppNavPage.PERMANENCE -> "page_calendar_title"
                            AppNavPage.DATABASE -> "page_database_title"
                            AppNavPage.ANALYTICS -> "page_statistics_title"
                            AppNavPage.SETTINGS -> "page_settings_title"
                            AppNavPage.NOTIFICATIONS -> "notifications_page_title"
                        }
                        val inkPrimary = topPreset?.textPrimary ?: if (effectiveTopDark) Color.White else SlateTextPrimary
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = AppStrings.get("app_title", currentLang),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = if (isArabicTitle) KufiArabicBrandFontFamily else FontFamily.Default,
                                    fontSize = if (isArabicTitle) 21.sp else 20.sp,
                                    lineHeight = if (isArabicTitle) 26.sp else 25.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = topActiveAccent.copy(alpha = if (effectiveTopDark) 0.16f else 0.10f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = AppStrings.get(pageLabelKey, currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = topActiveAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val hasAvailableUpdate = appUpdateState is AppUpdateState.UpdateAvailable ||
                            appUpdateState is AppUpdateState.Downloading ||
                            appUpdateState is AppUpdateState.ReadyToInstall

                        AnimatedVisibility(
                            visible = hasAvailableUpdate,
                            enter = fadeIn(tween(260)) + scaleIn(
                                initialScale = 0.72f,
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.75f)
                        ) {
                            HeaderUpdateDownloadButton(
                                updateState = appUpdateState,
                                isDarkMode = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled,
                                contentDescription = AppStrings.get("update_top_banner_desc", currentLang),
                                onClick = onOpenUpdateDialog
                            )
                        }

                        val isNotifOpen = selectedNavPage == AppNavPage.NOTIFICATIONS
                        val iconInk = topPreset?.textPrimary ?: if (effectiveTopDark) Color.White else SlateTextPrimary
                        LiquidGlassLabHeaderButton(
                            onClick = onOpenNotifications,
                            isDarkMode = effectiveTopDark,
                            activeAccent = if (isNotifOpen) RedDanger else topActiveAccent,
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
                                    tint = if (isNotifOpen) RedDanger else iconInk,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        val isCustomThemeActive = topPreset != null
                        LiquidGlassLabHeaderButton(
                            onClick = onCycleTheme,
                            isDarkMode = effectiveTopDark,
                            activeAccent = when {
                                isCustomThemeActive -> topPreset.primary
                                isDarkMode -> AmberWarning
                                else -> topActiveAccent
                            },
                            backdropLayer = backdropLayer,
                            backdropOffsetInRoot = backdropOffsetInRoot,
                            modifier = Modifier.testTag("header_theme_toggle")
                        ) {
                            Icon(
                                imageVector = when {
                                    isCustomThemeActive -> Icons.Outlined.Palette
                                    isDarkMode -> Icons.Outlined.DarkMode
                                    else -> Icons.Outlined.WbSunny
                                },
                                contentDescription = when {
                                    isCustomThemeActive -> AppStrings.get("theme_custom_mode", currentLang)
                                    isDarkMode -> AppStrings.get("theme_dark", currentLang)
                                    else -> AppStrings.get("theme_light", currentLang)
                                },
                                tint = when {
                                    isCustomThemeActive -> topPreset.primary
                                    isDarkMode -> AmberWarning
                                    else -> iconInk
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
    animationsEnabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
        } else {
            tween(durationMillis = 0)
        },
        label = "headerDownloadScale"
    )

    val shape = RoundedCornerShape(14.dp)
    val isReady = updateState is AppUpdateState.ReadyToInstall
    val isDownloading = updateState is AppUpdateState.Downloading
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentColor = if (isReady) EmeraldSuccess else (preset?.primary ?: MaterialTheme.colorScheme.primary)

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .liquidGlass(
                shape = shape,
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 14.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = contentDescription
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag("header_update_download_button"),
        contentAlignment = Alignment.Center
    ) {
        when {
            isDownloading -> {
                if (updateState.totalBytes > 0L) {
                    CircularProgressIndicator(
                        progress = { updateState.progress.coerceIn(0f, 1f) },
                        color = accentColor,
                        trackColor = accentColor.copy(alpha = 0.22f),
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = contentDescription,
                    tint = accentColor,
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
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
