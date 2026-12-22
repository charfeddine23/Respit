package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.DashboardStats
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class DutySeriesCardSpec(
    val statusKey: String,
    val badgeLabel: String,
    val heroTitle: String,
    val footerText: String,
    val progress: Float,
    val icon: ImageVector,
    val gradientColors: List<Color>,
    val borderColor: Color,
    val testTag: String = ""
)

@Composable
fun StatisticsSection(
    stats: DashboardStats,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    selectedStatus: String = "ALL",
    onSelectStatus: (String) -> Unit = {},
    onOpenEligible: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenFilterDialog: () -> Unit = {},
    onOpenPermanence: () -> Unit = {},
    isDarkMode: Boolean = false,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val dotActiveColor = Color(0xFF0EA5E9)
    val dotInactiveColor = Color(0xFF283750)

    val total = if (stats.total > 0) stats.total.toFloat() else 1f
    val onDutyFraction = (stats.onDuty / total).coerceIn(0f, 1f)
    val atHomeFraction = (stats.atHome / total).coerceIn(0f, 1f)
    val urgentCount = stats.returningToday + stats.overdue
    val urgentFraction = (urgentCount / total).coerceIn(0f, 1f)
    val eligibleFraction = (stats.eligible / total).coerceIn(0f, 1f)

    val unitCount = AppStrings.get("unit_personnel_count", currentLang)
    val dateLabel = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("MMMM yyyy", locale).format(Date())
    }

    val seriesCards = listOf(
        DutySeriesCardSpec(
            statusKey = "ELIGIBLE",
            badgeLabel = "${stats.total} $unitCount",
            heroTitle = "${AppStrings.get("total_personnel", currentLang)}\n${stats.eligible} ${AppStrings.get("badge_eligible", currentLang)}",
            footerText = dateLabel,
            progress = eligibleFraction,
            icon = Icons.Default.Group,
            gradientColors = listOf(Color(0xFFC2252A), Color(0xFF8F161B), Color(0xFF470A0D)),
            borderColor = Color(0xFFFCA5A5).copy(alpha = 0.42f),
            testTag = "home_stat_eligible_card"
        ),
        DutySeriesCardSpec(
            statusKey = "ON_DUTY",
            badgeLabel = "${stats.onDuty} $unitCount",
            heroTitle = "${AppStrings.get("on_duty_present", currentLang)}\n${(onDutyFraction * 100f).roundToInt()}%",
            footerText = "$dateLabel • ${stats.eligible} ${AppStrings.get("badge_eligible", currentLang)}",
            progress = onDutyFraction,
            icon = Icons.Default.Person,
            gradientColors = listOf(Color(0xFF6A65F7), Color(0xFF4436C9), Color(0xFF2B146B)),
            borderColor = Color(0xFFC4B5FD).copy(alpha = 0.42f)
        ),
        DutySeriesCardSpec(
            statusKey = "AT_HOME",
            badgeLabel = "${stats.atHome} $unitCount",
            heroTitle = "${AppStrings.get("on_leave_short", currentLang)}\n${(atHomeFraction * 100f).roundToInt()}%",
            footerText = dateLabel,
            progress = atHomeFraction,
            icon = Icons.Default.Home,
            gradientColors = listOf(Color(0xFF0E6C8E), Color(0xFF0B3F5E), Color(0xFF051C2E)),
            borderColor = Color(0xFF7DD3FC).copy(alpha = 0.40f)
        ),
        DutySeriesCardSpec(
            statusKey = if (stats.overdue > 0) "OVERDUE" else "RETURNING_TODAY",
            badgeLabel = "$urgentCount $unitCount",
            heroTitle = "${AppStrings.get("delayed_overdue", currentLang)}\n$urgentCount $unitCount",
            footerText = dateLabel,
            progress = urgentFraction,
            icon = if (stats.overdue > 0) Icons.Default.Warning else Icons.Default.Notifications,
            gradientColors = if (urgentCount > 0) {
                listOf(Color(0xFFE11D48), Color(0xFF9F1239), Color(0xFF4C0519))
            } else {
                listOf(Color(0xFF3B82F6), Color(0xFF1E40AF), Color(0xFF172554))
            },
            borderColor = if (urgentCount > 0) {
                Color(0xFFFDA4AF).copy(alpha = 0.42f)
            } else {
                Color(0xFF93C5FD).copy(alpha = 0.40f)
            }
        )
    )

    val carouselState = rememberLazyListState()
    val activeCardIndex by remember {
        derivedStateOf {
            val first = carouselState.firstVisibleItemIndex
            val offset = carouselState.firstVisibleItemScrollOffset
            if (offset > 120 && first + 1 < seriesCards.size) first + 1 else first
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("statistics_section"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Equal-width 3 Glass Pill Tabs: [Overview ▾] [Analytics] [Duty]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active luminous electric-blue pill
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color(0xFF0EA5E9).copy(alpha = 0.35f),
                        spotColor = Color(0xFF0EA5E9).copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF2071F0), Color(0xFF0C3682), Color(0xFF071E4D))
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF7DD3FC), Color(0xFF2563EB))
                        ),
                        shape = CircleShape
                    )
                    .clickable(onClick = onOpenFilterDialog)
                    .testTag("home_tab_overview_pill"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = AppStrings.get("home_tab_overview", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            SapphireInactiveTabPill(
                label = AppStrings.get("dashboard_analytics_label", currentLang),
                onClick = onOpenAnalytics,
                testTag = "dashboard_analytics_button",
                modifier = Modifier.weight(1f)
            )

            SapphireInactiveTabPill(
                label = AppStrings.get("home_tab_duty", currentLang),
                onClick = onOpenPermanence,
                testTag = "home_tab_duty_pill",
                modifier = Modifier.weight(1f)
            )
        }

        // Symmetrical 2-up Hero Gradient Carousel Cards matching reference screenshot
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardSpacing = 12.dp
            val calculatedCardWidth = ((maxWidth - cardSpacing - 4.dp) / 2f).coerceIn(158.dp, 224.dp)

            LazyRow(
                state = carouselState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                items(seriesCards, key = { it.statusKey }) { card ->
                    val isSelected = selectedStatus == card.statusKey && card.statusKey != "ELIGIBLE"
                    SeriesGradientCarouselCard(
                        spec = card,
                        cardWidth = calculatedCardWidth,
                        isSelected = isSelected,
                        animationsEnabled = animationsEnabled,
                        onClick = {
                            if (card.statusKey == "ELIGIBLE") {
                                onOpenEligible()
                            } else {
                                onSelectStatus(if (isSelected) "ALL" else card.statusKey)
                            }
                        }
                    )
                }
            }
        }

        // Centered Pagination Dots directly below the Hero Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            seriesCards.indices.forEach { index ->
                val isCurrent = index == activeCardIndex
                val dotWidth by animateDpAsState(
                    targetValue = if (isCurrent) 20.dp else 6.dp,
                    animationSpec = tween(durationMillis = if (animationsEnabled) 220 else 0),
                    label = "carouselDotWidth"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(dotWidth)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(if (isCurrent) dotActiveColor else dotInactiveColor)
                )
            }
        }
    }
}

