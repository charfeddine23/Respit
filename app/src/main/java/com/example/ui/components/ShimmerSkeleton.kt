package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.util.AppLanguage
import com.example.util.AppStrings

/**
 * Returns true when data is currently unavailable AND cloud sync is actively loading,
 * offline, or encountering a sync error.
 * Guests with no cloud account and synced-but-empty workspaces keep normal empty states
 * so users can always create their first record.
 */
fun shouldShowCloudShimmer(
    isDataEmpty: Boolean,
    cloudSyncState: CloudSyncStatusSnapshot
): Boolean = isDataEmpty && (
    cloudSyncState.phase == CloudSyncPhase.SYNCING ||
        cloudSyncState.phase == CloudSyncPhase.OFFLINE_PENDING ||
        cloudSyncState.phase == CloudSyncPhase.ERROR
    )

@Composable
fun rememberGlassShimmerBrush(
    isDark: Boolean,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current
): Brush {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val baseColor = if (effectiveDark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        SlateTextPrimary.copy(alpha = 0.07f)
    }
    val highlightColor = if (effectiveDark) {
        (preset?.primary ?: CyanGlow).copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }
    val midColor = if (effectiveDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        (preset?.primary ?: RoyalBlueAccent).copy(alpha = 0.12f)
    }

    if (!animationsEnabled) {
        return Brush.linearGradient(colors = listOf(baseColor, midColor, baseColor))
    }

    val transition = rememberInfiniteTransition(label = "glass_shimmer")
    val translate by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glass_shimmer_translate"
    )
    return Brush.linearGradient(
        colors = listOf(baseColor, midColor, highlightColor, midColor, baseColor),
        start = Offset(translate, 0f),
        end = Offset(translate + 380f, 220f)
    )
}

