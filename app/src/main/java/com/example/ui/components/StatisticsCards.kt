package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.DashboardStats
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.LocalThemePreset
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val DirectoryLavenderMain = Color(0xFF6F63C8)
private val DirectoryLavenderDeep = Color(0xFF5648B6)
private val DirectoryHeroSlate = Color(0xFF474878)
private val DirectoryLavenderSoft = Color(0xFF7B7CAE)

private data class DutySeriesCardSpec(
    val statusKey: String,
    val badgeLabel: String,
    val heroTitle: String,
    val footerText: String,
    val progress: Float,
    val icon: ImageVector,
    val gradientColors: List<Color>,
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
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val directoryAccent = preset?.primary ?: if (effectiveDark) Color(0xFF818CF8) else DirectoryLavenderMain
    val pillActiveBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)
    val pillInactiveBg = if (effectiveDark) Color(0xFF172135) else Color.White
    val pillActiveText = if (effectiveDark) Color.White else Color(0xFF111827)
    val pillInactiveText = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF6B7280)
    val inactiveBorder = if (effectiveDark) Color(0xFF263550) else Color(0xFFECEEF6)
    val dotActiveColor = directoryAccent
    val dotInactiveColor = if (effectiveDark) Color(0xFF334155) else Color(0xFFD7DBE8)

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
            gradientColors = if (stats.eligible > 0) {
                listOf(EligibleDeepRed, Color(0xFF7F1D1D))
            } else {
                listOf(DirectoryLavenderSoft, Color(0xFF56588E))
            },
            testTag = "home_stat_eligible_card"
        ),
        DutySeriesCardSpec(
            statusKey = "ON_DUTY",
            badgeLabel = "${stats.onDuty} $unitCount",
            heroTitle = "${AppStrings.get("on_duty_present", currentLang)}\n${(onDutyFraction * 100f).roundToInt()}%",
            footerText = "$dateLabel • ${stats.eligible} ${AppStrings.get("badge_eligible", currentLang)}",
            progress = onDutyFraction,
            icon = Icons.Default.Person,
            gradientColors = listOf(DirectoryLavenderMain, DirectoryLavenderDeep)
        ),
        DutySeriesCardSpec(
            statusKey = "AT_HOME",
            badgeLabel = "${stats.atHome} $unitCount",
            heroTitle = "${AppStrings.get("on_leave_short", currentLang)}\n${(atHomeFraction * 100f).roundToInt()}%",
            footerText = dateLabel,
            progress = atHomeFraction,
            icon = Icons.Default.Home,
            gradientColors = listOf(Color(0xFF282B4E), DirectoryHeroSlate)
        ),
        DutySeriesCardSpec(
            statusKey = if (stats.overdue > 0) "OVERDUE" else "RETURNING_TODAY",
            badgeLabel = "$urgentCount $unitCount",
            heroTitle = "${AppStrings.get("delayed_overdue", currentLang)}\n$urgentCount $unitCount",
            footerText = dateLabel,
            progress = urgentFraction,
            icon = if (stats.overdue > 0) Icons.Default.Warning else Icons.Default.Notifications,
            gradientColors = if (urgentCount > 0) {
                listOf(Color(0xFFE11D48), Color(0xFF9F1239))
            } else {
                listOf(Color(0xFF7467C9), DirectoryLavenderDeep)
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 3 Pill Filter/Tab Chips matching Personnel Directory pill aesthetic: [Overview ▾] [Analytics] [Duty]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOpenFilterDialog,
                shape = CircleShape,
                color = pillActiveBg,
                border = androidx.compose.foundation.BorderStroke(1.4.dp, directoryAccent.copy(alpha = 0.72f)),
                shadowElevation = if (effectiveDark) 0.dp else 2.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("home_tab_overview_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = AppStrings.get("home_tab_overview", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillActiveText,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = directoryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenAnalytics,
                shape = CircleShape,
                color = pillInactiveBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, inactiveBorder),
                shadowElevation = if (effectiveDark) 0.dp else 1.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dashboard_analytics_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("dashboard_analytics_label", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillInactiveText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onOpenPermanence,
                shape = CircleShape,
                color = pillInactiveBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, inactiveBorder),
                shadowElevation = if (effectiveDark) 0.dp else 1.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("home_tab_duty_pill")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("home_tab_duty", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillInactiveText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Mockup Hero Portrait Carousel Cards
        LazyRow(
            state = carouselState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(seriesCards, key = { it.statusKey }) { card ->
                val isSelected = selectedStatus == card.statusKey && card.statusKey != "ELIGIBLE"
                SeriesGradientCarouselCard(
                    spec = card,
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

        // Centered Pagination Dots directly below the Hero Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            seriesCards.indices.forEach { index ->
                val isCurrent = index == activeCardIndex
                val dotWidth by animateDpAsState(
                    targetValue = if (isCurrent) 20.dp else 5.dp,
                    animationSpec = tween(durationMillis = if (animationsEnabled) 220 else 0),
                    label = "carouselDotWidth"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(dotWidth)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (isCurrent) dotActiveColor else dotInactiveColor)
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
        targetValue = spec.progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = if (animationsEnabled) 500 else 0),
        label = "seriesProgress"
    )
    val cardShape = RoundedCornerShape(26.dp)
    val leadColor = spec.gradientColors.first()

    Box(
        modifier = Modifier
            .width(206.dp)
            .height(210.dp)
            .shadow(
                elevation = if (isSelected) 12.dp else 8.dp,
                shape = cardShape,
                clip = false,
                ambientColor = leadColor.copy(alpha = 0.25f),
                spotColor = leadColor.copy(alpha = 0.34f)
            )
            .clip(cardShape)
            .background(Brush.linearGradient(spec.gradientColors))
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, Color.White, cardShape)
                } else {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), cardShape)
                }
            )
            .clickable(onClick = onClick)
            .then(if (spec.testTag.isNotBlank()) Modifier.testTag(spec.testTag) else Modifier)
    ) {
        // Overlapping subtle translucent rings matching the mockup's purple cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringColor = Color.White.copy(alpha = 0.08f)
            drawCircle(
                color = ringColor,
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.86f, size.height * 0.24f),
                style = Stroke(width = 22.dp.toPx())
            )
            drawCircle(
                color = ringColor,
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.24f, size.height * 0.84f),
                style = Stroke(width = 20.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Translucent Icon Box + Label
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = spec.badgeLabel,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // Middle: Bold 2-line Hero Text
            Text(
                text = spec.heroTitle,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                lineHeight = 25.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Bottom: Date / Eligibility Footer + subtle progress track
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = spec.footerText,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
            }
        }
    }
}
