package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveAnalyticsReport
import com.example.data.PersonnelAnnualLeaveStat
import com.example.data.ReferenceDateSource
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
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


@Composable
internal fun AnalyticsKpiCard(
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


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DecisionInsightsCard(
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
internal fun PersonnelAnnualStatCard(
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
                                accent = if (stat.isEligible) {
                                    if (isDarkMode) EligibleDeepRedDark else EligibleDeepRed
                                } else {
                                    refColor
                                },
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
                            color = if (stat.isEligible) {
                                if (isDarkMode) EligibleDeepRedDark else EligibleDeepRed
                            } else {
                                refColor
                            },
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
