package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.DashboardStats
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SeriesAmberStart
import com.example.ui.theme.SeriesBlueStart
import com.example.ui.theme.SeriesCyanEnd
import com.example.ui.theme.SeriesMagentaEnd
import com.example.ui.theme.SeriesOrangeEnd
import com.example.ui.theme.SeriesPurpleStart
import com.example.ui.theme.SeriesSkyEnd
import com.example.ui.theme.SeriesTealStart
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlin.math.roundToInt

private data class DutySeriesCardSpec(
    val statusKey: String,
    val title: String,
    val count: Int,
    val progress: Float,
    val progressText: String,
    val badgeText: String,
    val icon: ImageVector,
    val gradientColors: List<Color>
)

@Composable
fun StatisticsSection(
    stats: DashboardStats,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    selectedStatus: String = "ALL",
    onSelectStatus: (String) -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    isDarkMode: Boolean = false,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary

    val total = if (stats.total > 0) stats.total.toFloat() else 1f
    val onDutyFraction = (stats.onDuty / total).coerceIn(0f, 1f)
    val atHomeFraction = (stats.atHome / total).coerceIn(0f, 1f)
    val urgentCount = stats.returningToday + stats.overdue
    val urgentFraction = (urgentCount / total).coerceIn(0f, 1f)
    val eligibleFraction = (stats.eligible / total).coerceIn(0f, 1f)

    val unitCount = AppStrings.get("unit_personnel_count", currentLang)
    val progressLabel = AppStrings.get("progress_label", currentLang)

    val seriesCards = listOf(
        DutySeriesCardSpec(
            statusKey = "ON_DUTY",
            title = AppStrings.get("on_duty_present", currentLang),
            count = stats.onDuty,
            progress = onDutyFraction,
            progressText = "$progressLabel ${(onDutyFraction * 100f).roundToInt()}%",
            badgeText = "${stats.onDuty} $unitCount",
            icon = Icons.Default.Shield,
            gradientColors = listOf(SeriesPurpleStart, SeriesMagentaEnd)
        ),
        DutySeriesCardSpec(
            statusKey = "AT_HOME",
            title = AppStrings.get("on_leave_short", currentLang),
            count = stats.atHome,
            progress = atHomeFraction,
            progressText = "$progressLabel ${(atHomeFraction * 100f).roundToInt()}%",
            badgeText = "${stats.atHome} $unitCount",
            icon = Icons.Default.Home,
            gradientColors = listOf(SeriesTealStart, SeriesSkyEnd)
        ),
        DutySeriesCardSpec(
            statusKey = if (stats.overdue > 0) "OVERDUE" else "RETURNING_TODAY",
            title = AppStrings.get("delayed_overdue", currentLang),
            count = urgentCount,
            progress = urgentFraction,
            progressText = "$progressLabel ${(urgentFraction * 100f).roundToInt()}%",
            badgeText = "$urgentCount $unitCount",
            icon = if (stats.overdue > 0) Icons.Default.Warning else Icons.Default.Notifications,
            gradientColors = listOf(SeriesAmberStart, SeriesOrangeEnd)
        ),
        DutySeriesCardSpec(
            statusKey = "ALL",
            title = AppStrings.get("total_personnel", currentLang),
            count = stats.total,
            progress = eligibleFraction,
            progressText = "${stats.eligible} ${AppStrings.get("badge_eligible", currentLang)}",
            badgeText = "${stats.total} $unitCount",
            icon = Icons.Default.Group,
            gradientColors = listOf(SeriesBlueStart, SeriesCyanEnd)
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("statistics_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial Section Header: [Icon + Title] ........ [Analytics >]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = AppStrings.get("section_duty_series", currentLang),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAnalytics)
                    .testTag("dashboard_analytics_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = if (effectiveDark) 0.30f else 0.18f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = AppStrings.get("dashboard_analytics_label", currentLang),
                            tint = primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = AppStrings.get("dashboard_analytics_label", currentLang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = primaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Signature Vibrant Gradient Series Carousel
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(seriesCards, key = { it.statusKey }) { card ->
                val isSelected = selectedStatus == card.statusKey && card.statusKey != "ALL"
                SeriesGradientCarouselCard(
                    spec = card,
                    isSelected = isSelected,
                    animationsEnabled = animationsEnabled,
                    onClick = {
                        onSelectStatus(if (isSelected) "ALL" else card.statusKey)
                    }
                )
            }
        }
    }
}

@Composable
private fun SeriesGradientCarouselCard(
    spec: DutySeriesCardSpec,
    isSelected: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = spec.progress.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = if (animationsEnabled) 500 else 0),
        label = "seriesProgress"
    )
    val cardShape = RoundedCornerShape(22.dp)
    val leadColor = spec.gradientColors.first()

    Box(
        modifier = Modifier
            .width(206.dp)
            .defaultMinSize(minHeight = 132.dp)
            .shadow(
                elevation = if (isSelected) 10.dp else 6.dp,
                shape = cardShape,
                clip = false,
                ambientColor = leadColor.copy(alpha = 0.24f),
                spotColor = leadColor.copy(alpha = 0.34f)
            )
            .clip(cardShape)
            .background(Brush.linearGradient(spec.gradientColors))
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, Color.White, cardShape)
                } else {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), cardShape)
                }
            )
            .clickable(onClick = onClick)
    ) {
        // Subtle editorial decorative shapes inside the gradient canvas
        Box(
            modifier = Modifier
                .size(106.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 24.dp, y = 26.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.13f))
        )
        Box(
            modifier = Modifier
                .size(64.dp)
                .align(Alignment.TopEnd)
                .offset(x = 18.dp, y = (-16).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = spec.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.24f)
                    ) {
                        Text(
                            text = spec.badgeText,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = spec.progressText,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