@Composable
private fun SapphireInactiveTabPill(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E2546), Color(0xFF061224))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF60A5FA).copy(alpha = 0.45f), Color(0xFF1E3A5F).copy(alpha = 0.35f))
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFE2E8F0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun SeriesGradientCarouselCard(
    spec: DutySeriesCardSpec,
    cardWidth: Dp,
    isSelected: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = spec.progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = if (animationsEnabled) 500 else 0),
        label = "seriesProgress"
    )
    val cardShape = RoundedCornerShape(22.dp)
    val leadColor = spec.gradientColors.first()

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(216.dp)
            .shadow(
                elevation = if (isSelected) 14.dp else 10.dp,
                shape = cardShape,
                clip = false,
                ambientColor = leadColor.copy(alpha = 0.30f),
                spotColor = leadColor.copy(alpha = 0.40f)
            )
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = spec.gradientColors,
                    start = Offset(0f, 0f),
                    end = Offset(480f, 520f)
                )
            )
            .border(
                width = if (isSelected) 2.dp else 1.2.dp,
                color = if (isSelected) Color.White else spec.borderColor,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .then(if (spec.testTag.isNotBlank()) Modifier.testTag(spec.testTag) else Modifier)
    ) {
        // Translucent layered curved ribbons matching the reference image cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val wave1 = Path().apply {
                moveTo(w * 0.10f, h)
                cubicTo(w * 0.32f, h * 0.56f, w * 0.72f, h * 0.70f, w * 1.05f, h * 0.30f)
                lineTo(w * 1.05f, h)
                close()
            }
            drawPath(wave1, color = Color.White.copy(alpha = 0.08f))

            val wave2 = Path().apply {
                moveTo(w * 0.36f, h)
                cubicTo(w * 0.58f, h * 0.72f, w * 0.80f, h * 0.78f, w * 1.05f, h * 0.50f)
                lineTo(w * 1.05f, h)
                close()
            }
            drawPath(wave2, color = Color.White.copy(alpha = 0.06f))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top Row: Translucent Icon Well + Member Count
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = spec.badgeLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Subtle hairline divider below icon row
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                )
            }

            // Middle: Bold 2-line Hero Text
            Text(
                text = spec.heroTitle,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.5.sp,
                lineHeight = 23.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Bottom: Date / Eligibility Footer + crisp white progress track
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = spec.footerText,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.94f))
                    )
                }
            }
        }
    }
}
