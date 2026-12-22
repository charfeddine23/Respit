package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun PermanenceArchiveView(
    entries: List<PermanenceArchiveMonthEntry>,
    selectedYearMonth: String,
    onSelectYearMonth: (String) -> Unit,
    onBack: () -> Unit,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean,
    maxContentWidth: Dp,
    horizPad: Dp,
    topBarClearance: Dp,
    bottomDockClearance: Dp
) {
    val activeEntry = entries.firstOrNull { it.yearMonth == selectedYearMonth }
        ?: entries.firstOrNull { it.archivedDays.isNotEmpty() }
        ?: entries.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = maxContentWidth)
            .testTag("permanence_archive_page"),
        contentPadding = PaddingValues(
            start = horizPad,
            end = horizPad,
            top = topBarClearance + 10.dp,
            bottom = maxOf(bottomDockClearance + 24.dp, 112.dp)
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.11f))
                            .testTag("permanence_archive_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("permanence_archive_back", currentLang),
                            tint = primaryAccent
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_archive_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = AppStrings.get("permanence_archive_sub", currentLang),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = AmberWarning.copy(alpha = if (effectiveDark) 0.20f else 0.13f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.42f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_archived_chip", currentLang),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                        }
                    }
                }
            }
        }

        if (entries.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        val isSelected = activeEntry?.yearMonth == entry.yearMonth
                        Surface(
                            onClick = { onSelectYearMonth(entry.yearMonth) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.15f)
                            } else {
                                if (effectiveDark) Color(0x8813202B) else Color(0xE8FFFFFF)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) primaryAccent else textSecondary.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_archive_month_chip_${entry.yearMonth}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.monthTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) primaryAccent else textPrimary
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = primaryAccent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${entry.archivedDays.size}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryAccent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val currentArchivedDays = activeEntry?.archivedDays.orEmpty()
        val currentArchivedWeeks = activeEntry?.weekRows.orEmpty()
        val currentArchivedWeekends = activeEntry?.completedWeekendsCount ?: 0

        item {
            val shape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = shape,
                        elevation = 3.dp,
                        isDark = effectiveDark,
                        cornerRadius = 18.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${currentArchivedDays.size}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryAccent
                                )
                                Text(
                                    text = AppStrings.get("permanence_archive_days_count", currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$currentArchivedWeekends",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AmberWarning
                                )
                                Text(
                                    text = AppStrings.get("permanence_archive_weekends_count", currentLang),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_archive_weekend_rule_note", currentLang),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (currentArchivedWeeks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            elevation = 3.dp,
                            isDark = effectiveDark,
                            cornerRadius = 22.dp
                        )
                        .testTag("permanence_archive_empty")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(primaryAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = AppStrings.get("permanence_archive_empty_title", currentLang),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = AppStrings.get("permanence_archive_empty_desc", currentLang),
                            fontSize = 12.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = currentArchivedWeeks,
                key = { "archive_week_${activeEntry?.yearMonth}_${it.weekIndex}" }
            ) { week ->
                PermanenceWeekBlockCard(
                    week = week,
                    todayDayOfMonth = -1,
                    currentLang = currentLang,
                    effectiveDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    secondaryAccent = secondaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    animationsEnabled = animationsEnabled,
                    isInteractive = false,
                    tagPrefix = "permanence_archive",
                    onDayClick = {}
                )
            }
        }
    }
}
