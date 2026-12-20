package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PermanenceMonthSummary
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun PermanenceHeaderCard(
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    monthTitle: String,
    canPrevMonth: Boolean,
    isArchiveEntryMode: Boolean = false,
    isArchivedMonth: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpCurrentMonth: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = 5.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isArchivedMonth) {
                Text(
                    text = AppStrings.get("permanence_archived_chip", currentLang),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberWarning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            // Month Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (effectiveDark) Color(0x6613202B) else primaryAccent.copy(alpha = 0.08f)
                    )
                    .border(
                        1.dp,
                        primaryAccent.copy(alpha = if (effectiveDark) 0.25f else 0.20f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isArchiveEntryMode) {
                    Surface(
                        onClick = onPrevMonth,
                        enabled = canPrevMonth,
                        shape = RoundedCornerShape(12.dp),
                        color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.12f),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("permanence_prev_month_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = AppStrings.get("permanence_archive_open_btn", currentLang),
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_archive_open_btn", currentLang),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onPrevMonth,
                        enabled = canPrevMonth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("permanence_prev_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = AppStrings.get("permanence_prev_month", currentLang),
                            tint = if (canPrevMonth) primaryAccent else primaryAccent.copy(alpha = 0.28f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onJumpCurrentMonth)
                        .testTag("permanence_month_label"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = monthTitle.replaceFirstChar { it.uppercase() },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("permanence_next_month_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = AppStrings.get("permanence_next_month", currentLang),
                        tint = primaryAccent
                    )
                }
            }
        }
    }
}

@Composable
internal fun PermanenceActionBar(
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    isReadOnly: Boolean = false,
    isArchivedMonth: Boolean = false,
    canSwap: Boolean,
    onOpenOrder: () -> Unit,
    onOpenSwap: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isReadOnly) {
            val bannerAccent = if (isArchivedMonth) AmberWarning else EmeraldSuccess
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bannerAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(if (isArchivedMonth) "permanence_archived_banner" else "permanence_readonly_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = bannerAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = AppStrings.get(
                            if (isArchivedMonth) "permanence_archived_readonly" else "role_readonly_notice",
                            currentLang
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = bannerAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            // Side-by-side row: Duty Order + Swap Two Shifts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenOrder,
                    shape = RoundedCornerShape(14.dp),
                    color = if (effectiveDark) Color(0xAA162432) else Color(0xE8FFFFFF),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("permanence_order_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("permanence_order_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onOpenSwap,
                    enabled = canSwap,
                    shape = RoundedCornerShape(14.dp),
                    color = if (effectiveDark) Color(0xAA162432) else Color(0xE8FFFFFF),
                    border = BorderStroke(
                        1.dp,
                        if (canSwap) primaryAccent.copy(alpha = 0.45f) else textPrimary.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("permanence_swap_open_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = if (canSwap) primaryAccent else textPrimary.copy(alpha = 0.35f),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("permanence_swap_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canSwap) textPrimary else textPrimary.copy(alpha = 0.35f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PermanenceConflictBanner(
    conflictCount: Int,
    hasLockedConflicts: Boolean = false,
    allConflictsLocked: Boolean = false,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    isReadOnly: Boolean = false,
    animationsEnabled: Boolean = true,
    onFix: () -> Unit
) {
    val calmRed = calmSoftRedAccent(effectiveDark)
    val bannerShape = RoundedCornerShape(18.dp)
    Surface(
        shape = bannerShape,
        color = calmRed.copy(alpha = if (effectiveDark) 0.08f else 0.04f),
        border = BorderStroke(1.25.dp, calmRed.copy(alpha = 0.78f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permanence_conflict_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                tint = calmRed,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${AppStrings.get("permanence_conflict_banner", currentLang)} ($conflictCount)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                if (hasLockedConflicts) {
                    Text(
                        text = AppStrings.get("permanence_locked_conflicts_kept", currentLang),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = AmberWarning
                    )
                }
            }
            if (!isReadOnly && !allConflictsLocked) {
                Surface(
                    onClick = onFix,
                    shape = RoundedCornerShape(12.dp),
                    color = calmRed.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, calmRed.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("permanence_conflict_fix_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = AppStrings.get("permanence_conflict_fix", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = calmRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PermanenceKpiStrip(
    summary: PermanenceMonthSummary,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    val restDisplay = summary.minRestGapAcrossRoster?.let {
        "$it ${AppStrings.get("permanence_days_unit", currentLang)}"
    } ?: "-"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PermanenceKpiCard(
            title = AppStrings.get("permanence_kpi_eligible", currentLang),
            value = "${summary.availableThisMonthCount}/${summary.eligiblePersonnelCount}",
            subtitle = if (summary.onLeaveCount > 0) {
                "${summary.onLeaveCount} ${AppStrings.get("permanence_on_leave_short", currentLang)}"
            } else {
                "${summary.totalAssignedDays}/${summary.daysInMonth} ${AppStrings.get("permanence_days_unit", currentLang)}"
            },
            accent = primaryAccent,
            icon = Icons.Default.Group,
            effectiveDark = effectiveDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("permanence_kpi_eligible")
        )

        PermanenceKpiCard(
            title = AppStrings.get("permanence_kpi_fairness", currentLang),
            value = "${summary.fairnessPercentage}%",
            subtitle = "Δ ${summary.fairnessSpreadDays} ${AppStrings.get("permanence_days_unit", currentLang)}",
            accent = EmeraldSuccess,
            icon = Icons.Default.Balance,
            effectiveDark = effectiveDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("permanence_kpi_fairness")
        )

        PermanenceKpiCard(
            title = AppStrings.get("permanence_kpi_min_rest", currentLang),
            value = restDisplay,
            subtitle = "${summary.totalWeekendBlocks} ${AppStrings.get("permanence_weekends_unit", currentLang)}",
            accent = AmberWarning,
            icon = Icons.Default.Schedule,
            effectiveDark = effectiveDark,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("permanence_kpi_min_rest")
        )
    }
}

@Composable
private fun PermanenceKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            elevation = 3.dp,
            isDark = effectiveDark,
            cornerRadius = 14.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = value,
                    fontSize = 13.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = title,
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 8.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun PermanenceViewModeTabs(
    activeTab: PermanenceSubTab,
    onSelectTab: (PermanenceSubTab) -> Unit,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    val tabs = listOf(
        Triple(PermanenceSubTab.CALENDAR, Icons.Default.CalendarMonth, "permanence_view_calendar"),
        Triple(PermanenceSubTab.LIST, Icons.AutoMirrored.Filled.ViewList, "permanence_view_list"),
        Triple(PermanenceSubTab.ROSTER, Icons.Default.Balance, "permanence_view_roster")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(18.dp),
                elevation = 2.dp,
                isDark = effectiveDark,
                cornerRadius = 18.dp
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        tabs.forEach { (tab, icon, labelKey) ->
            val selected = activeTab == tab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(13.dp),
                color = if (selected) {
                    primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                } else Color.Transparent,
                border = if (selected) {
                    BorderStroke(1.dp, primaryAccent.copy(alpha = 0.55f))
                } else null,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("permanence_tab_${tab.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) primaryAccent else textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(labelKey, currentLang),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) textPrimary else textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PermanenceLegendStrip(
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textSecondary: Color
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PermanenceLegendDot(
            color = AmberWarning,
            label = AppStrings.get("permanence_legend_weekend", currentLang),
            textSecondary = textSecondary
        )
        PermanenceLegendDot(
            color = primaryAccent,
            label = AppStrings.get("permanence_legend_locked", currentLang),
            textSecondary = textSecondary
        )
        PermanenceLegendDot(
            color = calmSoftRedAccent(effectiveDark),
            label = AppStrings.get("permanence_legend_conflict", currentLang),
            textSecondary = textSecondary
        )
    }
}

@Composable
private fun PermanenceLegendDot(
    color: Color,
    label: String,
    textSecondary: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = textSecondary,
            maxLines = 1
        )
    }
}
