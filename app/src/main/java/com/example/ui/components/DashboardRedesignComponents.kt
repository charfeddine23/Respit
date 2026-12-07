package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkTealBorder
import com.example.ui.theme.GlassCardBorder
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SeriesAmberStart
import com.example.ui.theme.SeriesBlueStart
import com.example.ui.theme.SeriesCyanEnd
import com.example.ui.theme.SeriesEmeraldEnd
import com.example.ui.theme.SeriesEmeraldStart
import com.example.ui.theme.SeriesOrangeEnd
import com.example.ui.theme.SeriesPurpleStart
import com.example.ui.theme.SeriesTealStart
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
fun DashboardPillSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onOpenFilter: () -> Unit,
    recentSearches: List<String> = emptyList(),
    onSelectRecentSearch: (String) -> Unit = {},
    onRemoveRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    activeFilterCount: Int = 0,
    isDarkMode: Boolean = false,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    searchFieldTestTag: String = "search_field",
    filterButtonTestTag: String = "filter_sort_dialog_button",
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val innerFieldBg = if (effectiveDark) Color(0xFF1A253A) else Color(0xFFF6F7FB)
    val innerFieldBorder = if (effectiveDark) DarkTealBorder else GlassCardBorder

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(20.dp),
                    elevation = 4.dp,
                    isDark = effectiveDark,
                    cornerRadius = 20.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = innerFieldBg,
                    border = BorderStroke(1.dp, innerFieldBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = AppStrings.get("search_label", currentLang),
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = AppStrings.get("search_placeholder", currentLang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 13.5.sp,
                                    color = textSecondary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(primaryAccent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(searchFieldTestTag)
                            )
                        }

                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = AppStrings.get("clear_search", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }

                Surface(
                    onClick = onOpenFilter,
                    shape = RoundedCornerShape(14.dp),
                    color = if (activeFilterCount > 0) {
                        primaryAccent
                    } else {
                        primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (activeFilterCount > 0) primaryAccent else primaryAccent.copy(alpha = if (effectiveDark) 0.30f else 0.18f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(filterButtonTestTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                if (activeFilterCount > 0) {
                                    Badge(
                                        containerColor = CoralRedAccent,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = "$activeFilterCount",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = AppStrings.get("filter_sort_btn", currentLang),
                                tint = if (activeFilterCount > 0) contrastOnAccent(primaryAccent) else primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (recentSearches.isNotEmpty()) {
            val chipSurface = preset?.surfacePrimary ?: if (effectiveDark) Color(0xFF172135) else Color.White
            val chipBorder = preset?.borderAccent?.copy(alpha = 0.28f)
                ?: if (effectiveDark) DarkTealBorder else GlassCardBorder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = AppStrings.get("recent_searches_title", currentLang),
                    tint = textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = AppStrings.get("recent_searches_title", currentLang),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = textSecondary,
                    fontSize = 11.sp
                )
                recentSearches.forEach { queryItem ->
                    val isMatched = searchQuery == queryItem
                    Surface(
                        shape = CircleShape,
                        color = if (isMatched) {
                            primaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.11f)
                        } else {
                            chipSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isMatched) primaryAccent.copy(alpha = 0.55f) else chipBorder
                        ),
                        onClick = { onSelectRecentSearch(queryItem) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                        ) {
                            Text(
                                text = queryItem,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isMatched) primaryAccent else textPrimary,
                                fontSize = 11.5.sp
                            )
                            IconButton(
                                onClick = { onRemoveRecentSearch(queryItem) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = AppStrings.get("delete", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onClearRecentSearches,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text(
                        text = AppStrings.get("clear_btn", currentLang),
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralRedAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardQuickActionRow(
    urgentCount: Int,
    scheduledLeavesCount: Int = 0,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isReadOnly: Boolean = false,
    onAddPersonnel: () -> Unit,
    onOpenUrgentAlerts: () -> Unit,
    onAddLeave: () -> Unit = {},
    onOpenScheduledLeaves: () -> Unit = {},
    onOpenDatabase: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(primaryAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = AppStrings.get("section_quick_sessions", currentLang),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Exact ordered Quick Actions:
        // Admin (full freedom): 1. Add person | 2. Add New Leave \n 3. Scheduled Leaves | 4. Urgent alerts
        // User (view-only):     1. Scheduled Leaves | 2. Urgent alerts
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isReadOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SessionGradientActionTile(
                        label = AppStrings.get("add_person_btn", currentLang),
                        subBadge = "+ ${AppStrings.get("unit_personnel_count", currentLang)}",
                        icon = Icons.Default.Add,
                        gradientColors = listOf(SeriesPurpleStart, RoyalBlueAccent),
                        badgeCount = 0,
                        testTag = "action_btn_add_personnel",
                        onClick = onAddPersonnel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    SessionGradientActionTile(
                        label = AppStrings.get("add_leave_dialog_title", currentLang),
                        subBadge = "+ ${AppStrings.get("stat_on_leave", currentLang)}",
                        icon = Icons.Default.EventAvailable,
                        gradientColors = listOf(SeriesBlueStart, SeriesCyanEnd),
                        badgeCount = 0,
                        testTag = "action_btn_add_leave",
                        onClick = onAddLeave,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SessionGradientActionTile(
                    label = AppStrings.get("filter_scheduled_future", currentLang),
                    subBadge = "$scheduledLeavesCount",
                    icon = Icons.Default.Schedule,
                    gradientColors = listOf(SeriesTealStart, SeriesEmeraldEnd),
                    badgeCount = scheduledLeavesCount,
                    testTag = "action_btn_scheduled_leaves",
                    onClick = onOpenScheduledLeaves,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                SessionGradientActionTile(
                    label = AppStrings.get("urgent_alerts_short", currentLang),
                    subBadge = if (urgentCount > 0) "$urgentCount" else "0",
                    icon = Icons.Outlined.Notifications,
                    gradientColors = listOf(SeriesAmberStart, SeriesOrangeEnd),
                    badgeCount = urgentCount,
                    testTag = "action_btn_urgent_alerts",
                    onClick = onOpenUrgentAlerts,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun SessionGradientActionTile(
    label: String,
    subBadge: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    badgeCount: Int,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(18.dp)
    val leadColor = gradientColors.first()

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .shadow(
                elevation = 5.dp,
                shape = tileShape,
                clip = false,
                ambientColor = leadColor.copy(alpha = 0.22f),
                spotColor = leadColor.copy(alpha = 0.30f)
            )
            .clip(tileShape)
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.22f), tileShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 9.dp, vertical = 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (badgeCount > 0) Color.White else Color.White.copy(alpha = 0.22f)
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = subBadge,
                        color = if (badgeCount > 0) leadColor else Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

