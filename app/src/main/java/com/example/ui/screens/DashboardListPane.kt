package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppNavPage
import com.example.ui.components.DashboardPillSearchBar
import com.example.ui.components.DashboardQuickActionRow
import com.example.ui.components.PersonnelCard
import com.example.ui.components.StatisticsSection
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val HomeIndigoAccent = Color(0xFF5B3DF5)

@Composable
fun DashboardListPane(
    modifier: Modifier = Modifier,
    context: Context,
    viewModel: PersonnelViewModel,
    listState: LazyListState,
    contentPadding: PaddingValues,
    bottomSpacerHeight: Dp,
    personnelList: List<Personnel>,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>> = emptyMap(),
    stats: DashboardStats,
    searchQuery: String,
    recentSearches: List<String>,
    selectedRank: String,
    selectedStatus: String,
    currentSort: SortOption,
    dutyThreshold: Int,
    todayMillis: Long,
    resumeRefreshCount: Int,
    cloudSyncState: CloudSyncStatusSnapshot,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isReadOnlyUser: Boolean,
    greetingUserName: String = "",
    onSwitchRole: () -> Unit,
    onNavigatePage: (AppNavPage) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAddPersonnel: () -> Unit,
    onOpenAddLeave: () -> Unit = {},
    onOpenScheduledLeaves: () -> Unit = {},
    onOpenFilterDialog: () -> Unit,
    onSelectPersonDetail: (Long) -> Unit,
    onSwipeDeleted: (Personnel) -> Unit
) {
    val activeThemePreset = LocalThemePreset.current
    val activeDashboardFilterCount = (if (selectedStatus != "ALL") 1 else 0) +
        (if (selectedRank != "ALL") 1 else 0) +
        (if (currentSort != SortOption.RETURN_SOON) 1 else 0)
    val eligibleDashboardList = remember(
        personnelList,
        allLeavesList,
        dutyThreshold,
        todayMillis
    ) {
        personnelList.filter { person ->
            person.status == LeaveStatus.ON_DUTY &&
                person.isEligibleForLeave(dutyThreshold, allLeavesList, todayMillis)
        }
    }
    val totalEligibleCount = stats.eligible

    val effectiveDashDark = activeThemePreset?.isDark ?: isDarkMode
    val dashTextPrimary = activeThemePreset?.textPrimary
        ?: if (effectiveDashDark) Color.White else Color(0xFF15192B)
    val dashTextSecondary = activeThemePreset?.textSecondary
        ?: if (effectiveDashDark) Color(0xFF94A3B8) else Color(0xFF9CA3AF)
    val dashAccent = activeThemePreset?.primary
        ?: if (effectiveDashDark) CyanGlow else HomeIndigoAccent

    val greetingKey = remember(todayMillis, resumeRefreshCount) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "greeting_morning"
            hour < 17 -> "greeting_afternoon"
            else -> "greeting_evening"
        }
    }
    val formattedDatePill = remember(currentLang, todayMillis, resumeRefreshCount) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEE, MMM d", locale)
            .format(Date())
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Minimal Mockup Top Row: 2-line Menu Icon + Sync/Role Pill + Solid Purple Person Avatar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onNavigatePage(AppNavPage.SETTINGS) }
                        .testTag("home_menu_shortcut_btn"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        val strokeW = 2.4.dp.toPx()
                        val strokeColor = dashTextPrimary.copy(alpha = 0.78f)
                        drawLine(
                            color = strokeColor,
                            start = Offset(0f, size.height * 0.34f),
                            end = Offset(size.width * 0.92f, size.height * 0.34f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = strokeColor,
                            start = Offset(0f, size.height * 0.68f),
                            end = Offset(size.width * 0.58f, size.height * 0.68f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST) {
                        val syncBadgeTint = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> EmeraldSuccess
                            CloudSyncPhase.SYNCING -> dashAccent
                            CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                            CloudSyncPhase.ERROR -> RedDanger
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> dashTextSecondary
                        }
                        val syncBadgeIcon = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                            CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                            CloudSyncPhase.OFFLINE_PENDING,
                            CloudSyncPhase.ERROR,
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                        }
                        val syncStatusDesc = when (cloudSyncState.phase) {
                            CloudSyncPhase.SYNCED -> AppStrings.get("cloud_sync_synced", currentLang)
                            CloudSyncPhase.SYNCING -> AppStrings.get("cloud_sync_syncing", currentLang)
                            CloudSyncPhase.OFFLINE_PENDING -> AppStrings.get("cloud_sync_offline", currentLang)
                            CloudSyncPhase.ERROR -> AppStrings.get("cloud_sync_error", currentLang)
                            CloudSyncPhase.IDLE,
                            CloudSyncPhase.LOCAL_ONLY_GUEST -> AppStrings.get("cloud_sync_title", currentLang)
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.triggerManualCloudSync()
                                    Toast.makeText(
                                        context,
                                        AppStrings.get("cloud_sync_syncing", currentLang),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .testTag("dashboard_cloud_sync_pill"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = syncBadgeIcon,
                                contentDescription = syncStatusDesc,
                                tint = syncBadgeTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val roleTint = if (isReadOnlyUser) EmeraldSuccess else HomeIndigoAccent
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable { onSwitchRole() }
                            .testTag("dashboard_role_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 32.dp)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 50.dp,
                                    isDark = effectiveDashDark,
                                    accent = roleTint,
                                    isSelected = true,
                                    softTintWhenSelected = true
                                )
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isReadOnlyUser) Icons.Default.Person else Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = roleTint,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = AppStrings.get(
                                        if (isReadOnlyUser) "role_user_badge" else "role_admin_badge",
                                        currentLang
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = roleTint,
                                    maxLines = 1
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(HomeIndigoAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = AppStrings.get(
                                    if (isReadOnlyUser) "role_user_badge" else "role_admin_badge",
                                    currentLang
                                ),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Hero Mockup Greeting: "Hello, **Name!**" + muted subtitle directly underneath
        item {
            val greetingPrefix = AppStrings.get(greetingKey, currentLang)
            val cleanGreetingUser = greetingUserName.trim()
            val greetingAnnotatedText = remember(
                greetingPrefix,
                cleanGreetingUser,
                dashTextPrimary
            ) {
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = dashTextPrimary,
                            fontWeight = FontWeight.Normal
                        )
                    ) {
                        append(if (cleanGreetingUser.isNotEmpty()) "$greetingPrefix, " else greetingPrefix)
                    }
                    if (cleanGreetingUser.isNotEmpty()) {
                        withStyle(
                            SpanStyle(
                                color = dashTextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append("$cleanGreetingUser!")
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = greetingAnnotatedText,
                    fontSize = 25.sp,
                    lineHeight = 31.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("dashboard_greeting_text")
                )
                Text(
                    text = "${AppStrings.get("personnel_overview_title", currentLang)}  •  $formattedDatePill",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = dashTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("dashboard_personnel_overview_title")
                )
            }
        }

        // 3. Mockup 3-Pill Category Header + Portrait Violet Cards + Centered Dots
        item {
            StatisticsSection(
                stats = stats,
                currentLang = currentLang,
                selectedStatus = selectedStatus,
                onSelectStatus = {
                    viewModel.selectedStatus.value = it
                    onNavigatePage(AppNavPage.RECORDS)
                },
                onOpenAnalytics = {
                    onNavigatePage(AppNavPage.ANALYTICS)
                },
                onOpenFilterDialog = onOpenFilterDialog,
                onOpenPermanence = {
                    onNavigatePage(AppNavPage.PERMANENCE)
                },
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled
            )
        }

        // 4. Single-Row Swipeable Compact Quick Actions
        item {
            val scheduledLeavesCount = remember(upcomingScheduledLeavesMap) {
                upcomingScheduledLeavesMap.values.sumOf { it.size }
            }
            DashboardQuickActionRow(
                urgentCount = stats.overdue + stats.returningToday,
                scheduledLeavesCount = scheduledLeavesCount,
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                isReadOnly = isReadOnlyUser,
                onAddPersonnel = {
                    if (!isReadOnlyUser) {
                        onOpenAddPersonnel()
                    }
                },
                onAddLeave = {
                    if (!isReadOnlyUser) {
                        onOpenAddLeave()
                    }
                },
                onOpenScheduledLeaves = onOpenScheduledLeaves,
                onOpenUrgentAlerts = onOpenNotifications
            )
        }

        // 5. Mockup "Progress" Section with Elevated White Card & Solid Purple Circle Icon
        item {
            val progressCardBg = if (effectiveDashDark) Color(0xFF162033) else Color.White
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = AppStrings.get("progress_section_title", currentLang),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = dashTextPrimary,
                    modifier = Modifier.testTag("home_progress_section_title")
                )

                Surface(
                    onClick = { onNavigatePage(AppNavPage.ANALYTICS) },
                    shape = RoundedCornerShape(20.dp),
                    color = progressCardBg,
                    shadowElevation = if (effectiveDashDark) 2.dp else 5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .testTag("home_progress_summary_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(HomeIndigoAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = AppStrings.get("progress_section_title", currentLang),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = AppStrings.get("home_unit_readiness_title", currentLang),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = dashTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${stats.onDuty}/${stats.total} ${AppStrings.get("on_duty_present", currentLang)}  •  ${stats.eligible} ${AppStrings.get("badge_eligible", currentLang)}",
                                fontSize = 12.sp,
                                color = dashTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = AppStrings.get("dashboard_analytics_label", currentLang),
                            tint = dashTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 6. Search & Filter Bar
        item {
            DashboardPillSearchBar(
                searchQuery = searchQuery,
                onSearchQueryChange = {
                    viewModel.searchQuery.value = it
                    if (it.trim().length >= 3) {
                        viewModel.addRecentSearch(it)
                    }
                },
                onSubmitSearch = {
                    if (searchQuery.isNotBlank()) {
                        viewModel.addRecentSearch(searchQuery)
                    }
                },
                onOpenFilter = onOpenFilterDialog,
                recentSearches = recentSearches,
                onSelectRecentSearch = { queryItem ->
                    viewModel.searchQuery.value = queryItem
                    viewModel.addRecentSearch(queryItem)
                },
                onRemoveRecentSearch = { queryItem ->
                    viewModel.removeRecentSearch(queryItem)
                },
                onClearRecentSearches = {
                    viewModel.clearRecentSearches()
                },
                activeFilterCount = activeDashboardFilterCount,
                isDarkMode = isDarkMode,
                currentLang = currentLang,
                searchFieldTestTag = "search_field",
                filterButtonTestTag = "filter_sort_dialog_button"
            )
        }

        // 7. Section Header ("Eligible Personnel (X / Y)" + "View all")
        item {
            val effectiveDashDark = activeThemePreset?.isDark ?: isDarkMode
            val dashTextPrimary = activeThemePreset?.textPrimary
                ?: if (effectiveDashDark) Color.White else SlateTextPrimary
            val dashTextSecondary = activeThemePreset?.textSecondary
                ?: if (effectiveDashDark) Color(0xFF94A3B8) else SlateTextSecondary
            val dashAccent = activeThemePreset?.primary
                ?: if (effectiveDashDark) CyanGlow else VibrantCyan

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .testTag("dashboard_eligible_persons_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                            .background(EmeraldSuccess.copy(alpha = if (effectiveDashDark) 0.20f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = AppStrings.get("eligible_persons_title", currentLang),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = dashTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(dashAccent.copy(alpha = if (effectiveDashDark) 0.20f else 0.10f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${eligibleDashboardList.size} / $totalEligibleCount",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = dashAccent
                        )
                    }
                }

                TextButton(
                    onClick = { onNavigatePage(AppNavPage.RECORDS) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("dashboard_view_all_button")
                ) {
                    Text(
                        text = AppStrings.get("view_all", currentLang),
                        fontSize = 13.sp,
                        color = dashAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Eligible Records List ONLY
        if (eligibleDashboardList.isEmpty()) {
            item {
                val effectiveDashDark = activeThemePreset?.isDark ?: isDarkMode
                val dashAccent = activeThemePreset?.primary
                    ?: if (effectiveDashDark) CyanGlow else VibrantCyan
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = LiquidGlassDefaults.CardShape,
                            elevation = 4.dp,
                            isDark = effectiveDashDark
                        )
                        .padding(24.dp)
                        .testTag("dashboard_eligible_empty_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (totalEligibleCount > 0) Icons.Default.FilterList else Icons.Default.Star,
                            contentDescription = null,
                            tint = if (totalEligibleCount > 0) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            } else {
                                AmberWarning.copy(alpha = 0.85f)
                            },
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = AppStrings.get(
                                if (totalEligibleCount > 0) "no_results" else "no_eligible_persons",
                                currentLang
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = AppStrings.get(
                                if (totalEligibleCount > 0) "no_results_desc" else "no_eligible_persons_desc",
                                currentLang
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (totalEligibleCount == 0 && allPersonnelList.isNotEmpty()) {
                            TextButton(
                                onClick = { onNavigatePage(AppNavPage.RECORDS) },
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("view_all", currentLang),
                                    color = dashAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(
                items = eligibleDashboardList,
                key = { it.id },
                contentType = { "personnel_card" }
            ) { person ->
                PersonnelCard(
                    personnel = person,
                    dutyThresholdDays = dutyThreshold,
                    onOpenDetails = {
                        onSelectPersonDetail(person.id)
                    },
                    modifier = Modifier.animateItem(
                        placementSpec = if (isDynamicAnimationsEnabled) {
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 380f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        } else null
                    ),
                    isDarkMode = isDarkMode,
                    animationsEnabled = isDynamicAnimationsEnabled,
                    currentLang = currentLang,
                    effectiveDaysSinceDuty = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn,
                    lastShortLeaveInfo = lastShortLeaveMap[person.id],
                    upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                    onTogglePin = {
                        viewModel.togglePinPersonnel(person)
                    },
                    onSwipeDelete = {
                        viewModel.deletePersonnel(person)
                        onSwipeDeleted(person)
                    },
                    isReadOnly = isReadOnlyUser
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(bottomSpacerHeight))
        }
    }
}

@Composable
fun DashboardDetailPlaceholderCard(
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .liquidGlass(
                shape = LiquidGlassDefaults.CardShape,
                elevation = 5.dp,
                isDark = effectiveDark
            )
            .padding(28.dp)
            .testTag("dashboard_detail_placeholder"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = AppStrings.get("select_person_detail_hint", currentLang),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = AppStrings.get("personnel_overview_title", currentLang),
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
