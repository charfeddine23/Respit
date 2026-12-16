package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppNavPage
import com.example.ui.components.DashboardPillSearchBar
import com.example.ui.components.DashboardQuickActionRow
import com.example.ui.components.GoogleAccountAvatar
import com.example.ui.components.PersonnelCard
import com.example.ui.components.StatisticsSection
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DirectoryLavenderTint = Color(0xFF6F63C8)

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
    allPermanenceAssignments: List<PermanenceAssignment> = emptyList(),
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>> = emptyMap(),
    stats: DashboardStats,
    notificationsCount: Int = 0,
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
    accountPhotoUrl: String? = null,
    onOpenAccountProfile: () -> Unit = {},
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
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val directoryLavender = activeThemePreset?.primary ?: if (effectiveDark) Color(0xFFA5B4FC) else DirectoryLavenderTint
    val directoryCardBg = activeThemePreset?.surfacePrimary ?: if (effectiveDark) Color(0xFF172135) else Color.White
    val directoryCardBorder = activeThemePreset?.borderAccent?.copy(alpha = 0.28f)
        ?: if (effectiveDark) Color(0xFF263550) else Color(0xFFECEEF6)
    val lavenderSoftBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)

    val activeDashboardFilterCount = (if (selectedStatus != "ALL") 1 else 0) +
        (if (selectedRank != "ALL") 1 else 0) +
        (if (currentSort != SortOption.RETURN_SOON) 1 else 0)

    val scheduledLeavesCount = remember(upcomingScheduledLeavesMap) {
        upcomingScheduledLeavesMap.values.sumOf { it.size }
    }

    var liveClockMillis by remember(todayMillis, resumeRefreshCount) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                liveClockMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val effectiveHeaderTimeMillis = remember(todayMillis, liveClockMillis) {
        if (Personnel.toStartOfDay(todayMillis) != Personnel.toStartOfDay(System.currentTimeMillis())) {
            todayMillis
        } else {
            liveClockMillis
        }
    }
    val greetingHour = remember(effectiveHeaderTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = effectiveHeaderTimeMillis }.get(Calendar.HOUR_OF_DAY)
    }
    val greetingKey = when {
        greetingHour in 5..11 -> "greeting_morning"
        greetingHour in 12..17 -> "greeting_afternoon"
        else -> "greeting_evening"
    }

    val isDefaultEligibleMode = selectedStatus == "ALL" && selectedRank == "ALL" && searchQuery.isBlank()
    val homeDisplayPersonnel = remember(
        personnelList,
        dutyReferenceMap,
        dutyThreshold,
        isDefaultEligibleMode
    ) {
        if (isDefaultEligibleMode) {
            personnelList.filter { person ->
                val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
                person.isReturnedToDuty && effectiveDays >= dutyThreshold
            }
        } else {
            personnelList
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting & Account Profile Card styled strictly with Personnel Directory white + lavender palette
        item {
            val cleanUser = greetingUserName.trim().ifEmpty {
                AppStrings.get(
                    if (isReadOnlyUser) "role_user_badge" else "greeting_admin_label",
                    currentLang
                )
            }
            val dateLocale = remember(currentLang) {
                when (currentLang) {
                    AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
                    AppLanguage.FRENCH -> Locale.FRENCH
                    AppLanguage.TAMAZIGHT -> Locale.FRENCH
                    AppLanguage.ENGLISH -> Locale.ENGLISH
                }
            }
            val formattedToday = remember(dateLocale, effectiveHeaderTimeMillis) {
                SimpleDateFormat("EEE, d MMM", dateLocale).format(Date(effectiveHeaderTimeMillis))
            }
            val hasCloudBadge = cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = directoryCardBg,
                border = BorderStroke(1.dp, directoryCardBorder),
                shadowElevation = if (effectiveDark) 0.dp else 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = AppStrings.get(greetingKey, currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = directoryLavender,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("dashboard_greeting_text")
                            )
                            Text(
                                text = "• $formattedToday",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary,
                                maxLines = 1
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = cleanUser,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("dashboard_user_name_text")
                            )

                            if (hasCloudBadge) {
                                val syncTint = when (cloudSyncState.phase) {
                                    CloudSyncPhase.SYNCED -> EmeraldSuccess
                                    CloudSyncPhase.SYNCING -> directoryLavender
                                    CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                                    CloudSyncPhase.ERROR -> RedDanger
                                    CloudSyncPhase.IDLE,
                                    CloudSyncPhase.LOCAL_ONLY_GUEST -> textSecondary
                                }
                                val syncIcon = when (cloudSyncState.phase) {
                                    CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                                    CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                                    CloudSyncPhase.OFFLINE_PENDING,
                                    CloudSyncPhase.ERROR,
                                    CloudSyncPhase.IDLE,
                                    CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                                }
                                Surface(
                                    onClick = {
                                        viewModel.triggerManualCloudSync()
                                        Toast.makeText(
                                            context,
                                            AppStrings.get("cloud_sync_syncing", currentLang),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = CircleShape,
                                    color = syncTint.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                                    border = BorderStroke(1.dp, syncTint.copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("dashboard_cloud_sync_pill")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = syncIcon,
                                            contentDescription = AppStrings.get("cloud_sync_title", currentLang),
                                            tint = syncTint,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(lavenderSoftBg)
                            .border(1.5.dp, directoryLavender.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onOpenAccountProfile)
                            .testTag("home_account_avatar_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        GoogleAccountAvatar(
                            photoUrl = accountPhotoUrl,
                            contentDescription = AppStrings.get("account_profile_title", currentLang),
                            modifier = Modifier.size(48.dp),
                            backgroundColor = directoryLavender
                        )
                    }
                }
            }
        }

        // 2. Pill Search Bar (identical component & lavender palette to Personnel Directory)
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

        // 3. Quick Actions Row (Admin vs View-Only User, unified with Personnel Directory white + lavender cards)
        item {
            DashboardQuickActionRow(
                urgentCount = stats.returningToday + stats.overdue,
                scheduledLeavesCount = scheduledLeavesCount,
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                isReadOnly = isReadOnlyUser,
                onAddPersonnel = onOpenAddPersonnel,
                onOpenUrgentAlerts = onOpenNotifications,
                onAddLeave = onOpenAddLeave,
                onOpenScheduledLeaves = onOpenScheduledLeaves,
                onOpenDatabase = { onNavigatePage(AppNavPage.DATABASE) }
            )
        }

        // 4. Overview Tabs & Interactive Carousel (harmonized with Personnel Directory palette)
        item {
            StatisticsSection(
                stats = stats,
                currentLang = currentLang,
                selectedStatus = selectedStatus,
                onSelectStatus = { viewModel.selectedStatus.value = it },
                onOpenAnalytics = { onNavigatePage(AppNavPage.ANALYTICS) },
                onOpenFilterDialog = onOpenFilterDialog,
                onOpenPermanence = { onNavigatePage(AppNavPage.PERMANENCE) },
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled
            )
        }

        // 5. Eligible Personnel Section Header matching Personnel Directory's exact header row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .testTag("dashboard_eligible_persons_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isDefaultEligibleMode) {
                            AppStrings.get("eligible_persons_title", currentLang)
                        } else {
                            AppStrings.get("personnel_list_title", currentLang)
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                color = directoryLavender.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${homeDisplayPersonnel.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = directoryLavender
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isDefaultEligibleMode) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.searchQuery.value = ""
                                    viewModel.selectedStatus.value = "ALL"
                                    viewModel.selectedRank.value = "ALL"
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("dashboard_reset_filter_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = AppStrings.get("see_all_btn", currentLang),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = directoryLavender,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onNavigatePage(AppNavPage.RECORDS) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("dashboard_view_all_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = AppStrings.get("view_all", currentLang),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = directoryLavender,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 6. Personnel Cards — exact same PersonnelCard component as Personnel Directory
        if (homeDisplayPersonnel.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (effectiveDark) Color(0xFF151E30) else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (effectiveDark) Color(0xFF24324B) else Color(0xFFECEEF6)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_eligible_empty_card")
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    color = directoryLavender.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = directoryLavender,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = AppStrings.get("no_results", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = AppStrings.get("no_results_desc", currentLang),
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = homeDisplayPersonnel,
                key = { "home-${it.id}" },
                contentType = { "personnel_card" }
            ) { person ->
                val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
                val shortLeaveInfo = lastShortLeaveMap[person.id]
                PersonnelCard(
                    personnel = person,
                    dutyThresholdDays = dutyThreshold,
                    onOpenDetails = { onSelectPersonDetail(person.id) },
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
                    effectiveDaysSinceDuty = effectiveDays,
                    lastShortLeaveInfo = shortLeaveInfo,
                    upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                    onTogglePin = { viewModel.togglePinPersonnel(person) },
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
    val accent = preset?.primary ?: if (effectiveDark) CyanGlow else DirectoryLavenderTint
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
