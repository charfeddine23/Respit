package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveAnalyticsReport
import com.example.data.MonthlyLeaveStat
import com.example.ui.components.AnalyticsSkeletonContent
import com.example.ui.components.shouldShowCloudShimmer
import com.example.data.PersonnelAnnualLeaveStat
import com.example.data.RankLeaveStat
import com.example.data.ReferenceDateSource
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.PersonnelViewModel
import com.example.ui.components.LiquidGlassSectionHighlight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class MonthlyChartMetric { COUNT, DAYS }
private enum class PersonnelStatsSort { LEAVES_DESC, DAYS_DESC, DUTY_DESC }
private enum class AnalyticsSectionTab { OVERVIEW, CHARTS, PERSONNEL }

private val analyticsPalette = listOf(
    Color(0xFF0F766E), // Deep Teal
    Color(0xFF0284C7), // Steel Sky
    Color(0xFF059669), // Emerald
    Color(0xFFD97706), // Warm Amber
    Color(0xFF4F46E5), // Muted Indigo
    Color(0xFF64748B), // Cool Slate
    Color(0xFF0891B2), // Ocean Cyan
    Color(0xFFDC2626)  // Crimson Alert
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsDashboardScreen(
    viewModel: PersonnelViewModel,
    onBack: () -> Unit,
    onSelectPersonnel: ((Long) -> Unit)? = null,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    BackHandler { onBack() }

    val haptic = LocalHapticFeedback.current
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isDarkModeState by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val activePreset = LocalThemePreset.current
    val isDarkMode = activePreset?.isDark ?: isDarkModeState
    val primaryAccent = activePreset?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
    val secondaryAccent = activePreset?.secondary ?: RoyalBlueAccent
    val animationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsStateWithLifecycle()
    val dutyThreshold by viewModel.dutyThresholdDays.collectAsStateWithLifecycle()
    val report by viewModel.analyticsReport.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()

    var activeSectionTab by rememberSaveable { mutableStateOf(AnalyticsSectionTab.OVERVIEW) }
    var chartMetric by rememberSaveable { mutableStateOf(MonthlyChartMetric.COUNT) }
    var selectedMonthIndex by rememberSaveable(report.selectedYear) {
        mutableIntStateOf(report.peakMonthIndex ?: -1)
    }
    var selectedRankIndex by rememberSaveable(report.selectedYear) {
        mutableIntStateOf(-1)
    }
    var personnelSearchQuery by rememberSaveable { mutableStateOf("") }
    var personnelSort by rememberSaveable { mutableStateOf(PersonnelStatsSort.LEAVES_DESC) }

    LaunchedEffect(report.selectedYear, report.peakMonthIndex) {
        if (selectedMonthIndex !in 0..11 || report.monthlyStats.getOrNull(selectedMonthIndex)?.leaveCount == 0) {
            selectedMonthIndex = report.peakMonthIndex ?: -1
        }
    }

    val filteredPersonnelStats = remember(
        report.personnelAnnualStats,
        personnelSearchQuery,
        personnelSort,
        currentLang
    ) {
        val q = personnelSearchQuery.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) {
            report.personnelAnnualStats
        } else {
            report.personnelAnnualStats.filter { stat ->
                stat.fullName.lowercase(Locale.getDefault()).contains(q) ||
                    stat.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                    stat.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                    formatRank(stat.rankRaw, currentLang).lowercase(Locale.getDefault()).contains(q)
            }
        }
        when (personnelSort) {
            PersonnelStatsSort.LEAVES_DESC -> filtered.sortedWith(
                compareByDescending<PersonnelAnnualLeaveStat> { it.leavesCountInYear }
                    .thenByDescending { it.totalDaysInYear }
                    .thenByDescending { it.daysSinceReference }
            )
            PersonnelStatsSort.DAYS_DESC -> filtered.sortedWith(
                compareByDescending<PersonnelAnnualLeaveStat> { it.totalDaysInYear }
                    .thenByDescending { it.leavesCountInYear }
                    .thenByDescending { it.daysSinceReference }
            )
            PersonnelStatsSort.DUTY_DESC -> filtered.sortedWith(
                compareByDescending<PersonnelAnnualLeaveStat> { it.daysSinceReference }
                    .thenByDescending { it.leavesCountInYear }
            )
        }
    }

    val textPrimary = activePreset?.textPrimary ?: if (isDarkMode) Color.White else SlateTextPrimary
    val textSecondary = activePreset?.textSecondary ?: if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("analytics_dashboard_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            val isTablet = maxWidth >= 600.dp
            val contentMaxWidth = if (isTablet) 980.dp else 680.dp
            val horizontalPadding = if (isTablet) 24.dp else 16.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = contentMaxWidth)
                    .testTag("analytics_lazy_column"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = topBarClearance + 10.dp,
                    bottom = maxOf(bottomDockClearance + 24.dp, 108.dp)
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Compact Header Banner + Year Selector + Segmented Section Tabs
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = LiquidGlassDefaults.CardShape,
                                elevation = 5.dp,
                                borderAlpha = 0.9f,
                                isDark = isDarkMode,
                                cornerRadius = 24.dp
                            )
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (topBarClearance == 0.dp) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(primaryAccent.copy(alpha = if (isDarkMode) 0.18f else 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Insights,
                                            contentDescription = null,
                                            tint = primaryAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = AppStrings.get("analytics_title", currentLang),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (topBarClearance == 0.dp) {
                                        Text(
                                            text = AppStrings.get("analytics_subtitle", currentLang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onBack()
                                    },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .liquidGlassPanel(
                                            shape = CircleShape,
                                            cornerRadius = 24.dp,
                                            isDark = isDarkMode,
                                            accent = primaryAccent,
                                            secondaryAccent = secondaryAccent,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                        .testTag("analytics_back_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = AppStrings.get("back", currentLang),
                                            tint = primaryAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Year Selector Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("analytics_year_label", currentLang),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary
                                )
                                report.availableYears.forEach { year ->
                                    val selected = year == report.selectedYear
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setAnalyticsYear(year)
                                        },
                                        shape = RoundedCornerShape(50.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(50.dp),
                                                cornerRadius = 50.dp,
                                                isDark = isDarkMode,
                                                accent = primaryAccent,
                                                secondaryAccent = secondaryAccent,
                                                isSelected = selected,
                                                softTintWhenSelected = false
                                            )
                                            .testTag("analytics_year_chip_$year")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = "$year",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.5.sp,
                                                color = if (selected) Color.White else textPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            // 3 Segmented Navigation Tabs: Overview / Charts / Personnel
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(16.dp),
                                        cornerRadius = 16.dp,
                                        isDark = isDarkMode,
                                        accent = primaryAccent,
                                        secondaryAccent = secondaryAccent
                                    )
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                listOf(
                                    Triple(AnalyticsSectionTab.OVERVIEW, Icons.Default.Insights, "analytics_tab_overview"),
                                    Triple(AnalyticsSectionTab.CHARTS, Icons.Default.BarChart, "analytics_tab_charts"),
                                    Triple(AnalyticsSectionTab.PERSONNEL, Icons.Default.Person, "analytics_tab_personnel")
                                ).forEach { (tab, tabIcon, labelKey) ->
                                    val isTabSelected = activeSectionTab == tab
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeSectionTab = tab
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 44.dp)
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(12.dp),
                                                cornerRadius = 12.dp,
                                                isDark = isDarkMode,
                                                accent = primaryAccent,
                                                secondaryAccent = secondaryAccent,
                                                isSelected = isTabSelected,
                                                softTintWhenSelected = false
                                            )
                                            .testTag("analytics_subtab_${tab.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = tabIcon,
                                                contentDescription = null,
                                                tint = if (isTabSelected) Color.White else primaryAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = AppStrings.get(labelKey, currentLang),
                                                fontSize = 10.5.sp,
                                                lineHeight = 12.5.sp,
                                                fontWeight = if (isTabSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isTabSelected) Color.White else textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (shouldShowCloudShimmer(
                        isDataEmpty = report.totalLeavesInYear == 0 && report.personnelAnnualStats.isEmpty(),
                        cloudSyncState = cloudSyncState
                    )
                ) {
                    item {
                        AnalyticsSkeletonContent(
                            isDark = isDarkMode,
                            cloudSyncState = cloudSyncState,
                            currentLang = currentLang,
                            animationsEnabled = animationsEnabled,
                            onRetry = { viewModel.triggerManualCloudSync() }
                        )
                    }
                } else when (activeSectionTab) {
                    AnalyticsSectionTab.OVERVIEW -> {
                        // 2. Executive KPI Summary Grid
                        item {
                            val avgFormatted = remember(report.averageDurationDays) {
                                String.format(Locale.US, "%.1f", report.averageDurationDays)
                            }
                            val slateAccent = if (isDarkMode) Color(0xFF94A3B8) else SlateTextSecondary
                            if (isTablet) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AnalyticsKpiCard(
                                        title = AppStrings.get("analytics_total_leaves", currentLang),
                                        value = "${report.totalLeavesInYear}",
                                        subtitle = "${report.selectedYear}",
                                        icon = Icons.Default.BarChart,
                                        accent = primaryAccent,
                                        isDarkMode = isDarkMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                    AnalyticsKpiCard(
                                        title = AppStrings.get("analytics_total_days", currentLang),
                                        value = "${report.totalDaysInYear}",
                                        subtitle = AppStrings.get("days", currentLang),
                                        icon = Icons.Default.CalendarMonth,
                                        accent = EmeraldSuccess,
                                        isDarkMode = isDarkMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                    AnalyticsKpiCard(
                                        title = AppStrings.get("analytics_avg_duration", currentLang),
                                        value = avgFormatted,
                                        subtitle = AppStrings.get("days", currentLang),
                                        icon = Icons.Default.Schedule,
                                        accent = slateAccent,
                                        isDarkMode = isDarkMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                    AnalyticsKpiCard(
                                        title = AppStrings.get("analytics_eligible_now", currentLang),
                                        value = "${report.eligiblePersonnelCount}",
                                        subtitle = "$dutyThreshold+ ${AppStrings.get("days", currentLang)}",
                                        icon = Icons.Default.Star,
                                        accent = AmberWarning,
                                        isDarkMode = isDarkMode,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AnalyticsKpiCard(
                                            title = AppStrings.get("analytics_total_leaves", currentLang),
                                            value = "${report.totalLeavesInYear}",
                                            subtitle = "${report.selectedYear}",
                                            icon = Icons.Default.BarChart,
                                            accent = primaryAccent,
                                            isDarkMode = isDarkMode,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                        AnalyticsKpiCard(
                                            title = AppStrings.get("analytics_total_days", currentLang),
                                            value = "${report.totalDaysInYear}",
                                            subtitle = AppStrings.get("days", currentLang),
                                            icon = Icons.Default.CalendarMonth,
                                            accent = EmeraldSuccess,
                                            isDarkMode = isDarkMode,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AnalyticsKpiCard(
                                            title = AppStrings.get("analytics_avg_duration", currentLang),
                                            value = avgFormatted,
                                            subtitle = AppStrings.get("days", currentLang),
                                            icon = Icons.Default.Schedule,
                                            accent = slateAccent,
                                            isDarkMode = isDarkMode,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                        AnalyticsKpiCard(
                                            title = AppStrings.get("analytics_eligible_now", currentLang),
                                            value = "${report.eligiblePersonnelCount}",
                                            subtitle = "$dutyThreshold+ ${AppStrings.get("days", currentLang)}",
                                            icon = Icons.Default.Star,
                                            accent = AmberWarning,
                                            isDarkMode = isDarkMode,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Decision Support Insights & Leave Types
                        item {
                            DecisionInsightsCard(
                                report = report,
                                currentLang = currentLang,
                                isDarkMode = isDarkMode
                            )
                        }
                    }

                    AnalyticsSectionTab.CHARTS -> {
                        // 3. Monthly Leaves Interactive Chart Card
                        item {
                            MonthlyLeavesChartCard(
                                monthlyStats = report.monthlyStats,
                                totalLeavesInYear = report.totalLeavesInYear,
                                totalDaysInYear = report.totalDaysInYear,
                                metric = chartMetric,
                                onSelectMetric = { chartMetric = it },
                                selectedMonthIndex = selectedMonthIndex,
                                onSelectMonth = { idx ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMonthIndex = if (selectedMonthIndex == idx) -1 else idx
                                },
                                currentLang = currentLang,
                                isDarkMode = isDarkMode,
                                animationsEnabled = animationsEnabled
                            )
                        }

                        // 4. Rank Distribution Interactive Donut Chart + Ranked Bars
                        item {
                            RankDistributionChartCard(
                                rankStats = report.rankStats,
                                totalLeavesInYear = report.totalLeavesInYear,
                                selectedRankIndex = selectedRankIndex,
                                onSelectRank = { idx ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedRankIndex = if (selectedRankIndex == idx) -1 else idx
                                },
                                currentLang = currentLang,
                                isDarkMode = isDarkMode,
                                animationsEnabled = animationsEnabled,
                                isTablet = isTablet
                            )
                        }
                    }

                    AnalyticsSectionTab.PERSONNEL -> {
                        // 6. Per-Personnel Annual Statistics Header + Search & Sort
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = LiquidGlassDefaults.CardShape,
                                        elevation = 4.dp,
                                        borderAlpha = 0.85f,
                                        isDark = isDarkMode,
                                        cornerRadius = 24.dp
                                    )
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LiquidGlassSectionHighlight(
                                        title = AppStrings.get("analytics_personnel_annual_title", currentLang),
                                        icon = Icons.Default.Person,
                                        accent = primaryAccent,
                                        isDark = isDarkMode,
                                        badgeText = "${filteredPersonnelStats.size}"
                                    )

                                    Text(
                                        text = AppStrings.get("analytics_personnel_annual_sub", currentLang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textSecondary
                                    )

                                    OutlinedTextField(
                                        value = personnelSearchQuery,
                                        onValueChange = { personnelSearchQuery = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("analytics_search_field"),
                                        placeholder = {
                                            Text(
                                                text = AppStrings.get("analytics_search_personnel", currentLang),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textSecondary
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = AppStrings.get("search_label", currentLang),
                                                tint = primaryAccent
                                            )
                                        },
                                        trailingIcon = {
                                            if (personnelSearchQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { personnelSearchQuery = "" },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Clear,
                                                        contentDescription = AppStrings.get("clear_search", currentLang),
                                                        tint = textSecondary
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = textPrimary,
                                            unfocusedTextColor = textPrimary,
                                            focusedContainerColor = if (isDarkMode) Color(0x331E293B) else Color(0xF5FFFFFF),
                                            unfocusedContainerColor = if (isDarkMode) Color(0x221E293B) else Color(0xD9FFFFFF),
                                            unfocusedBorderColor = if (isDarkMode) Color(0x33475569) else Color(0x40CBD5E1),
                                            focusedBorderColor = primaryAccent
                                        )
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            PersonnelStatsSort.LEAVES_DESC to "analytics_sort_leaves",
                                            PersonnelStatsSort.DAYS_DESC to "analytics_sort_days",
                                            PersonnelStatsSort.DUTY_DESC to "analytics_sort_duty"
                                        ).forEach { (sortKey, labelKey) ->
                                            val isSelected = personnelSort == sortKey
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    personnelSort = sortKey
                                                },
                                                shape = RoundedCornerShape(50.dp),
                                                color = Color.Transparent,
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 44.dp)
                                                    .liquidGlassPanel(
                                                        shape = RoundedCornerShape(50.dp),
                                                        cornerRadius = 50.dp,
                                                        isDark = isDarkMode,
                                                        accent = primaryAccent,
                                                        secondaryAccent = secondaryAccent,
                                                        isSelected = isSelected,
                                                        softTintWhenSelected = true
                                                    )
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = AppStrings.get(labelKey, currentLang),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = if (isSelected) primaryAccent else textSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 7. Individual Personnel Annual Cards
                        if (filteredPersonnelStats.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlass(
                                            shape = LiquidGlassDefaults.CardShape,
                                            elevation = 3.dp,
                                            isDark = isDarkMode
                                        )
                                        .padding(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = AppStrings.get("no_results", currentLang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = textSecondary
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredPersonnelStats,
                                key = { "${it.personnelId}_${it.registrationNumber}" }
                            ) { stat ->
                                PersonnelAnnualStatCard(
                                    stat = stat,
                                    selectedYear = report.selectedYear,
                                    dutyThreshold = dutyThreshold,
                                    currentLang = currentLang,
                                    isDarkMode = isDarkMode,
                                    onClick = if (stat.isActiveInPersonnel && stat.personnelId > 0L && onSelectPersonnel != null) {
                                        { onSelectPersonnel(stat.personnelId) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val cardTextPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val cardTextSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Box(
        modifier = modifier
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                borderAlpha = 0.9f,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accent.copy(alpha = if (effectiveDark) 0.34f else 0.22f),
                                accent.copy(alpha = if (effectiveDark) 0.12f else 0.06f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.25f))
            )
            Text(
                text = value,
                fontSize = 21.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = cardTextPrimary,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = cardTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MonthlyLeavesChartCard(
    monthlyStats: List<MonthlyLeaveStat>,
    totalLeavesInYear: Int,
    totalDaysInYear: Long,
    metric: MonthlyChartMetric,
    onSelectMetric: (MonthlyChartMetric) -> Unit,
    selectedMonthIndex: Int,
    onSelectMonth: (Int) -> Unit,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val values = remember(monthlyStats, metric) {
        monthlyStats.map { stat ->
            if (metric == MonthlyChartMetric.COUNT) stat.leaveCount.toFloat() else stat.totalDays.toFloat()
        }
    }
    val maxVal = remember(values) { (values.maxOrNull() ?: 0f).coerceAtLeast(1f) }
    val growthProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (animationsEnabled) tween(durationMillis = 650, easing = FastOutSlowInEasing) else tween(0),
        label = "monthlyChartGrowth"
    )

    val monthShortLabels = remember(currentLang) { getLocalizedMonthShortNames(currentLang) }
    val monthFullLabels = remember(currentLang) { getLocalizedMonthFullNames(currentLang) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = LiquidGlassDefaults.CardShape,
                elevation = 5.dp,
                borderAlpha = 0.85f,
                isDark = isDarkMode,
                cornerRadius = 24.dp
            )
            .padding(16.dp)
            .testTag("analytics_monthly_chart_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val chartAccent = LocalThemePreset.current?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = chartAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = AppStrings.get("analytics_monthly_chart_title", currentLang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = AppStrings.get("analytics_monthly_chart_sub", currentLang),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Count vs Days Liquid Glass Toggle
                val toggleAccent = LocalThemePreset.current?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                Box(
                    modifier = Modifier
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(50.dp),
                            cornerRadius = 50.dp,
                            isDark = isDarkMode,
                            accent = toggleAccent,
                            secondaryAccent = RoyalBlueAccent
                        )
                        .padding(3.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(
                            MonthlyChartMetric.COUNT to "analytics_metric_count",
                            MonthlyChartMetric.DAYS to "analytics_metric_days"
                        ).forEach { (m, labelKey) ->
                            val active = metric == m
                            Surface(
                                onClick = { onSelectMetric(m) },
                                shape = RoundedCornerShape(50.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(50.dp),
                                        cornerRadius = 50.dp,
                                        isDark = isDarkMode,
                                        accent = toggleAccent,
                                        secondaryAccent = RoyalBlueAccent,
                                        isSelected = active,
                                        softTintWhenSelected = false
                                    )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = AppStrings.get(labelKey, currentLang),
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (active) Color.White else textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (totalLeavesInYear == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("analytics_empty_charts", currentLang),
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            } else {
                // Force LTR inside chart canvas so Jan -> Dec aligns pixel-for-pixel with bars and spline nodes
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val gridColor = if (isDarkMode) Color(0x2894A3B8) else Color(0x2864748B)
                        val barPrimary = if (isDarkMode) CyanGlow else VibrantCyan
                        val barSecondary = if (isDarkMode) Color(0xFF0D9488) else Color(0xFF0F766E)
                        val lineAccent = AmberWarning

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .pointerInput(values) {
                                    detectTapGestures { offset ->
                                        val count = 12
                                        val colW = size.width.toFloat() / count
                                        val idx = (offset.x / colW).toInt().coerceIn(0, 11)
                                        onSelectMonth(idx)
                                    }
                                }
                                .testTag("monthly_chart_canvas")
                        ) {
                            val topPad = 18.dp.toPx()
                            val bottomPad = 8.dp.toPx()
                            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                            val colW = size.width / 12f
                            val barW = (colW * 0.54f).coerceIn(8.dp.toPx(), 26.dp.toPx())

                            // Horizontal dashed reference gridlines
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            for (step in 0..3) {
                                val y = topPad + chartH * (step / 3f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = if (step < 3) dashEffect else null
                                )
                            }

                            val nodePoints = ArrayList<Offset>(12)
                            values.forEachIndexed { idx, rawVal ->
                                val ratio = (rawVal / maxVal).coerceIn(0f, 1f) * growthProgress
                                val barH = (chartH * ratio).coerceAtLeast(if (rawVal > 0f) 4.dp.toPx() else 0f)
                                val cx = colW * idx + colW / 2f
                                val xLeft = cx - barW / 2f
                                val yTop = topPad + chartH - barH
                                val isSelected = idx == selectedMonthIndex

                                // Track background slot
                                drawRoundRect(
                                    color = gridColor.copy(alpha = 0.25f),
                                    topLeft = Offset(xLeft, topPad),
                                    size = Size(barW, chartH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )

                                if (barH > 0f) {
                                    val barBrush = Brush.verticalGradient(
                                        colors = if (isSelected) {
                                            listOf(AmberWarning, Color(0xFFEA580C))
                                        } else {
                                            listOf(barPrimary, barSecondary)
                                        },
                                        startY = yTop,
                                        endY = topPad + chartH
                                    )
                                    drawRoundRect(
                                        brush = barBrush,
                                        topLeft = Offset(xLeft, yTop),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                                nodePoints.add(Offset(cx, yTop))
                            }

                            // Smooth D3-style Catmull-Rom / cubic Bezier trend curve
                            if (nodePoints.size >= 2) {
                                val curvePath = Path().apply {
                                    moveTo(nodePoints[0].x, nodePoints[0].y)
                                    for (i in 0 until nodePoints.size - 1) {
                                        val p0 = nodePoints[i]
                                        val p1 = nodePoints[i + 1]
                                        val midX = (p0.x + p1.x) / 2f
                                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                    }
                                }
                                drawPath(
                                    path = curvePath,
                                    color = lineAccent.copy(alpha = 0.85f),
                                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            // Nodes on top
                            nodePoints.forEachIndexed { idx, pt ->
                                val isSel = idx == selectedMonthIndex
                                if (values[idx] > 0f || isSel) {
                                    drawCircle(
                                        color = if (isDarkMode) Color(0xFF0F172A) else Color.White,
                                        radius = if (isSel) 6.dp.toPx() else 4.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = if (isSel) AmberWarning else barPrimary,
                                        radius = if (isSel) 4.dp.toPx() else 2.6.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }

                        // Month Labels Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            monthShortLabels.forEachIndexed { idx, label ->
                                val isSelected = idx == selectedMonthIndex
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSelectMonth(idx) }
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                        color = if (isSelected) AmberWarning else textSecondary,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected Month Detail Callout
                val selectedStat = monthlyStats.getOrNull(selectedMonthIndex)
                AnimatedVisibility(
                    visible = selectedStat != null,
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
                    if (selectedStat != null) {
                        val sharePct = if (metric == MonthlyChartMetric.COUNT) {
                            if (totalLeavesInYear > 0) (selectedStat.leaveCount * 100f / totalLeavesInYear).roundToInt() else 0
                        } else {
                            if (totalDaysInYear > 0L) (selectedStat.totalDays * 100f / totalDaysInYear).roundToInt() else 0
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    isDark = isDarkMode,
                                    accent = AmberWarning,
                                    secondaryAccent = Color(0xFFEA580C),
                                    isSelected = true,
                                    softTintWhenSelected = true
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${AppStrings.get("analytics_selected_month_info", currentLang)}: ${monthFullLabels[selectedStat.monthIndex]}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary
                                    )
                                    if (!selectedStat.topRankRaw.isNullOrBlank()) {
                                        Text(
                                            text = "${AppStrings.get("analytics_top_rank", currentLang)}: ${formatRank(selectedStat.topRankRaw, currentLang)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textSecondary
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier.liquidGlassPanel(
                                            shape = RoundedCornerShape(10.dp),
                                            cornerRadius = 10.dp,
                                            isDark = isDarkMode,
                                            accent = AmberWarning,
                                            secondaryAccent = AmberWarning
                                        )
                                    ) {
                                        Text(
                                            text = "${selectedStat.leaveCount} ${AppStrings.get("analytics_leaves_unit", currentLang)} • ${selectedStat.totalDays} ${AppStrings.get("days", currentLang)} ($sharePct%)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkMode) Color(0xFFFBBF24) else Color(0xFFB45309),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
}

@Composable
private fun RankDistributionChartCard(
    rankStats: List<RankLeaveStat>,
    totalLeavesInYear: Int,
    selectedRankIndex: Int,
    onSelectRank: (Int) -> Unit,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    isTablet: Boolean
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val sweepFraction by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (animationsEnabled) tween(durationMillis = 700, easing = FastOutSlowInEasing) else tween(0),
        label = "donutSweep"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = LiquidGlassDefaults.CardShape,
                elevation = 5.dp,
                borderAlpha = 0.85f,
                isDark = isDarkMode,
                cornerRadius = 24.dp
            )
            .padding(16.dp)
            .testTag("analytics_rank_chart_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = null,
                    tint = RoyalBlueAccent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = AppStrings.get("analytics_rank_chart_title", currentLang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = textPrimary
                    )
                    Text(
                        text = AppStrings.get("analytics_rank_chart_sub", currentLang),
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary
                    )
                }
            }

            if (rankStats.isEmpty() || totalLeavesInYear == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.get("analytics_empty_charts", currentLang),
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            } else {
                val activeSlice = rankStats.getOrNull(selectedRankIndex)
                val donutContent: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(188.dp)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(rankStats) {
                                    detectTapGestures { tapOffset ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = tapOffset.x - cx
                                        val dy = tapOffset.y - cy
                                        val dist = hypot(dx, dy)
                                        val outerR = minOf(size.width, size.height).toFloat() / 2f
                                        val innerR = outerR * 0.45f
                                        if (dist in innerR..outerR) {
                                            var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                            deg = (deg + 90f + 360f) % 360f
                                            var acc = 0f
                                            for (i in rankStats.indices) {
                                                val sliceAngle = (rankStats[i].leaveCount.toFloat() / totalLeavesInYear.toFloat()) * 360f
                                                if (deg in acc..(acc + sliceAngle)) {
                                                    onSelectRank(i)
                                                    break
                                                }
                                                acc += sliceAngle
                                            }
                                        }
                                    }
                                }
                                .testTag("rank_donut_canvas")
                        ) {
                            val strokeW = 26.dp.toPx()
                            val selectedExtra = 5.dp.toPx()
                            val gapDeg = if (rankStats.size > 1) 2.5f else 0f
                            var startAngle = -90f

                            rankStats.forEachIndexed { idx, stat ->
                                val rawSweep = (stat.leaveCount.toFloat() / totalLeavesInYear.toFloat()) * 360f * sweepFraction
                                val drawSweep = (rawSweep - gapDeg).coerceAtLeast(2f)
                                val isSel = idx == selectedRankIndex
                                val color = analyticsPalette[idx % analyticsPalette.size]
                                val inset = if (isSel) strokeW / 2f - 2.dp.toPx() else strokeW / 2f + 2.dp.toPx()

                                drawArc(
                                    color = if (selectedRankIndex >= 0 && !isSel) color.copy(alpha = 0.45f) else color,
                                    startAngle = startAngle,
                                    sweepAngle = drawSweep,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                                    style = Stroke(
                                        width = if (isSel) strokeW + selectedExtra else strokeW,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                startAngle += rawSweep
                            }
                        }

                        // Donut Center Metric
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (activeSlice != null) {
                                val activeColor = analyticsPalette[selectedRankIndex % analyticsPalette.size]
                                Text(
                                    text = "${activeSlice.percentage.roundToInt()}%",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = activeColor
                                )
                                Text(
                                    text = formatRank(activeSlice.rankRaw, currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 96.dp)
                                )
                                Text(
                                    text = "${activeSlice.leaveCount} • ${activeSlice.totalDays} ${AppStrings.get("days", currentLang)}",
                                    fontSize = 10.sp,
                                    color = textSecondary
                                )
                            } else {
                                Text(
                                    text = "$totalLeavesInYear",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get("analytics_all_ranks_total", currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                }

                val legendContent: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rankStats.forEachIndexed { idx, stat ->
                            val color = analyticsPalette[idx % analyticsPalette.size]
                            val isSel = idx == selectedRankIndex
                            Surface(
                                onClick = { onSelectRank(idx) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp,
                                        isDark = isDarkMode,
                                        accent = color,
                                        secondaryAccent = color,
                                        isSelected = isSel,
                                        softTintWhenSelected = true
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatRank(stat.rankRaw, currentLang),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSel) FontWeight.Black else FontWeight.Bold,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${stat.leaveCount} (${stat.percentage.roundToInt()}%) • ${stat.totalDays}${AppStrings.get("days", currentLang).firstOrNull() ?: ""}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = color
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (stat.percentage / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50.dp)),
                                        color = color,
                                        trackColor = if (isDarkMode) Color(0x33475569) else Color(0x33CBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isTablet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        donutContent()
                        legendContent(Modifier.weight(1f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        donutContent()
                        legendContent(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecisionInsightsCard(
    report: LeaveAnalyticsReport,
    currentLang: AppLanguage,
    isDarkMode: Boolean
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val monthNames = remember(currentLang) { getLocalizedMonthFullNames(currentLang) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = LiquidGlassDefaults.CardShape,
                elevation = 4.dp,
                borderAlpha = 0.85f,
                isDark = isDarkMode,
                cornerRadius = 24.dp
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.MilitaryTech,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = AppStrings.get("analytics_decision_insights", currentLang),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = textPrimary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InsightMiniTile(
                    label = AppStrings.get("analytics_peak_month", currentLang),
                    value = report.peakMonthIndex?.let { "${monthNames[it]} (${report.peakMonthCount})" } ?: "—",
                    accent = VibrantCyan,
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                InsightMiniTile(
                    label = AppStrings.get("analytics_top_rank", currentLang),
                    value = report.topRankRaw?.let { formatRank(it, currentLang) } ?: "—",
                    accent = RoyalBlueAccent,
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                InsightMiniTile(
                    label = AppStrings.get("analytics_top_leave_type", currentLang),
                    value = report.topLeaveTypeRaw?.let { formatLeaveType(it, currentLang) } ?: "—",
                    accent = EmeraldSuccess,
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            if (report.leaveTypeStats.isNotEmpty()) {
                Text(
                    text = AppStrings.get("analytics_leave_types_title", currentLang),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.leaveTypeStats.forEachIndexed { idx, lt ->
                        val color = analyticsPalette[(idx + 2) % analyticsPalette.size]
                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                isDark = isDarkMode,
                                accent = color,
                                secondaryAccent = color,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                        ) {
                            Text(
                                text = "${formatLeaveType(lt.leaveTypeRaw, currentLang)}: ${lt.leaveCount} (${lt.totalDays} ${AppStrings.get("days", currentLang)})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkMode) Color.White else color,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMiniTile(
    label: String,
    value: String,
    accent: Color,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val tilePreset = LocalThemePreset.current
    val effectiveTileDark = tilePreset?.isDark ?: isDarkMode
    val tileTextSecondary = tilePreset?.textSecondary ?: if (effectiveTileDark) Color(0xFF94A3B8) else SlateTextSecondary

    Box(
        modifier = modifier.liquidGlassPanel(
            shape = RoundedCornerShape(14.dp),
            cornerRadius = 14.dp,
            isDark = effectiveTileDark,
            accent = accent,
            secondaryAccent = accent,
            isSelected = true,
            softTintWhenSelected = true
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = tileTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonnelAnnualStatCard(
    stat: PersonnelAnnualLeaveStat,
    selectedYear: Int,
    dutyThreshold: Int,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    onClick: (() -> Unit)?
) {
    val cardPreset = LocalThemePreset.current
    val effectiveCardDark = cardPreset?.isDark ?: isDarkMode
    val textPrimary = cardPreset?.textPrimary ?: if (effectiveCardDark) Color.White else SlateTextPrimary
    val textSecondary = cardPreset?.textSecondary ?: if (effectiveCardDark) Color(0xFF94A3B8) else SlateTextSecondary
    val refColor = if (stat.referenceSource == ReferenceDateSource.LAST_LEAVE_RETURN) EmeraldSuccess else AmberWarning
    val refSourceLabel = AppStrings.get(
        if (stat.referenceSource == ReferenceDateSource.LAST_LEAVE_RETURN) {
            "analytics_ref_last_leave"
        } else {
            "analytics_ref_added_date"
        },
        currentLang
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                borderAlpha = 0.85f,
                isDark = isDarkMode,
                cornerRadius = 22.dp
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(14.dp)
            .testTag("personnel_annual_stat_${stat.registrationNumber}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header row: Name + Rank + Annual Leave Count Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stat.getLocalizedName(currentLang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!stat.isActiveInPersonnel) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0x3364748B)
                            ) {
                                Text(
                                    text = AppStrings.get("analytics_archived_tag", currentLang),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val cardAccent = LocalThemePreset.current?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                isDark = isDarkMode,
                                accent = cardAccent,
                                secondaryAccent = RoyalBlueAccent,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                        ) {
                            Text(
                                text = formatRank(stat.rankRaw, currentLang),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = cardAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                isDark = isDarkMode,
                                accent = cardAccent,
                                secondaryAccent = RoyalBlueAccent
                            )
                        ) {
                            Text(
                                text = stat.registrationNumber,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Annual Utilization Summary Badge
                val utilAccent = LocalThemePreset.current?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                Box(
                    modifier = Modifier.liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = isDarkMode,
                        accent = utilAccent,
                        secondaryAccent = utilAccent,
                        isSelected = stat.leavesCountInYear > 0,
                        softTintWhenSelected = true
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${stat.leavesCountInYear} ${AppStrings.get("analytics_leaves_unit", currentLang)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (stat.leavesCountInYear > 0) utilAccent else textSecondary
                        )
                        Text(
                            text = "${stat.totalDaysInYear} ${AppStrings.get("days", currentLang)} ($selectedYear)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary
                        )
                    }
                }
            }

            // Duty Reference Date Strip (Last Leave Return Date vs Personnel Added Date)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        isDark = isDarkMode,
                        accent = refColor,
                        secondaryAccent = refColor,
                        isSelected = true,
                        softTintWhenSelected = true
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (stat.referenceSource == ReferenceDateSource.LAST_LEAVE_RETURN) {
                                Icons.Default.EventAvailable
                            } else {
                                Icons.Default.DateRange
                            },
                            contentDescription = null,
                            tint = refColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "${AppStrings.get("analytics_ref_date_label", currentLang)}: ${stat.formattedReferenceDate}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = refSourceLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = refColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.46f, fill = false)
                            .liquidGlassPanel(
                                shape = RoundedCornerShape(10.dp),
                                cornerRadius = 10.dp,
                                isDark = isDarkMode,
                                accent = if (stat.isEligible) AmberWarning else refColor,
                                secondaryAccent = refColor,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                    ) {
                        val formattedRefDays = if (stat.daysSinceReference < 0L) {
                            "\u200E${stat.daysSinceReference}\u200E"
                        } else {
                            "${stat.daysSinceReference}"
                        }
                        Text(
                            text = "${AppStrings.get("analytics_elapsed_since_ref", currentLang)} $formattedRefDays ${AppStrings.get("days", currentLang)}" +
                                if (stat.isEligible) " • ${AppStrings.get("badge_eligible", currentLang)}" else "",
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (stat.isEligible) AmberWarning else refColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Leave Types Breakdown Chips for the year
            if (stat.leavesByType.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val typeChipAccent = LocalThemePreset.current?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                    stat.leavesByType.forEach { (typeRaw, count) ->
                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                isDark = isDarkMode,
                                accent = typeChipAccent,
                                secondaryAccent = RoyalBlueAccent,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                        ) {
                            Text(
                                text = "${formatLeaveType(typeRaw, currentLang)}: $count",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = typeChipAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = AppStrings.get("analytics_no_leaves_year", currentLang),
                    fontSize = 10.5.sp,
                    color = textSecondary
                )
            }
        }
    }
}

private fun getLocalizedMonthShortNames(lang: AppLanguage): List<String> = when (lang) {
    AppLanguage.ARABIC -> listOf("جان", "فيف", "مار", "أفر", "ماي", "جوا", "جوي", "أوت", "سبت", "أكت", "نوف", "ديس")
    AppLanguage.TAMAZIGHT -> listOf("Yen", "Fur", "Meɣ", "Yeb", "Mag", "Yun", "Yul", "Ɣuc", "Cte", "Tub", "Wam", "Duj")
    AppLanguage.FRENCH -> listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Aoû", "Sep", "Oct", "Nov", "Déc")
    AppLanguage.ENGLISH -> listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
}

private fun getLocalizedMonthFullNames(lang: AppLanguage): List<String> = when (lang) {
    AppLanguage.ARABIC -> listOf(
        "جانفي", "فيفري", "مارس", "أفريل", "ماي", "جوان",
        "جويلية", "أوت", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )
    AppLanguage.TAMAZIGHT -> listOf(
        "Yennayer", "Fuṛaṛ", "Meɣres", "Yebrir", "Maggu", "Yunyu",
        "Yulyu", "Ɣuct", "Ctember", "Tuber", "Wamber", "Dujembeṛ"
    )
    AppLanguage.FRENCH -> listOf(
        "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
        "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    )
    AppLanguage.ENGLISH -> listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
}