@Composable
fun ShimmerBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun ShimmerCloudStatusBanner(
    cloudSyncState: CloudSyncStatusSnapshot,
    currentLang: AppLanguage,
    isDark: Boolean,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val (accent, icon, messageKey) = when (cloudSyncState.phase) {
        CloudSyncPhase.SYNCING -> Triple(
            preset?.primary ?: CyanGlow,
            Icons.Default.CloudSync,
            "cloud_sync_syncing"
        )
        CloudSyncPhase.OFFLINE_PENDING -> Triple(
            AmberWarning,
            Icons.Default.CloudOff,
            "cloud_sync_offline"
        )
        CloudSyncPhase.ERROR -> Triple(
            RedDanger,
            Icons.Default.ErrorOutline,
            "cloud_sync_error"
        )
        else -> Triple(
            preset?.primary ?: RoyalBlueAccent,
            Icons.Default.CloudSync,
            "cloud_sync_syncing"
        )
    }
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val showRetry = onRetry != null && (
        cloudSyncState.phase == CloudSyncPhase.OFFLINE_PENDING ||
            cloudSyncState.phase == CloudSyncPhase.ERROR
        )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (effectiveDark) 0.14f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("shimmer_cloud_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = AppStrings.get(messageKey, currentLang),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (showRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("shimmer_cloud_retry_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get("update_btn_retry", currentLang),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShimmerCardContainer(
    isDark: Boolean,
    cornerRadius: Dp = 20.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (effectiveDark) {
        Color.White.copy(alpha = 0.045f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }
    val borderColor = if (effectiveDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        SlateTextSecondary.copy(alpha = 0.14f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
fun PersonnelCardSkeletonList(
    count: Int = 5,
    isDark: Boolean,
    cloudSyncState: CloudSyncStatusSnapshot? = null,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    onRetry: (() -> Unit)? = null,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    testTag: String = "personnel_shimmer_skeleton",
    modifier: Modifier = Modifier
) {
    val brush = rememberGlassShimmerBrush(isDark = isDark, animationsEnabled = animationsEnabled)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (cloudSyncState != null) {
            ShimmerCloudStatusBanner(
                cloudSyncState = cloudSyncState,
                currentLang = currentLang,
                isDark = isDark,
                onRetry = onRetry
            )
        }
        repeat(count.coerceAtLeast(1)) {
            ShimmerCardContainer(isDark = isDark) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShimmerBox(brush = brush, modifier = Modifier.size(46.dp), shape = CircleShape)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.62f).height(14.dp))
                            ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.40f).height(11.dp))
                        }
                        ShimmerBox(
                            brush = brush,
                            modifier = Modifier.width(64.dp).height(24.dp),
                            shape = CircleShape
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShimmerBox(brush = brush, modifier = Modifier.weight(1f).height(28.dp), shape = RoundedCornerShape(10.dp))
                        ShimmerBox(brush = brush, modifier = Modifier.weight(1f).height(28.dp), shape = RoundedCornerShape(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun GenericListSkeleton(
    count: Int = 4,
    isDark: Boolean,
    showStatusBanner: Boolean = false,
    cloudSyncState: CloudSyncStatusSnapshot? = null,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    statusLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    testTag: String = "generic_shimmer_skeleton",
    modifier: Modifier = Modifier
) {
    val brush = rememberGlassShimmerBrush(isDark = isDark, animationsEnabled = animationsEnabled)
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showStatusBanner && cloudSyncState != null) {
            ShimmerCloudStatusBanner(
                cloudSyncState = cloudSyncState,
                currentLang = currentLang,
                isDark = isDark,
                onRetry = onRetry
            )
        } else if (!statusLabel.isNullOrBlank()) {
            Text(
                text = statusLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        repeat(count.coerceAtLeast(1)) {
            ShimmerCardContainer(isDark = isDark, cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShimmerBox(brush = brush, modifier = Modifier.size(38.dp), shape = RoundedCornerShape(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.68f).height(13.dp))
                        ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.45f).height(10.dp))
                    }
                    ShimmerBox(
                        brush = brush,
                        modifier = Modifier.width(48.dp).height(20.dp),
                        shape = CircleShape
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsSkeletonContent(
    isDark: Boolean,
    cloudSyncState: CloudSyncStatusSnapshot? = null,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    onRetry: (() -> Unit)? = null,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    modifier: Modifier = Modifier
) {
    val brush = rememberGlassShimmerBrush(isDark = isDark, animationsEnabled = animationsEnabled)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analytics_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (cloudSyncState != null) {
            ShimmerCloudStatusBanner(
                cloudSyncState = cloudSyncState,
                currentLang = currentLang,
                isDark = isDark,
                onRetry = onRetry
            )
        }
        // 2x2 KPI shimmer cards
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(2) {
                    ShimmerCardContainer(isDark = isDark, cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(brush = brush, modifier = Modifier.size(30.dp), shape = RoundedCornerShape(10.dp))
                            ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.50f).height(20.dp))
                            ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.75f).height(11.dp))
                        }
                    }
                }
            }
        }
        // Chart placeholder card
        ShimmerCardContainer(isDark = isDark, cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.45f).height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    listOf(0.45f, 0.72f, 0.58f, 0.90f, 0.65f, 0.40f, 0.78f).forEach { fraction ->
                        ShimmerBox(
                            brush = brush,
                            modifier = Modifier
                                .weight(1f)
                                .height((105f * fraction).dp),
                            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermanenceSkeletonContent(
    isDark: Boolean,
    cloudSyncState: CloudSyncStatusSnapshot? = null,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    onRetry: (() -> Unit)? = null,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    modifier: Modifier = Modifier
) {
    val brush = rememberGlassShimmerBrush(isDark = isDark, animationsEnabled = animationsEnabled)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("permanence_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (cloudSyncState != null) {
            ShimmerCloudStatusBanner(
                cloudSyncState = cloudSyncState,
                currentLang = currentLang,
                isDark = isDark,
                onRetry = onRetry
            )
        }
        ShimmerCardContainer(isDark = isDark, cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.42f).height(15.dp))
                repeat(4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(7) {
                            ShimmerBox(
                                brush = brush,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }
        }
        GenericListSkeleton(
            count = 3,
            isDark = isDark,
            animationsEnabled = animationsEnabled,
            testTag = "permanence_rows_shimmer"
        )
    }
}

@Composable
fun DatabaseLeavesSkeletonList(
    count: Int = 5,
    isDark: Boolean,
    cloudSyncState: CloudSyncStatusSnapshot? = null,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    onRetry: (() -> Unit)? = null,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    modifier: Modifier = Modifier
) {
    val brush = rememberGlassShimmerBrush(isDark = isDark, animationsEnabled = animationsEnabled)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("database_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (cloudSyncState != null) {
            ShimmerCloudStatusBanner(
                cloudSyncState = cloudSyncState,
                currentLang = currentLang,
                isDark = isDark,
                onRetry = onRetry
            )
        }
        repeat(count.coerceAtLeast(1)) {
            ShimmerCardContainer(isDark = isDark, cornerRadius = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.55f).height(14.dp))
                        ShimmerBox(brush = brush, modifier = Modifier.width(58.dp).height(20.dp), shape = CircleShape)
                    }
                    ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.78f).height(11.dp))
                    ShimmerBox(brush = brush, modifier = Modifier.fillMaxWidth(0.42f).height(10.dp))
                }
            }
        }
    }
}
