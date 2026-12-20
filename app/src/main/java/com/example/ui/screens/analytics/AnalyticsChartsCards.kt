package com.example.ui.screens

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MonthlyLeaveStat
import com.example.data.RankLeaveStat
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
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
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt


@Composable
internal fun MonthlyLeavesChartCard(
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
internal fun RankDistributionChartCard(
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
