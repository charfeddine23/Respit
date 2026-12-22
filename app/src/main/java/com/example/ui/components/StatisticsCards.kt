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
import androidx.compose.material3.minimumInteractiveComponentSize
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Equal-width 3 Pill Tabs keeping new layout with previous dynamic theme colors: [Overview ▾] [Analytics] [Duty]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .shadow(
                        elevation = if (effectiveDark) 0.dp else 2.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = directoryAccent.copy(alpha = 0.14f),
                        spotColor = directoryAccent.copy(alpha = 0.20f)
                    )
                    .clip(CircleShape)
                    .background(pillActiveBg)
                    .border(
                        width = 1.4.dp,
                        color = directoryAccent.copy(alpha = 0.72f),
                        shape = CircleShape
                    )
                    .clickable(onClick = onOpenFilterDialog)
                    .testTag("home_tab_overview_pill"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = AppStrings.get("home_tab_overview", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillActiveText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = directoryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            ThemedInactiveTabPill(
                label = AppStrings.get("dashboard_analytics_label", currentLang),
                backgroundColor = pillInactiveBg,
                borderColor = inactiveBorder,
                textColor = pillInactiveText,
                isDark = effectiveDark,
                onClick = onOpenAnalytics,
                testTag = "dashboard_analytics_button",
                modifier = Modifier.weight(1f)
            )

            ThemedInactiveTabPill(
                label = AppStrings.get("home_tab_duty", currentLang),
                backgroundColor = pillInactiveBg,
                borderColor = inactiveBorder,
                textColor = pillInactiveText,
                isDark = effectiveDark,
                onClick = onOpenPermanence,
                testTag = "home_tab_duty_pill",
                modifier = Modifier.weight(1f)
            )
        }

        // Symmetrical 2-up Hero Gradient Carousel Cards keeping new design with previous colors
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
private fun ThemedInactiveTabPill(
    label: String,
    backgroundColor: Color,
    borderColor: Color,
    textColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .shadow(
                elevation = if (isDark) 0.dp else 1.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(CircleShape)
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
            .height(164.dp)
            .shadow(
                elevation = if (isSelected) 12.dp else 8.dp,
                shape = cardShape,
                clip = false,
                ambientColor = leadColor.copy(alpha = 0.25f),
                spotColor = leadColor.copy(alpha = 0.34f)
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
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.14f),
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .then(if (spec.testTag.isNotBlank()) Modifier.testTag(spec.testTag) else Modifier)
    ) {
        // Translucent layered curved ribbons keeping the new design's card artwork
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = spec.badgeLabel,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                )
            }

            Text(
                text = spec.heroTitle,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.5.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = spec.footerText,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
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
