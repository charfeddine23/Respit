package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.PermanenceDayEvaluation
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.ui.PersonnelViewModel
import com.example.ui.components.PermanenceSkeletonContent
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppStrings
import java.util.Calendar

@Composable
fun PermanenceScreen(
    viewModel: PersonnelViewModel,
    onBack: () -> Unit,
    isReadOnly: Boolean = false,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsStateWithLifecycle()
    val animationsEnabled = LocalAnimationsEnabled.current
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode

    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val selectedYearMonth by viewModel.selectedPermanenceYearMonth.collectAsStateWithLifecycle()
    val storedSummary by viewModel.permanenceMonthSummary.collectAsStateWithLifecycle()
    val vmTodayMillis by viewModel.todayMillis.collectAsStateWithLifecycle()
    val allPersonnel by viewModel.allPersonnel.collectAsStateWithLifecycle()
    val allLeaves by viewModel.allLeaves.collectAsStateWithLifecycle()
    val allPermanenceAssignments by viewModel.allPermanenceAssignments.collectAsStateWithLifecycle()
    val customOrderIds by viewModel.permanenceCustomOrderIds.collectAsStateWithLifecycle()
    val isPermanenceRefreshing by viewModel.isPermanenceRefreshing.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()

    val todayStart = remember(vmTodayMillis) { Personnel.toStartOfDay(vmTodayMillis) }
    val currentActiveYearMonth = remember(todayStart) {
        PermanenceScheduler.defaultActiveYearMonth(todayStart)
    }

    val summary = remember(
        storedSummary,
        isReadOnly,
        selectedYearMonth,
        allPersonnel,
        allLeaves,
        allPermanenceAssignments,
        customOrderIds,
        todayStart
    ) {
        if (isReadOnly && !PermanenceScheduler.isBeforeStartMonth(selectedYearMonth) &&
            storedSummary.eligiblePersonnelCount > 0 && storedSummary.totalAssignedDays == 0
        ) {
            val chained = PermanenceScheduler.generateScheduleWithHistory(
                yearMonth = selectedYearMonth,
                allPersonnel = allPersonnel,
                allLeaves = allLeaves,
                existingMonthAssignments = emptyList(),
                historicalAssignments = allPermanenceAssignments,
                preserveLocked = true,
                customOrderIds = customOrderIds
            )
            PermanenceScheduler.evaluateMonth(
                yearMonth = selectedYearMonth,
                monthAssignments = chained.targetMonthAssignments,
                allPersonnel = allPersonnel,
                allLeaves = allLeaves,
                historicalAssignments = chained.historyUpToTargetMonth,
                todayMillis = todayStart,
                customOrderIds = customOrderIds
            )
        } else {
            storedSummary
        }
    }

    val isArchivedMonth = summary.isArchivedMonth
    val isEditingLocked = isReadOnly || summary.isReadOnlyMonth
    val isViewingFutureMonth = remember(selectedYearMonth, currentActiveYearMonth) {
        PermanenceScheduler.compareYearMonths(selectedYearMonth, currentActiveYearMonth) > 0
    }
    val canPrevMonth = true

    // Automatically generate & persist smart schedule when viewing an unpopulated month from Dec 2026 onward as Administrator
    LaunchedEffect(isReadOnly, selectedYearMonth, storedSummary.eligiblePersonnelCount, storedSummary.totalAssignedDays) {
        if (!isReadOnly && !PermanenceScheduler.isBeforeStartMonth(selectedYearMonth) &&
            storedSummary.eligiblePersonnelCount > 0 && storedSummary.totalAssignedDays == 0
        ) {
            viewModel.ensurePermanenceMonthGenerated(selectedYearMonth)
        }
    }

    var activeTab by remember { mutableStateOf(PermanenceSubTab.CALENDAR) }
    var showArchivePage by remember { mutableStateOf(false) }
    var selectedArchiveYearMonth by remember { mutableStateOf("") }
    var selectedDayForEdit by remember { mutableStateOf<PermanenceDayEvaluation?>(null) }
    var showSwapDialog by remember { mutableStateOf(false) }
    var showOrderDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = showArchivePage) {
        showArchivePage = false
    }

    val monthTitle = remember(summary.year, summary.monthZeroBased, currentLang) {
        formatPermanenceMonthTitle(summary.year, summary.monthZeroBased, currentLang)
    }

    val activeCalendarDays = remember(summary.dayEvaluations, todayStart) {
        summary.dayEvaluations.filter { !isPermanenceDayArchived(it, todayStart) }
    }

    val weekRows = remember(activeCalendarDays) {
        buildWeekRows(activeCalendarDays)
    }

    val archiveMonthEntries = remember(
        showArchivePage,
        currentActiveYearMonth,
        selectedYearMonth,
        summary,
        allPermanenceAssignments,
        allPersonnel,
        allLeaves,
        customOrderIds,
        todayStart,
        currentLang
    ) {
        if (!showArchivePage) {
            emptyList()
        } else {
            val months = PermanenceScheduler.monthsBetweenInclusive(
                PermanenceScheduler.PERMANENCE_START_YEAR_MONTH,
                currentActiveYearMonth
            ).reversed()
            months.map { ym ->
                val monthEval = if (ym == selectedYearMonth) {
                    summary
                } else {
                    val monthAssignments = allPermanenceAssignments.filter { it.yearMonth == ym }
                    PermanenceScheduler.evaluateMonth(
                        yearMonth = ym,
                        monthAssignments = monthAssignments,
                        allPersonnel = allPersonnel,
                        allLeaves = allLeaves,
                        historicalAssignments = allPermanenceAssignments,
                        todayMillis = todayStart,
                        customOrderIds = customOrderIds
                    )
                }
                val archivedDays = monthEval.dayEvaluations.filter {
                    isPermanenceDayArchived(it, todayStart)
                }
                val completedWeekends = archivedDays
                    .filter { it.isWeekendDay }
                    .mapNotNull { it.weekendGroupId.takeIf { id -> id.isNotBlank() } }
                    .distinct()
                    .size
                PermanenceArchiveMonthEntry(
                    yearMonth = ym,
                    monthTitle = formatPermanenceMonthTitle(
                        monthEval.year,
                        monthEval.monthZeroBased,
                        currentLang
                    ),
                    archivedDays = archivedDays,
                    weekRows = buildWeekRows(archivedDays),
                    completedWeekendsCount = completedWeekends
                )
            }
        }
    }

    val todayDayOfMonth = remember(summary.year, summary.monthZeroBased, todayStart) {
        val now = Calendar.getInstance().apply { timeInMillis = todayStart }
        if (now.get(Calendar.YEAR) == summary.year && now.get(Calendar.MONTH) == summary.monthZeroBased) {
            now.get(Calendar.DAY_OF_MONTH)
        } else {
            -1
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("permanence_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 600.dp
        val maxContentWidth = if (isWide) 980.dp else 680.dp
        val horizPad = if (isWide) 24.dp else 16.dp

        if (showArchivePage) {
            PermanenceArchiveView(
                entries = archiveMonthEntries,
                selectedYearMonth = selectedArchiveYearMonth,
                onSelectYearMonth = { selectedArchiveYearMonth = it },
                onBack = { showArchivePage = false },
                currentLang = currentLang,
                effectiveDark = effectiveDark,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                animationsEnabled = animationsEnabled,
                maxContentWidth = maxContentWidth,
                horizPad = horizPad,
                topBarClearance = topBarClearance,
                bottomDockClearance = bottomDockClearance
            )
        } else {
            val renderScheduleList: @Composable (Modifier) -> Unit = { listModifier ->
                LazyColumn(
                    modifier = listModifier.testTag("permanence_lazy_column"),
                    contentPadding = PaddingValues(
                        start = horizPad,
                        end = horizPad,
                        top = topBarClearance + 10.dp,
                        bottom = maxOf(bottomDockClearance + 24.dp, 112.dp)
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
            // 1. Month Selector Card
            item {
                PermanenceHeaderCard(
                    currentLang = currentLang,
                    effectiveDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    textPrimary = textPrimary,
                    monthTitle = monthTitle,
                    canPrevMonth = canPrevMonth,
                    isArchiveEntryMode = !isViewingFutureMonth,
                    isArchivedMonth = isArchivedMonth,
                    onPrevMonth = {
                        if (isViewingFutureMonth) {
                            viewModel.shiftPermanenceMonth(-1)
                        } else {
                            selectedArchiveYearMonth = currentActiveYearMonth
                            showArchivePage = true
                        }
                    },
                    onNextMonth = { viewModel.shiftPermanenceMonth(1) },
                    onJumpCurrentMonth = { viewModel.resetPermanenceToCurrentMonth() }
                )
            }

            // 2. Empty/shimmer state if no جندي / عريف / عريف أول exist
            if (summary.eligiblePersonnelCount == 0) {
                item {
                    if (shouldShowCloudShimmer(isDataEmpty = true, cloudSyncState = cloudSyncState)) {
                        PermanenceSkeletonContent(
                            isDark = effectiveDark,
                            cloudSyncState = cloudSyncState,
                            currentLang = currentLang,
                            animationsEnabled = animationsEnabled,
                            onRetry = { viewModel.triggerManualCloudSync() }
                        )
                    } else {
                        PermanenceEmptyCard(
                            currentLang = currentLang,
                            effectiveDark = effectiveDark,
                            primaryAccent = primaryAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }
                }
            } else {
                // 3. Action Strip: Duty Order + Swap Two Shifts (Smart schedule updates automatically)
                item {
                    val lockedConflictDays = summary.dayEvaluations.count {
                        it.hasLeaveConflict && it.assignment?.isLocked == true
                    }
                    val allConflictsLocked = summary.conflicts.isNotEmpty() &&
                        lockedConflictDays >= summary.conflicts.size
                    PermanenceActionBar(
                        currentLang = currentLang,
                        effectiveDark = effectiveDark,
                        primaryAccent = primaryAccent,
                        textPrimary = textPrimary,
                        isReadOnly = isEditingLocked,
                        isArchivedMonth = isArchivedMonth,
                        canSwap = !isEditingLocked && summary.dayEvaluations.count {
                            !it.isWeekendDay &&
                                it.assignedPersonnel != null &&
                                it.assignment?.isLocked != true &&
                                !isPermanenceDayArchived(it, todayStart)
                        } >= 2,
                        onOpenOrder = { if (!isEditingLocked) showOrderDialog = true },
                        onOpenSwap = { if (!isEditingLocked) showSwapDialog = true }
                    )
                }

                // 4. Conflict Warning Banner (if saved schedule collides with newly scheduled leave)
                if (summary.conflicts.isNotEmpty()) {
                    val lockedConflictDays = summary.dayEvaluations.count {
                        it.hasLeaveConflict && (it.assignment?.isLocked == true || isPermanenceDayArchived(it, todayStart))
                    }
                    val allConflictsLocked = lockedConflictDays >= summary.conflicts.size
                    item {
                        PermanenceConflictBanner(
                            conflictCount = summary.conflicts.size,
                            hasLockedConflicts = lockedConflictDays > 0,
                            allConflictsLocked = allConflictsLocked,
                            currentLang = currentLang,
                            effectiveDark = effectiveDark,
                            textPrimary = textPrimary,
                            isReadOnly = isEditingLocked,
                            animationsEnabled = animationsEnabled,
                            onFix = {
                                if (!isEditingLocked && !allConflictsLocked) {
                                    viewModel.regeneratePermanenceMonth(preserveLocked = true) { ok ->
                                        if (ok) {
                                            Toast.makeText(
                                                context,
                                                AppStrings.get("permanence_generated_toast", currentLang),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                // 5. Compact Single-Row 3-KPI Strip (Eligible Roster, Fairness, Min Rest)
                item {
                    PermanenceKpiStrip(
                        summary = summary,
                        currentLang = currentLang,
                        effectiveDark = effectiveDark,
                        primaryAccent = primaryAccent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                }

                // 6. Segmented View Switcher: Calendar / List / Roster & Fairness
                item {
                    PermanenceViewModeTabs(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it },
                        currentLang = currentLang,
                        effectiveDark = effectiveDark,
                        primaryAccent = primaryAccent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                }

                if (activeTab != PermanenceSubTab.ROSTER) {
                    item {
                        PermanenceLegendStrip(
                            currentLang = currentLang,
                            effectiveDark = effectiveDark,
                            primaryAccent = primaryAccent,
                            textSecondary = textSecondary
                        )
                    }
                }

                // 7. Active Sub-View Content
                when (activeTab) {
                    PermanenceSubTab.CALENDAR -> {
                        items(weekRows, key = { "week_${summary.yearMonth}_${it.weekIndex}" }) { week ->
                            PermanenceWeekBlockCard(
                                week = week,
                                todayDayOfMonth = todayDayOfMonth,
                                currentLang = currentLang,
                                effectiveDark = effectiveDark,
                                primaryAccent = primaryAccent,
                                secondaryAccent = secondaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                animationsEnabled = animationsEnabled,
                                onDayClick = { dayEval -> if (!isEditingLocked) selectedDayForEdit = dayEval }
                            )
                        }
                    }

                    PermanenceSubTab.LIST -> {
                        items(
                            items = summary.dayEvaluations,
                            key = { "day_${summary.yearMonth}_${it.dayOfMonth}" }
                        ) { dayEval ->
                            val isRowArchived = isPermanenceDayArchived(dayEval, todayStart)
                            val isRowReadOnly = isEditingLocked || isRowArchived
                            PermanenceDailyRowCard(
                                dayEval = dayEval,
                                isToday = dayEval.dayOfMonth == todayDayOfMonth,
                                isArchived = isRowArchived,
                                currentLang = currentLang,
                                effectiveDark = effectiveDark,
                                primaryAccent = primaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                isReadOnly = isRowReadOnly,
                                animationsEnabled = animationsEnabled,
                                onClick = { if (!isRowReadOnly) selectedDayForEdit = dayEval },
                                onToggleLock = { if (!isRowReadOnly) viewModel.togglePermanenceLock(dayEval.dayOfMonth) }
                            )
                        }
                    }

                    PermanenceSubTab.ROSTER -> {
                        items(
                            items = summary.rosterStats,
                            key = { "roster_${it.personnel.id}" }
                        ) { stat ->
                            PermanenceRosterFairnessCard(
                                stat = stat,
                                currentLang = currentLang,
                                effectiveDark = effectiveDark,
                                primaryAccent = primaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                animationsEnabled = animationsEnabled,
                                conflictCount = summary.conflicts.count { it.personnel.id == stat.personnel.id }
                            )
                        }
                    }
                }
            }
            }
            }
            if (!isEditingLocked) {
                @OptIn(ExperimentalMaterial3Api::class)
                val pullRefreshState = rememberPullToRefreshState()
                @OptIn(ExperimentalMaterial3Api::class)
                PullToRefreshBox(
                    isRefreshing = isPermanenceRefreshing,
                    onRefresh = {
                        viewModel.pullToRefreshPermanenceByOrder { ok ->
                            if (ok) {
                                Toast.makeText(
                                    context,
                                    AppStrings.get("permanence_pull_refresh_toast", currentLang),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    state = pullRefreshState,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullRefreshState,
                            isRefreshing = isPermanenceRefreshing,
                            color = primaryAccent,
                            containerColor = if (effectiveDark) Color(0xFF162432) else Color.White,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topBarClearance + 4.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = maxContentWidth)
                        .testTag("permanence_pull_refresh")
                ) {
                    renderScheduleList(Modifier.fillMaxSize())
                }
            } else {
                renderScheduleList(
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = maxContentWidth)
                )
            }
        }
    }

    // Day / Weekend Reassignment & Lock Dialog
    selectedDayForEdit?.let { dayEval ->
        val freshDayEval = summary.dayEvaluations.firstOrNull { it.dayOfMonth == dayEval.dayOfMonth } ?: dayEval
        PermanenceDayEditDialog(
            dayEval = freshDayEval,
            summary = summary,
            todayStart = todayStart,
            allPersonnel = allPersonnel,
            allLeaves = allLeaves,
            currentLang = currentLang,
            effectiveDark = effectiveDark,
            primaryAccent = primaryAccent,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onAssignPersonnel = { newId ->
                viewModel.assignPermanenceDayOrWeekend(freshDayEval.dayOfMonth, newId, lockAfterAssign = true)
                selectedDayForEdit = null
            },
            onToggleLock = {
                viewModel.togglePermanenceLock(freshDayEval.dayOfMonth)
            },
            onDismiss = { selectedDayForEdit = null }
        )
    }

    // Swap Two Weekdays Dialog (strictly weekdays Sun-Wed ONLY, never weekends, never archived)
    if (showSwapDialog) {
        PermanenceSwapWeekdaysDialog(
            summary = summary,
            todayStart = todayStart,
            currentLang = currentLang,
            effectiveDark = effectiveDark,
            primaryAccent = primaryAccent,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onConfirmSwap = { dayA, dayB ->
                viewModel.swapPermanenceWeekdays(dayA, dayB) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    if (ok) showSwapDialog = false
                }
            },
            onDismiss = { showSwapDialog = false }
        )
    }

    // Custom Rotation Order Dialog (applied across BOTH regular weekdays & weekends)
    if (showOrderDialog && !isEditingLocked) {
        PermanenceOrderDialog(
            eligiblePersonnel = allPersonnel.filter { PermanenceScheduler.isEligibleForPermanence(it) },
            currentOrderIds = customOrderIds,
            allLeaves = allLeaves,
            currentLang = currentLang,
            effectiveDark = effectiveDark,
            primaryAccent = primaryAccent,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onSaveOrder = { orderedIds ->
                viewModel.updatePermanenceCustomOrder(
                    orderedIds = orderedIds,
                    regenerateCurrentMonth = true,
                    preserveLocked = true
                ) { ok ->
                    if (ok) {
                        Toast.makeText(
                            context,
                            AppStrings.get("permanence_order_saved_toast", currentLang),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                showOrderDialog = false
            },
            onDismiss = { showOrderDialog = false }
        )
    }
}
