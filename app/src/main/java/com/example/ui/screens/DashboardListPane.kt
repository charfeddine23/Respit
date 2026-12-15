package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppNavPage
import com.example.ui.components.DashboardPillSearchBar
import com.example.ui.components.GoogleAccountAvatar
import com.example.ui.components.stripLeadingEmojiPrefix
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// Editorial Palette matching the attached reference mockup verbatim
private val MockupCanvasLight = Color(0xFFF5F6FA)
private val MockupCanvasDark = Color(0xFF0F1117)
private val MockupCardLight = Color(0xFFFFFFFF)
private val MockupCardDark = Color(0xFF1A1D26)
private val MockupBorderLight = Color(0xFFECEEF5)
private val MockupBorderDark = Color(0xFF282D3A)
private val MockupInkDark = Color(0xFF17181E)
private val MockupMutedSlate = Color(0xFF8E92A4)
private val MockupCharcoalPill = Color(0xFF1D1E23)
private val MockupLavenderPill = Color(0xFF8A7CFF)
private val MockupMintFill = Color(0xFF96F29B)
private val MockupMintBar = Color(0xFF8EE994)
private val MockupCreamPillBg = Color(0xFFFCE9C5)
private val MockupCreamPillText = Color(0xFFB77213)
private val MockupCoralBg = Color(0xFFFFE4E8)
private val MockupCoralText = Color(0xFFC81E3A)
private val MockupSkyBg = Color(0xFFE3F2FD)
private val MockupSkyText = Color(0xFF0277BD)
private val MockupSoftLavenderBg = Color(0xFFEDE9FE)
private val MockupSoftLavenderText = Color(0xFF6D5DF5)

private data class HomeFilterChipSpec(
    val statusKey: String,
    val labelKey: String
)

