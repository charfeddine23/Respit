package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.example.ui.components.AnalyticsSkeletonContent
import com.example.ui.components.shouldShowCloudShimmer
import com.example.data.PersonnelAnnualLeaveStat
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
import com.example.util.AppStrings
import java.util.Locale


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
