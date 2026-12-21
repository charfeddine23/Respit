package com.example

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.PersonnelViewMode
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.DashboardPillSearchBar
import com.example.ui.components.DirectoryCalendarHeaderButton
import com.example.ui.components.PersonnelCard
import com.example.ui.components.PersonnelCategoryQuickRow
import com.example.ui.components.PersonnelCompactRowCard
import com.example.ui.components.PersonnelGridCard
import com.example.ui.components.PersonnelLuxuryGlassCard
import com.example.ui.components.PersonnelTimelineReadinessCard
import com.example.ui.components.PersonnelViewModeHeaderButton
import com.example.ui.components.PersonnelCardSkeletonList
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.components.stripLeadingEmojiPrefix
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.RedDanger
import com.example.util.AppStrings
import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Dp
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.ui.DashboardStats
import com.example.ui.theme.AppThemePreset
import com.example.util.AppLanguage
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun RecordsListPane(
    viewModel: PersonnelViewModel,
    recordsListState: LazyListState,
    scope: CoroutineScope,
    personnelList: List<Personnel>,
    allPersonnelList: List<Personnel>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>>,
    stats: DashboardStats,
    cloudSyncState: CloudSyncStatusSnapshot,
    recentSearches: List<String>,
    searchQuery: String,
    selectedRank: String,
    selectedStatus: String,
    currentSort: SortOption,
    personnelViewMode: PersonnelViewMode,
    dutyThreshold: Int,
    trashedCount: Int,
    isReadOnlyUser: Boolean,
    isDarkMode: Boolean,
    effectiveContainerDark: Boolean,
    activeThemePreset: AppThemePreset?,
    isDynamicAnimationsEnabled: Boolean,
    isRecordsSearchExpanded: Boolean,
    currentLang: AppLanguage,
    contentMaxWidth: Dp,
    horizontalPadding: Dp,
    topBarClearance: Dp,
    bottomListSpacer: Dp,
    onOpenFilterSort: () -> Unit,
    onOpenTrashBin: () -> Unit,
    onOpenDirectoryCalendar: () -> Unit,
    onSelectPersonDetail: (Long) -> Unit,
    onQuickAddLeave: (Long) -> Unit,
    onSwipeDeleted: (Personnel) -> Unit
) {
val activeFilterCount = (if (selectedStatus != "ALL") 1 else 0) +
    (if (selectedRank != "ALL") 1 else 0) +
    (if (currentSort != SortOption.RETURN_SOON) 1 else 0)
val chunkedPersonnel = remember(personnelList) { personnelList.chunked(2) }
var isRecordsMoreExpanded by rememberSaveable { mutableStateOf(false) }
val effectiveRecordsDark = effectiveContainerDark

Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
) {
    LazyColumn(
        state = recordsListState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = contentMaxWidth)
            .testTag("records_lazy_column"),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = topBarClearance + 10.dp,
            bottom = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PersonnelCategoryQuickRow(
                selectedStatus = selectedStatus,
                isMoreExpanded = isRecordsMoreExpanded,
                isDarkMode = isDarkMode,
                currentLang = currentLang,
                onSelectStatus = { statusKey ->
                    viewModel.selectedStatus.value = statusKey
                    if (statusKey == "ALL" || statusKey == "ON_DUTY" || statusKey == "AT_HOME") {
                        isRecordsMoreExpanded = false
                    }
                },
                onToggleMore = {
                    isRecordsMoreExpanded = !isRecordsMoreExpanded
                }
            )
        }

        if (isRecordsMoreExpanded ||
            (selectedStatus != "ALL" && selectedStatus != "ON_DUTY" && selectedStatus != "AT_HOME")
        ) {
            item {
                val eligibleAccent = if (isDarkMode) EligibleDeepRedDark else EligibleDeepRed
                val secondaryFilters = remember(stats, currentLang, eligibleAccent) {
                    listOf(
                        Triple("SCHEDULED_FUTURE", stripLeadingEmojiPrefix(AppStrings.get("filter_scheduled_future", currentLang)) to Icons.Default.Schedule, stats.scheduledUpcoming to PurpleAccent),
                        Triple("ELIGIBLE", stripLeadingEmojiPrefix(AppStrings.get("status_eligible", currentLang)) to Icons.Default.Star, stats.eligible to eligibleAccent),
                        Triple("RETURNING_TODAY", stripLeadingEmojiPrefix(AppStrings.get("status_returning_today", currentLang)) to Icons.Default.NotificationsActive, stats.returningToday to AmberWarning),
                        Triple("OVERDUE", stripLeadingEmojiPrefix(AppStrings.get("status_overdue", currentLang)) to Icons.Default.Warning, stats.overdue to RedDanger)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    secondaryFilters.forEach { (statusKey, labelAndIcon, countAndAccent) ->
                        val (labelText, iconVec) = labelAndIcon
                        val (countVal, chipAccent) = countAndAccent
                        val isChipSelected = selectedStatus == statusKey
                        Surface(
                            onClick = { viewModel.selectedStatus.value = statusKey },
                            shape = CircleShape,
                            color = if (isChipSelected) {
                                chipAccent.copy(alpha = if (effectiveRecordsDark) 0.24f else 0.14f)
                            } else if (effectiveRecordsDark) {
                                Color(0xFF172135)
                            } else {
                                Color.White
                            },
                            border = BorderStroke(
                                width = if (isChipSelected) 1.4.dp else 1.dp,
                                color = if (isChipSelected) chipAccent else if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFE7ECF5)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 42.dp)
                                .testTag("records_quick_filter_$statusKey")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = chipAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$labelText ($countVal)",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isChipSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (effectiveRecordsDark) Color.White else Color(0xFF1F2937),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onOpenFilterSort() },
                        shape = CircleShape,
                        color = if (effectiveRecordsDark) Color(0xFF172135) else Color.White,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (activeFilterCount > 0) Color(0xFF7467C9) else if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFE7ECF5)
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 42.dp)
                            .testTag("filter_sort_dialog_button_records_more")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = Color(0xFF7467C9),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (activeFilterCount > 0) {
                                    "${AppStrings.get("filter_sort_btn", currentLang)} ($activeFilterCount)"
                                } else {
                                    AppStrings.get("filter_sort_btn", currentLang)
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (effectiveRecordsDark) Color.White else Color(0xFF1F2937),
                                maxLines = 1
                            )
                        }
                    }

                    if (!isReadOnlyUser) {
                        Surface(
                            onClick = { onOpenTrashBin() },
                            shape = CircleShape,
                            color = if (effectiveRecordsDark) Color(0xFF172135) else Color.White,
                            border = BorderStroke(
                                width = 1.dp,
                                color = CoralRedAccent.copy(alpha = if (trashedCount > 0) 0.7f else 0.35f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 42.dp)
                                .testTag("records_trash_bin_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = AppStrings.get("trash_bin_title", currentLang),
                                    tint = CoralRedAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (trashedCount > 0) {
                                        "${AppStrings.get("trash_bin_title", currentLang)} ($trashedCount)"
                                    } else {
                                        AppStrings.get("trash_bin_title", currentLang)
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoralRedAccent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            if (isRecordsSearchExpanded || searchQuery.isNotBlank()) {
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
                    onOpenFilter = { onOpenFilterSort() },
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
                    activeFilterCount = activeFilterCount,
                    isDarkMode = isDarkMode,
                    currentLang = currentLang,
                    searchFieldTestTag = "search_field_records",
                    filterButtonTestTag = "filter_sort_dialog_button_records"
                )
            } else {
                val sectionTextPrimary = activeThemePreset?.textPrimary
                    ?: if (effectiveRecordsDark) Color.White else Color(0xFF111827)
                val lavenderAccent = if (effectiveRecordsDark) Color(0xFFA5B4FC) else Color(0xFF6F63C8)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = AppStrings.get("personnel_list_title", currentLang),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = sectionTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    color = lavenderAccent.copy(alpha = if (effectiveRecordsDark) 0.18f else 0.12f),
                                    shape = CircleShape
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${personnelList.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = lavenderAccent
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (selectedStatus != "ALL" ||
                                        selectedRank != "ALL" ||
                                        searchQuery.isNotBlank() ||
                                        currentSort != SortOption.RETURN_SOON
                                    ) {
                                        viewModel.searchQuery.value = ""
                                        viewModel.selectedStatus.value = "ALL"
                                        viewModel.selectedRank.value = "ALL"
                                        viewModel.sortOption.value = SortOption.RETURN_SOON
                                        isRecordsMoreExpanded = false
                                    } else {
                                        onOpenFilterSort()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("records_see_all_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = AppStrings.get("see_all_btn", currentLang),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = lavenderAccent,
                                maxLines = 1
                            )
                        }

                        PersonnelViewModeHeaderButton(
                            currentMode = personnelViewMode,
                            isDarkMode = isDarkMode,
                            currentLang = currentLang,
                            onClick = {
                                val modes = PersonnelViewMode.entries
                                val nextMode = modes[(modes.indexOf(personnelViewMode) + 1) % modes.size]
                                viewModel.setPersonnelViewMode(nextMode)
                            }
                        )

                        DirectoryCalendarHeaderButton(
                            isDarkMode = isDarkMode,
                            currentLang = currentLang,
                            onClick = { onOpenDirectoryCalendar() }
                        )
                    }
                }
            }
        }

        if (personnelList.isEmpty()) {
            item {
                if (shouldShowCloudShimmer(
                        isDataEmpty = allPersonnelList.isEmpty(),
                        cloudSyncState = cloudSyncState
                    )
                ) {
                    PersonnelCardSkeletonList(
                        count = 5,
                        isDark = effectiveRecordsDark,
                        cloudSyncState = cloudSyncState,
                        currentLang = currentLang,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        onRetry = { viewModel.triggerManualCloudSync() },
                        testTag = "records_shimmer_skeleton"
                    )
                } else {
                    val emptyAccent = if (effectiveRecordsDark) Color(0xFFA5B4FC) else Color(0xFF7467C9)
                    Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (effectiveRecordsDark) Color(0xFF151E30) else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFECEEF6)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(
                                    color = emptyAccent.copy(alpha = if (effectiveRecordsDark) 0.20f else 0.12f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = emptyAccent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = AppStrings.get("no_results", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = AppStrings.get("no_results_desc", currentLang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (activeFilterCount > 0 || searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                onClick = {
                                    viewModel.searchQuery.value = ""
                                    viewModel.selectedStatus.value = "ALL"
                                    viewModel.selectedRank.value = "ALL"
                                    viewModel.sortOption.value = SortOption.RETURN_SOON
                                },
                                shape = CircleShape,
                                color = emptyAccent,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("records_empty_reset_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("reset_filters", currentLang),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        } else if (personnelViewMode == PersonnelViewMode.GRID) {
            items(
                items = chunkedPersonnel,
                key = { pair -> "grid-${pair.joinToString("-") { it.id.toString() }}" },
                contentType = { "personnel_grid_row" }
            ) { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .animateItem(
                            placementSpec = if (isDynamicAnimationsEnabled) {
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 380f,
                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                )
                            } else null
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (person in rowItems) {
                        androidx.compose.runtime.key(person.id) {
                            PersonnelGridCard(
                                personnel = person,
                                dutyThresholdDays = dutyThreshold,
                                onOpenDetails = {
                                    onSelectPersonDetail(person.id)
                                },
                                onPrimaryAction = {
                                    if (!isReadOnlyUser && person.status == LeaveStatus.ON_DUTY) {
                                        onQuickAddLeave(person.id)
                                    } else {
                                        onSelectPersonDetail(person.id)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                isDarkMode = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled,
                                currentLang = currentLang,
                                effectiveDaysSinceDuty = dutyReferenceMap[person.id]?.daysSinceReference
                                    ?: person.daysSinceDutyReturn,
                                onTogglePin = {
                                    val willPin = !person.isPinned
                                    viewModel.togglePinPersonnel(person)
                                    if (willPin && recordsListState.firstVisibleItemIndex > 2) {
                                        scope.launch { recordsListState.animateScrollToItem(2) }
                                    }
                                },
                                onSwipeDelete = {
                                    viewModel.deletePersonnel(person)
                                    onSwipeDeleted(person)
                                },
                                isReadOnly = isReadOnlyUser
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(
                items = personnelList,
                key = { person -> "${personnelViewMode.code}-${person.id}" },
                contentType = { personnelViewMode.code }
            ) { person ->
                val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference
                    ?: person.daysSinceDutyReturn
                val shortLeaveInfo = lastShortLeaveMap[person.id]
                val itemModifier = Modifier.animateItem(
                    placementSpec = if (isDynamicAnimationsEnabled) {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 380f,
                            visibilityThreshold = IntOffset.VisibilityThreshold
                        )
                    } else null
                )
                val openDetail: () -> Unit = {
                    onSelectPersonDetail(person.id)
                }
                val primaryAction: () -> Unit = {
                    if (!isReadOnlyUser && person.status == LeaveStatus.ON_DUTY) {
                        onQuickAddLeave(person.id)
                    } else {
                        onSelectPersonDetail(person.id)
                    }
                }
                val togglePin: () -> Unit = {
                    val willPin = !person.isPinned
                    viewModel.togglePinPersonnel(person)
                    if (willPin && recordsListState.firstVisibleItemIndex > 2) {
                        scope.launch { recordsListState.animateScrollToItem(2) }
                    }
                }
                val swipeDelete: () -> Unit = {
                    viewModel.deletePersonnel(person)
                    onSwipeDeleted(person)
                }

                when (personnelViewMode) {
                    PersonnelViewMode.DETAILED_CARDS -> PersonnelCard(
                        personnel = person,
                        dutyThresholdDays = dutyThreshold,
                        onOpenDetails = openDetail,
                        modifier = itemModifier,
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        effectiveDaysSinceDuty = effectiveDays,
                        lastShortLeaveInfo = shortLeaveInfo,
                        upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                        onTogglePin = togglePin,
                        onSwipeDelete = swipeDelete,
                        isReadOnly = isReadOnlyUser
                    )
                    PersonnelViewMode.GLASS_EXECUTIVE -> PersonnelLuxuryGlassCard(
                        personnel = person,
                        dutyThresholdDays = dutyThreshold,
                        onOpenDetails = openDetail,
                        onPrimaryAction = primaryAction,
                        modifier = itemModifier,
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        effectiveDaysSinceDuty = effectiveDays,
                        lastShortLeaveInfo = shortLeaveInfo,
                        onTogglePin = togglePin,
                        onSwipeDelete = swipeDelete,
                        isReadOnly = isReadOnlyUser
                    )
                    PersonnelViewMode.COMPACT_LIST -> PersonnelCompactRowCard(
                        personnel = person,
                        dutyThresholdDays = dutyThreshold,
                        onOpenDetails = openDetail,
                        onPrimaryAction = primaryAction,
                        modifier = itemModifier,
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        effectiveDaysSinceDuty = effectiveDays,
                        onTogglePin = togglePin,
                        onSwipeDelete = swipeDelete,
                        isReadOnly = isReadOnlyUser
                    )
                    PersonnelViewMode.TIMELINE_ROSTER -> PersonnelTimelineReadinessCard(
                        personnel = person,
                        dutyThresholdDays = dutyThreshold,
                        onOpenDetails = openDetail,
                        onPrimaryAction = primaryAction,
                        modifier = itemModifier,
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        effectiveDaysSinceDuty = effectiveDays,
                        lastShortLeaveInfo = shortLeaveInfo,
                        onTogglePin = togglePin,
                        onSwipeDelete = swipeDelete,
                        isReadOnly = isReadOnlyUser
                    )
                    PersonnelViewMode.GRID -> Unit
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(bottomListSpacer))
        }
    }
}
}