private val homeFilterChips = listOf(
    HomeFilterChipSpec("ALL", "home_pill_all"),
    HomeFilterChipSpec("ELIGIBLE", "home_pill_eligible"),
    HomeFilterChipSpec("ON_DUTY", "home_pill_on_duty"),
    HomeFilterChipSpec("AT_HOME", "home_pill_on_leave"),
    HomeFilterChipSpec("SCHEDULED_FUTURE", "home_pill_scheduled"),
    HomeFilterChipSpec("OVERDUE", "home_pill_urgent")
)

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
    val canvasColor = activeThemePreset?.backgroundMid ?: if (effectiveDark) MockupCanvasDark else MockupCanvasLight
    val cardSurface = activeThemePreset?.surfacePrimary ?: if (effectiveDark) MockupCardDark else MockupCardLight
    val cardBorder = activeThemePreset?.borderAccent?.copy(alpha = 0.25f)
        ?: if (effectiveDark) MockupBorderDark else MockupBorderLight
    val inkPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else MockupInkDark
    val inkSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF9CA3B5) else MockupMutedSlate
    val activeDarkPill = if (effectiveDark) Color.White else MockupCharcoalPill
    val activeDarkPillText = if (effectiveDark) MockupInkDark else Color.White

    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var isSortMenuOpen by remember { mutableStateOf(false) }
    var isQuickMenuOpen by remember { mutableStateOf(false) }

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
    val dateLocale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }
    val formattedTodayShort = remember(dateLocale, effectiveHeaderTimeMillis) {
        SimpleDateFormat("EEE, MMM d", dateLocale).format(Date(effectiveHeaderTimeMillis))
    }

    val todayStart = remember(todayMillis) { Personnel.toStartOfDay(todayMillis) }
    val todayPermanenceAssignment = remember(allPermanenceAssignments, todayStart) {
        allPermanenceAssignments.firstOrNull {
            Personnel.toStartOfDay(it.dateMillis) == todayStart
        }
    }
    val todayPermanencePerson = remember(todayPermanenceAssignment, allPersonnelList) {
        todayPermanenceAssignment?.let { row ->
            allPersonnelList.firstOrNull { it.id == row.personnelId }
        }
    }

    val leavesCountByPerson = remember(allPersonnelList, allLeavesList) {
        allPersonnelList.associate { person ->
            person.id to Personnel.findLeavesForPersonnel(person, allLeavesList).size
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .statusBarsPadding()
            .testTag("dashboard_lazy_column"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Minimalist Flush Header matching Phone 1 ("My tasks" + circular Search & Bell buttons)
        item {
            val cleanUser = greetingUserName.trim().ifEmpty {
                AppStrings.get(
                    if (isReadOnlyUser) "role_user_badge" else "greeting_admin_label",
                    currentLang
                )
            }
            val hasCloudBadge = cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = AppStrings.get("page_home_title", currentLang),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 25.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_header_title")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenAccountProfile() }
                            .testTag("home_account_avatar_btn")
                    ) {
                        Text(
                            text = "$formattedTodayShort • $cleanUser",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("dashboard_user_name_text")
                        )

                        if (hasCloudBadge) {
                            val syncTint = when (cloudSyncState.phase) {
                                CloudSyncPhase.SYNCED -> EmeraldSuccess
                                CloudSyncPhase.SYNCING -> MockupLavenderPill
                                CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                                CloudSyncPhase.ERROR -> RedDanger
                                CloudSyncPhase.IDLE,
                                CloudSyncPhase.LOCAL_ONLY_GUEST -> inkSecondary
                            }
                            val syncIcon = when (cloudSyncState.phase) {
                                CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                                CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                                CloudSyncPhase.OFFLINE_PENDING,
                                CloudSyncPhase.ERROR,
                                CloudSyncPhase.IDLE,
                                CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                            }
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = AppStrings.get("cloud_sync_title", currentLang),
                                tint = syncTint,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable {
                                        viewModel.triggerManualCloudSync()
                                        Toast.makeText(
                                            context,
                                            AppStrings.get("cloud_sync_syncing", currentLang),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .testTag("dashboard_cloud_sync_pill")
                            )
                        }
                    }
                }

                // 2 Crisp Circular Buttons matching Phone 1's top-right Search & Notifications icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val searchActive = isSearchExpanded || searchQuery.isNotBlank()
                    HomeCircleIconButton(
                        onClick = { isSearchExpanded = !isSearchExpanded },
                        fillColor = if (searchActive) activeDarkPill else cardSurface,
                        borderColor = if (searchActive) activeDarkPill else cardBorder,
                        testTag = "home_search_toggle_btn"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = AppStrings.get("search_label", currentLang),
                            tint = if (searchActive) activeDarkPillText else inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    HomeCircleIconButton(
                        onClick = onOpenNotifications,
                        fillColor = cardSurface,
                        borderColor = cardBorder,
                        testTag = "header_notifications_button"
                    ) {
                        if (notificationsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = RedDanger,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (notificationsCount > 99) "99+" else "$notificationsCount",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = AppStrings.get("header_notifications_desc", currentLang),
                                    tint = inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = AppStrings.get("header_notifications_desc", currentLang),
                                tint = inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Expandable Inline Search Bar (cleanly hidden until Search button is tapped or query active)
        item {
            AnimatedVisibility(
                visible = isSearchExpanded || searchQuery.isNotBlank(),
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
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
                    filterButtonTestTag = "filter_sort_search_dialog_button"
                )
            }
        }

        // 2. Horizontal Category Pills Row matching Phone 1 ("All task", "To do", "In progress", "Done")
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("home_status_pills_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                homeFilterChips.forEach { chip ->
                    val isSelected = selectedStatus == chip.statusKey
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.selectedStatus.value = chip.statusKey }
                            .testTag("home_filter_pill_${chip.statusKey}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) activeDarkPill else cardSurface,
                            border = if (isSelected) null else BorderStroke(1.dp, cardBorder),
                            shadowElevation = if (isSelected) 2.dp else 0.dp
                        ) {
                            Text(
                                text = AppStrings.get(chip.labelKey, currentLang),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) activeDarkPillText else inkSecondary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Minimalist Utility Strip matching Phone 1: [Filters]  ...  [+ Actions]  [Sort by ▾]
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenFilterDialog)
                        .padding(horizontal = 4.dp)
                        .testTag("filter_sort_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterAlt,
                        contentDescription = AppStrings.get("home_filters_label", currentLang),
                        tint = inkPrimary.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = AppStrings.get("home_filters_label", currentLang),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = inkPrimary.copy(alpha = 0.85f)
                    )
                    if (activeDashboardFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MockupLavenderPill)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "$activeDashboardFilterCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Subtle Quick Menu (+ Actions) so Admin Add Leave / Add Person & Scheduled Leaves / Analytics stay 1-tap clean
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isQuickMenuOpen = true }
                                .padding(horizontal = 8.dp)
                                .testTag("home_quick_actions_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = AppStrings.get("home_quick_create_desc", currentLang),
                                tint = MockupLavenderPill,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = AppStrings.get("home_quick_create_desc", currentLang),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MockupLavenderPill
                            )
                        }

                        DropdownMenu(
                            expanded = isQuickMenuOpen,
                            onDismissRequest = { isQuickMenuOpen = false }
                        ) {
                            if (!isReadOnlyUser) {
                                DropdownMenuItem(
                                    text = { Text(AppStrings.get("add_leave_dialog_title", currentLang)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.EventAvailable, contentDescription = null)
                                    },
                                    onClick = {
                                        isQuickMenuOpen = false
                                        onOpenAddLeave()
                                    },
                                    modifier = Modifier.testTag("action_btn_add_leave")
                                )
                                DropdownMenuItem(
                                    text = { Text(AppStrings.get("add_person_btn", currentLang)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                                    },
                                    onClick = {
                                        isQuickMenuOpen = false
                                        onOpenAddPersonnel()
                                    },
                                    modifier = Modifier.testTag("action_btn_add_personnel")
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text("${stripLeadingEmojiPrefix(AppStrings.get("filter_scheduled_future", currentLang))} ($scheduledLeavesCount)")
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Schedule, contentDescription = null)
                                },
                                onClick = {
                                    isQuickMenuOpen = false
                                    onOpenScheduledLeaves()
                                },
                                modifier = Modifier.testTag("action_btn_scheduled_leaves")
                            )
                            DropdownMenuItem(
                                text = { Text(AppStrings.get("dashboard_analytics_label", currentLang)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Analytics, contentDescription = null)
                                },
                                onClick = {
                                    isQuickMenuOpen = false
                                    onNavigatePage(AppNavPage.ANALYTICS)
                                },
                                modifier = Modifier.testTag("dashboard_analytics_button")
                            )
                            DropdownMenuItem(
                                text = { Text(AppStrings.get("view_all", currentLang)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Group, contentDescription = null)
                                },
                                onClick = {
                                    isQuickMenuOpen = false
                                    onNavigatePage(AppNavPage.RECORDS)
                                },
                                modifier = Modifier.testTag("dashboard_view_all_button")
                            )
                        }
                    }

                    // Sort By dropdown matching Phone 1 right edge ("Sort by ▾")
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isSortMenuOpen = true }
                                .padding(horizontal = 6.dp)
                                .testTag("home_sort_by_button")
                        ) {
                            Text(
                                text = AppStrings.get("home_sort_by_label", currentLang),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = inkPrimary.copy(alpha = 0.85f)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = inkPrimary.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = isSortMenuOpen,
                            onDismissRequest = { isSortMenuOpen = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                val selected = option == currentSort
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.getTitle(currentLang),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MockupLavenderPill,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        viewModel.sortOption.value = option
                                        isSortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Compact "Now" Mint Green Featured Card matching Phone 2's iconic Mint Green #96F29B card
        item {
            HomeNowPermanenceCard(
                assignment = todayPermanenceAssignment,
                assignedPerson = todayPermanencePerson,
                formattedDate = formattedTodayShort,
                currentLang = currentLang,
                isDarkMode = effectiveDark,
                inkSecondary = inkSecondary,
                dividerColor = cardBorder,
                onClick = { onNavigatePage(AppNavPage.PERMANENCE) }
            )
        }

        // 5. Stacked Pure-White 22.dp Editorial Cards matching Phone 1 ("My tasks")
        if (personnelList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, RoundedCornerShape(22.dp), clip = false, ambientColor = Color(0x0D101828))
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardSurface)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(24.dp)
                        .testTag("dashboard_eligible_empty_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = inkSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = AppStrings.get("no_results", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary
                        )
                        Text(
                            text = AppStrings.get("no_results_desc", currentLang),
                            style = MaterialTheme.typography.bodySmall,
                            color = inkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = personnelList,
                key = { it.id },
                contentType = { "home_editorial_card" }
            ) { person ->
                val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
                val leavesCount = leavesCountByPerson[person.id] ?: 0
                HomeEditorialPersonnelCard(
                    personnel = person,
                    dutyThresholdDays = dutyThreshold,
                    effectiveDaysSinceDuty = effectiveDays,
                    leavesCount = leavesCount,
                    upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                    currentLang = currentLang,
                    dateLocale = dateLocale,
                    todayMillis = todayMillis,
                    isDarkMode = effectiveDark,
                    cardSurface = cardSurface,
                    cardBorder = cardBorder,
                    inkPrimary = inkPrimary,
                    inkSecondary = inkSecondary,
                    animationsEnabled = isDynamicAnimationsEnabled,
                    isReadOnly = isReadOnlyUser,
                    onClick = { onSelectPersonDetail(person.id) },
                    onTogglePin = { viewModel.togglePinPersonnel(person) },
                    onDelete = {
                        viewModel.deletePersonnel(person)
                        onSwipeDeleted(person)
                    },
                    modifier = Modifier.animateItem(
                        placementSpec = if (isDynamicAnimationsEnabled) {
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 380f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        } else null
                    )
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(bottomSpacerHeight))
        }
    }
}

@Composable
private fun HomeCircleIconButton(
    onClick: () -> Unit,
    fillColor: Color,
    borderColor: Color,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = fillColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 2.dp,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                content()
            }
        }
    }
}

@Composable
private fun HomeNowPermanenceCard(
    assignment: PermanenceAssignment?,
    assignedPerson: Personnel?,
    formattedDate: String,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    inkSecondary: Color,
    dividerColor: Color,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    val mintBg = if (isDarkMode) Color(0xFF214A2B) else MockupMintFill
    val mintBorder = if (isDarkMode) Color(0xFF4ADE80).copy(alpha = 0.40f) else Color(0xFF83E589).copy(alpha = 0.55f)
    val mintTitleColor = if (isDarkMode) Color.White else MockupInkDark
    val mintSubColor = if (isDarkMode) Color(0xFFB7EFC2) else Color(0xFF2D4A30)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Hairline "Now" divider matching Middle Phone ("My schedule")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isDarkMode) Color(0xFF1D222D) else Color.White)
                    .border(1.dp, dividerColor, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = AppStrings.get("home_now_badge", currentLang),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = inkSecondary
                )
            }
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = dividerColor
            )
        }

        Surface(
            onClick = onClick,
            shape = cardShape,
            color = mintBg,
            border = BorderStroke(1.dp, mintBorder),
            shadowElevation = if (isDarkMode) 2.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_today_duty_now_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = mintSubColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${AppStrings.get("home_today_duty_label", currentLang)} • $formattedDate",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = mintSubColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val personTitle = assignedPerson?.getLocalizedName(currentLang)
                        ?: AppStrings.get("permanence_title", currentLang)
                    val personSub = if (assignedPerson != null) {
                        formatRank(assignedPerson.rank, currentLang)
                    } else {
                        AppStrings.get("permanence_subtitle", currentLang)
                    }

                    Text(
                        text = personTitle,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = mintTitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (assignment?.isWeekendDay == true) {
                            "$personSub • ${AppStrings.get("permanence_legend_weekend", currentLang)}"
                        } else {
                            personSub
                        },
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = mintSubColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val initials = assignedPerson?.getLocalizedName(currentLang)
                        ?.trim()
                        ?.firstOrNull()
                        ?.uppercaseChar()
                        ?.toString()
                        ?: "P"
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MockupInkDark
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = mintTitleColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeEditorialPersonnelCard(
    personnel: Personnel,
    dutyThresholdDays: Int,
    effectiveDaysSinceDuty: Long,
    leavesCount: Int,
    upcomingScheduledLeaves: List<LeaveRecord>,
    currentLang: AppLanguage,
    dateLocale: Locale,
    todayMillis: Long,
    isDarkMode: Boolean,
    cardSurface: Color,
    cardBorder: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    animationsEnabled: Boolean,
    isReadOnly: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays
    val nextScheduled = upcomingScheduledLeaves.firstOrNull()

    val (pillBg, pillTextColor, badgeKey) = when {
        status == LeaveStatus.OVERDUE -> Triple(
            if (isDarkMode) Color(0xFF471B24) else MockupCoralBg,
            if (isDarkMode) Color(0xFFFCA5A5) else MockupCoralText,
            "badge_overdue"
        )
        status == LeaveStatus.RETURNING_TODAY -> Triple(
            if (isDarkMode) Color(0xFF433015) else MockupCreamPillBg,
            if (isDarkMode) Color(0xFFFCD34D) else MockupCreamPillText,
            "badge_returning_today"
        )
        status == LeaveStatus.AT_HOME -> Triple(
            if (isDarkMode) Color(0xFF17334B) else MockupSkyBg,
            if (isDarkMode) Color(0xFF7DD3FC) else MockupSkyText,
            "badge_at_home"
        )
        status == LeaveStatus.ON_DUTY && isEligible -> Triple(
            MockupLavenderPill,
            Color.White,
            "badge_eligible"
        )
        status == LeaveStatus.ON_DUTY -> Triple(
            if (isDarkMode) Color(0xFF433015) else MockupCreamPillBg,
            if (isDarkMode) Color(0xFFFCD34D) else MockupCreamPillText,
            "badge_on_duty"
        )
        else -> Triple(
            if (isDarkMode) Color(0xFF2D274B) else MockupSoftLavenderBg,
            if (isDarkMode) Color(0xFFC4B5FD) else MockupSoftLavenderText,
            "badge_upcoming"
        )
    }

    val localizedRank = formatRank(personnel.rank, currentLang)
    val localizedWilaya = formatWilaya(personnel.wilaya, currentLang, includeCode = false)
    val subtitle = if (localizedWilaya.isNotBlank()) {
        "$localizedRank • $localizedWilaya"
    } else {
        "$localizedRank • ${personnel.registrationNumber}"
    }

    val displayDateMillis = when {
        status == LeaveStatus.AT_HOME || status == LeaveStatus.RETURNING_TODAY || status == LeaveStatus.OVERDUE ->
            personnel.returnDateMillis.takeIf { it > 0L } ?: todayMillis
        nextScheduled != null && nextScheduled.startDateMillis > 0L ->
            nextScheduled.startDateMillis
        personnel.returnDateMillis > 0L ->
            personnel.returnDateMillis
        else -> todayMillis
    }
    val formattedDate = remember(displayDateMillis, dateLocale) {
        SimpleDateFormat("MMM d, yyyy", dateLocale).format(Date(displayDateMillis))
    }

    val targetProgress = when {
        status == LeaveStatus.RETURNING_TODAY || status == LeaveStatus.OVERDUE -> 1f
        status == LeaveStatus.AT_HOME -> {
            val total = personnel.totalLeaveDays.coerceAtLeast(1L).toFloat()
            val elapsed = personnel.daysElapsedInLeave.coerceAtLeast(0L).toFloat()
            (elapsed / total).coerceIn(0.08f, 1f)
        }
        else -> {
            val threshold = dutyThresholdDays.coerceAtLeast(1).toFloat()
            (effectiveDaysSinceDuty.coerceAtLeast(0L).toFloat() / threshold).coerceIn(0f, 1f)
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (animationsEnabled) 450 else 0),
        label = "homeCardProgress"
    )

    val daysCounterLabel = when {
        status == LeaveStatus.AT_HOME -> "${personnel.daysRemainingToReturn.coerceAtLeast(0L)}d"
        else -> "$effectiveDaysSinceDuty / ${dutyThresholdDays}d"
    }

    var isActionSheetOpen by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDarkMode) 2.dp else 2.dp,
                shape = cardShape,
                clip = false,
                ambientColor = Color(0x0F101828),
                spotColor = Color(0x12101828)
            )
            .clip(cardShape)
            .background(cardSurface)
            .border(1.dp, cardBorder, cardShape)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isReadOnly) {
                        onTogglePin()
                    } else {
                        isActionSheetOpen = true
                    }
                }
            )
            .testTag("personnel_item_${personnel.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Pastel Status Pill + Optional Pin & Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = AppStrings.get(badgeKey, currentLang),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillTextColor,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (personnel.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier
                                .size(14.dp)
                                .rotate(30f)
                                .testTag("pinned_badge_${personnel.id}")
                        )
                    }
                    Text(
                        text = daysCounterLabel,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = inkSecondary,
                        modifier = Modifier.testTag("personnel_days_counter_${personnel.id}")
                    )
                }
            }

            // Title & Subtitle
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = personnel.getLocalizedName(currentLang),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 16.5.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Metadata Row: Calendar + Date on Start | Records Icon + Count on End
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = inkSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = formattedDate,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = inkSecondary,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.EventNote,
                        contentDescription = null,
                        tint = inkSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$leavesCount ${AppStrings.get("home_leaves_count_unit", currentLang)}",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = inkSecondary,
                        maxLines = 1
                    )
                }
            }

            // Signature Left-Phone Progress Pill Bar: Solid Mint Green + 45-degree Diagonal-Hatched Remaining Track
            EditorialHatchedProgressBar(
                progress = animatedProgress,
                isDarkMode = isDarkMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp)
                    .padding(top = 2.dp)
            )
        }

        DropdownMenu(
            expanded = isActionSheetOpen,
            onDismissRequest = { isActionSheetOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text(AppStrings.get("pin_toggle_action", currentLang).ifBlank { "Pin / Unpin" }) },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                onClick = {
                    isActionSheetOpen = false
                    onTogglePin()
                }
            )
            if (!isReadOnly) {
                DropdownMenuItem(
                    text = { Text(AppStrings.get("delete", currentLang), color = RedDanger) },
                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = RedDanger) },
                    onClick = {
                        isActionSheetOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun EditorialHatchedProgressBar(
    progress: Float,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val clamped = progress.coerceIn(0f, 1f)
    val fillMint = if (isDarkMode) Color(0xFF4ADE80) else MockupMintBar
    val trackBg = if (isDarkMode) Color(0xFF212633) else Color.White
    val hatchStroke = if (isDarkMode) Color(0xFF3E4556) else Color(0xFFC5CAD8)
    val outlineColor = if (isDarkMode) Color(0xFF4B5366) else Color(0xFF9EA5B7)

    Canvas(modifier = modifier) {
        val cornerPx = size.height / 2f
        val capsulePath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            )
        }

        clipPath(capsulePath) {
            // 1. Track base background
            drawRect(color = trackBg)

            // 2. 45-degree diagonal hatched lines across remaining area
            val stepPx = 5.5.dp.toPx()
            val strokePx = 1.15.dp.toPx()
            var startX = -size.height
            while (startX < size.width + size.height) {
                drawLine(
                    color = hatchStroke,
                    start = Offset(startX, size.height),
                    end = Offset(startX + size.height, 0f),
                    strokeWidth = strokePx
                )
                startX += stepPx
            }

            // 3. Solid Mint Green progress fill
            val fillWidth = (size.width * clamped).coerceIn(0f, size.width)
            if (fillWidth > 0.5f) {
                val leftX = if (isRtl) size.width - fillWidth else 0f
                val rightX = if (isRtl) size.width else fillWidth
                clipRect(left = leftX, top = 0f, right = rightX, bottom = size.height) {
                    drawRect(
                        color = fillMint,
                        topLeft = Offset(leftX, 0f),
                        size = Size(fillWidth, size.height)
                    )
                }
                if (fillWidth < size.width - 1f) {
                    val dividerX = if (isRtl) leftX else rightX
                    drawLine(
                        color = outlineColor,
                        start = Offset(dividerX, 0f),
                        end = Offset(dividerX, size.height),
                        strokeWidth = 1.1.dp.toPx()
                    )
                }
            }
        }

        // Crisp outer pill outline
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
            size = Size(
                (size.width - 1.dp.toPx()).coerceAtLeast(0f),
                (size.height - 1.dp.toPx()).coerceAtLeast(0f)
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 1.1.dp.toPx())
        )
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
