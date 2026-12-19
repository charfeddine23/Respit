package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PermanenceDayEvaluation
import com.example.data.PermanenceMonthSummary
import com.example.data.PermanenceRankCategory
import com.example.data.PermanenceRosterAvailability
import com.example.data.PermanenceRosterMemberStat
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.PersonnelViewModel
import com.example.ui.components.PermanenceSkeletonContent
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class PermanenceSubTab {
    CALENDAR,
    LIST,
    ROSTER
}

private data class PermanenceWeekRow(
    val weekIndex: Int,
    val weekdaysByDow: Map<Int, PermanenceDayEvaluation>, // SUNDAY..WEDNESDAY
    val weekendDays: List<PermanenceDayEvaluation>       // THURSDAY..SATURDAY
)

private data class PermanenceArchiveMonthEntry(
    val yearMonth: String,
    val monthTitle: String,
    val archivedDays: List<PermanenceDayEvaluation>,
    val weekRows: List<PermanenceWeekRow>,
    val completedWeekendsCount: Int
)

private fun isPermanenceDayArchived(
    dayEval: PermanenceDayEvaluation,
    todayStart: Long
): Boolean = PermanenceScheduler.isArchivedDay(
    dateMillis = dayEval.dateMillis,
    isWeekendDay = dayEval.isWeekendDay,
    todayMillis = todayStart
)

private fun formatPermanenceMonthTitle(
    year: Int,
    monthZeroBased: Int,
    lang: AppLanguage
): String {
    val locale = when (lang) {
        AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
        AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
        AppLanguage.ENGLISH -> Locale.ENGLISH
    }
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", locale).format(cal.time)
        .replaceFirstChar { it.uppercase() }
}

private fun calmSoftRedAccent(isDark: Boolean): Color =
    if (isDark) Color(0xFFD2707D) else Color(0xFFB94D5C)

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
    val currentLang by viewModel.currentLanguage.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsState()
    val animationsEnabled = LocalAnimationsEnabled.current
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode

    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    val selectedYearMonth by viewModel.selectedPermanenceYearMonth.collectAsState()
    val storedSummary by viewModel.permanenceMonthSummary.collectAsState()
    val vmTodayMillis by viewModel.todayMillis.collectAsState()
    val allPersonnel by viewModel.allPersonnel.collectAsState()
    val allLeaves by viewModel.allLeaves.collectAsState()
    val allPermanenceAssignments by viewModel.allPermanenceAssignments.collectAsState()
    val customOrderIds by viewModel.permanenceCustomOrderIds.collectAsState()
    val isPermanenceRefreshing by viewModel.isPermanenceRefreshing.collectAsState()
    val cloudSyncState by viewModel.cloudSyncState.collectAsState()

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

private fun buildWeekRows(days: List<PermanenceDayEvaluation>): List<PermanenceWeekRow> {
    if (days.isEmpty()) return emptyList()
    val rows = mutableListOf<PermanenceWeekRow>()
    var weekIdx = 1
    var curWeekdays = mutableMapOf<Int, PermanenceDayEvaluation>()
    var curWeekends = mutableListOf<PermanenceDayEvaluation>()

    days.forEach { d ->
        // Start a new week row when Sunday arrives and the current row already has entries
        if (d.dayOfWeek == Calendar.SUNDAY && (curWeekdays.isNotEmpty() || curWeekends.isNotEmpty())) {
            rows += PermanenceWeekRow(weekIdx++, curWeekdays.toMap(), curWeekends.toList())
            curWeekdays = mutableMapOf()
            curWeekends = mutableListOf()
        }
        if (d.isWeekendDay) {
            curWeekends += d
        } else {
            curWeekdays[d.dayOfWeek] = d
        }
    }

    if (curWeekdays.isNotEmpty() || curWeekends.isNotEmpty()) {
        rows += PermanenceWeekRow(weekIdx, curWeekdays.toMap(), curWeekends.toList())
    }
    return rows
}

@Composable
private fun PermanenceHeaderCard(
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
private fun PermanenceActionBar(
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
private fun PermanenceConflictBanner(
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
private fun PermanenceKpiStrip(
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
private fun PermanenceViewModeTabs(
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
private fun PermanenceLegendStrip(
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

@Composable
private fun PermanenceArchiveView(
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

@Composable
private fun PermanenceWeekBlockCard(
    week: PermanenceWeekRow,
    todayDayOfMonth: Int,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean = true,
    isInteractive: Boolean = true,
    tagPrefix: String = "permanence",
    onDayClick: (PermanenceDayEvaluation) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val weekdayColumns = listOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Weekdays Grid Row: Sun | Mon | Tue | Wed
            if (week.weekdaysByDow.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekdayColumns.forEach { dow ->
                        val cell = week.weekdaysByDow[dow]
                        if (cell != null) {
                            PermanenceWeekdayMiniCell(
                                dayEval = cell,
                                isToday = cell.dayOfMonth == todayDayOfMonth,
                                currentLang = currentLang,
                                effectiveDark = effectiveDark,
                                primaryAccent = primaryAccent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                animationsEnabled = animationsEnabled,
                                isInteractive = isInteractive,
                                tagPrefix = tagPrefix,
                                onClick = { if (isInteractive) onDayClick(cell) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (effectiveDark) Color(0x221E293B) else Color(0x18CBD5E1)
                                    )
                            )
                        }
                    }
                }
            }

            // Unified Weekend Span Card (Thursday + Friday + Saturday — SAME person!)
            if (week.weekendDays.isNotEmpty()) {
                val rep = week.weekendDays.first()
                val isWeekendToday = week.weekendDays.any { it.dayOfMonth == todayDayOfMonth }
                val person = rep.assignedPersonnel
                val anyConflict = week.weekendDays.any { it.hasLeaveConflict }
                val conflictingLeave = week.weekendDays.firstNotNullOfOrNull { it.conflictingLeave }
                val anyLocked = week.weekendDays.any { it.assignment?.isLocked == true }
                val calmRed = calmSoftRedAccent(effectiveDark)
                val weekendAccent = if (anyConflict) calmRed else AmberWarning
                val weekendShape = RoundedCornerShape(16.dp)
                val dayNumbersLabel = week.weekendDays.joinToString(" • ") {
                    "${shortWeekdayLabel(it.dayOfWeek, currentLang)} ${it.dayOfMonth}"
                }
                val weekendTag = if (tagPrefix == "permanence") {
                    "permanence_weekend_card_${rep.dayOfMonth}"
                } else {
                    "${tagPrefix}_weekend_${rep.dayOfMonth}"
                }

                Surface(
                    shape = weekendShape,
                    color = if (anyConflict) {
                        calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.035f)
                    } else {
                        AmberWarning.copy(alpha = if (effectiveDark) 0.14f else 0.09f)
                    },
                    border = BorderStroke(
                        if (anyConflict) 1.25.dp else 1.1.dp,
                        if (anyConflict) calmRed.copy(alpha = 0.78f)
                        else AmberWarning.copy(alpha = 0.42f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(weekendShape)
                        .then(if (isInteractive) Modifier.clickable { onDayClick(rep) } else Modifier)
                        .testTag(weekendTag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(weekendAccent.copy(alpha = if (anyConflict) 0.12f else 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (anyConflict) Icons.Default.Warning else Icons.Default.Shield,
                                contentDescription = if (anyConflict) {
                                    AppStrings.get("permanence_conflict_day_badge", currentLang)
                                } else null,
                                tint = weekendAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("permanence_weekend_badge", currentLang),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = weekendAccent
                                )
                                if (isWeekendToday) {
                                    Surface(
                                        shape = CircleShape,
                                        color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.24f else 0.16f)
                                    ) {
                                        Text(
                                            text = AppStrings.get("permanence_today_badge", currentLang),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldSuccess,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (anyConflict) {
                                    Surface(
                                        shape = CircleShape,
                                        color = calmRed.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                                        border = BorderStroke(0.9.dp, calmRed.copy(alpha = 0.55f)),
                                        modifier = Modifier.testTag("permanence_conflict_weekend_badge_${rep.dayOfMonth}")
                                    ) {
                                        Text(
                                            text = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = calmRed,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "($dayNumbersLabel)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary
                                )
                            }

                            Text(
                                text = person?.getLocalizedName(currentLang)
                                    ?: AppStrings.get("permanence_unassigned", currentLang),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (person == null) calmRed else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (person != null) {
                                Text(
                                    text = formatRank(person.rank, currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (anyConflict && conflictingLeave != null) {
                                Text(
                                    text = "${formatLeaveType(conflictingLeave.leaveType, currentLang)} • ${AppStrings.get("permanence_conflict_leave_detail", currentLang)} (${conflictingLeave.formattedStartDate} → ${conflictingLeave.formattedReturnDate})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = calmRed,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (anyLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_locked_label", currentLang),
                                    tint = weekendAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            rep.restGapFromPreviousShiftDays?.let { gap ->
                                Text(
                                    text = "${AppStrings.get("permanence_rest_gap_label", currentLang)} $gap${AppStrings.get("permanence_days_unit", currentLang)}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (gap <= 1) calmRed else EmeraldSuccess
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermanenceWeekdayMiniCell(
    dayEval: PermanenceDayEvaluation,
    isToday: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean = true,
    isInteractive: Boolean = true,
    tagPrefix: String = "permanence",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val person = dayEval.assignedPersonnel
    val hasConflict = dayEval.hasLeaveConflict
    val isLocked = dayEval.assignment?.isLocked == true
    val calmRed = calmSoftRedAccent(effectiveDark)
    val cellShape = RoundedCornerShape(14.dp)
    val borderColor = when {
        hasConflict -> calmRed.copy(alpha = 0.80f)
        isToday -> primaryAccent
        isLocked -> primaryAccent.copy(alpha = 0.6f)
        else -> if (effectiveDark) Color(0xFF283B4D) else Color(0xFFD5E4E3)
    }
    val borderWidth = when {
        hasConflict -> 1.25.dp
        isToday -> 1.5.dp
        else -> 1.dp
    }
    val cellBg = when {
        hasConflict -> calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.03f)
        isToday -> primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f)
        else -> if (effectiveDark) Color(0x8813202B) else Color(0xDDF8FCFC)
    }
    val dayCellTag = if (tagPrefix == "permanence") {
        "permanence_day_cell_${dayEval.dayOfMonth}"
    } else {
        "${tagPrefix}_day_${dayEval.dayOfMonth}"
    }

    Surface(
        shape = cellShape,
        color = cellBg,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 90.dp)
            .clip(cellShape)
            .then(if (isInteractive) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(dayCellTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                hasConflict -> calmRed.copy(alpha = if (effectiveDark) 0.16f else 0.10f)
                                isToday -> primaryAccent
                                else -> primaryAccent.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                            }
                        )
                        .then(
                            if (hasConflict) {
                                Modifier.border(0.9.dp, calmRed.copy(alpha = 0.55f), CircleShape)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${dayEval.dayOfMonth}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            hasConflict -> calmRed
                            isToday -> Color.White
                            else -> primaryAccent
                        },
                        maxLines = 1
                    )
                }
                Text(
                    text = shortWeekdayLabel(dayEval.dayOfWeek, currentLang),
                    fontSize = 9.5.sp,
                    fontWeight = if (isToday || hasConflict) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (hasConflict) calmRed else primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = person?.getLocalizedName(currentLang) ?: "-",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (hasConflict) calmRed else primaryAccent,
                        modifier = Modifier.size(10.dp)
                    )
                }
                if (hasConflict) {
                    Surface(
                        shape = CircleShape,
                        color = calmRed.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                        border = BorderStroke(0.85.dp, calmRed.copy(alpha = 0.52f)),
                        modifier = Modifier.testTag("permanence_conflict_badge_day_${dayEval.dayOfMonth}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                tint = calmRed,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = dayEval.conflictingLeave?.let {
                                    formatLeaveType(it.leaveType, currentLang)
                                } ?: AppStrings.get("permanence_conflict_day_badge", currentLang),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = calmRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = person?.let { compactRankBadge(it.rank, currentLang) } ?: "",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PermanenceDailyRowCard(
    dayEval: PermanenceDayEvaluation,
    isToday: Boolean,
    isArchived: Boolean = false,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isReadOnly: Boolean = false,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    onToggleLock: () -> Unit
) {
    val person = dayEval.assignedPersonnel
    val isLocked = dayEval.assignment?.isLocked == true
    val calmRed = calmSoftRedAccent(effectiveDark)
    val accent = when {
        dayEval.hasLeaveConflict -> calmRed
        dayEval.isWeekendDay -> AmberWarning
        else -> primaryAccent
    }
    val dayFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEEE dd MMM", locale)
    }

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = if (dayEval.hasLeaveConflict || isToday) 4.dp else 2.dp,
                borderAlpha = if (dayEval.hasLeaveConflict || isToday) 0.95f else 0.85f,
                isDark = effectiveDark,
                cornerRadius = 18.dp
            )
            .then(
                when {
                    dayEval.hasLeaveConflict -> Modifier.border(
                        1.25.dp,
                        calmRed.copy(alpha = 0.80f),
                        shape
                    )
                    isToday -> Modifier.border(1.4.dp, primaryAccent.copy(alpha = 0.72f), shape)
                    else -> Modifier
                }
            )
            .then(if (!isReadOnly) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("permanence_list_row_${dayEval.dayOfMonth}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        when {
                            dayEval.hasLeaveConflict -> calmRed.copy(alpha = if (effectiveDark) 0.15f else 0.09f)
                            isToday -> primaryAccent
                            else -> accent.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                        }
                    )
                    .then(
                        if (dayEval.hasLeaveConflict) {
                            Modifier.border(1.dp, calmRed.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${dayEval.dayOfMonth}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isToday && !dayEval.hasLeaveConflict) Color.White else accent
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
                    Text(
                        text = dayFmt.format(Date(dayEval.dateMillis)),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                    if (isToday) {
                        Surface(
                            shape = CircleShape,
                            color = primaryAccent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = AppStrings.get("permanence_today_badge", currentLang),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (dayEval.isWeekendDay) {
                                AppStrings.get("permanence_weekend_badge", currentLang)
                            } else {
                                AppStrings.get("permanence_weekday_badge", currentLang)
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = person?.getLocalizedName(currentLang)
                        ?: AppStrings.get("permanence_unassigned", currentLang),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (person == null) calmRed else textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (person != null) {
                        Text(
                            text = formatRank(person.rank, currentLang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary
                        )
                    }
                    dayEval.restGapFromPreviousShiftDays?.let { gap ->
                        Text(
                            text = "• ${AppStrings.get("permanence_rest_gap_label", currentLang)}: $gap ${AppStrings.get("permanence_days_unit", currentLang)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (gap <= 1) calmRed else EmeraldSuccess
                        )
                    }
                }

                if (dayEval.hasLeaveConflict) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = calmRed.copy(alpha = if (effectiveDark) 0.12f else 0.07f),
                        border = BorderStroke(1.dp, calmRed.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .testTag("permanence_conflict_row_badge_${dayEval.dayOfMonth}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                tint = calmRed,
                                modifier = Modifier.size(13.dp)
                            )
                            val leaveSuffix = dayEval.conflictingLeave?.let {
                                " • ${formatLeaveType(it.leaveType, currentLang)} (${it.formattedStartDate} → ${it.formattedReturnDate})"
                            } ?: ""
                            Text(
                                text = "${AppStrings.get("permanence_conflict_day_badge", currentLang)}$leaveSuffix",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = calmRed,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    dayEval.assignedMemberUpcomingDeparture?.let { upcoming ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = calmRed.copy(alpha = if (effectiveDark) 0.08f else 0.04f),
                            border = BorderStroke(1.dp, calmRed.copy(alpha = 0.48f)),
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = AppStrings.get("permanence_programmed_home_badge", currentLang),
                                    tint = calmRed,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${AppStrings.get("permanence_programmed_home_badge", currentLang)}: ${upcoming.formattedStartDate} → ${upcoming.formattedReturnDate}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (dayEval.assignment != null) {
                if (!isReadOnly) {
                    IconButton(
                        onClick = onToggleLock,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = AppStrings.get(
                                if (isLocked) "permanence_unlock_toggle" else "permanence_lock_toggle",
                                currentLang
                            ),
                            tint = if (isLocked) accent else textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else if (isArchived || isLocked) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = AppStrings.get(
                                if (isArchived) "permanence_archived_chip" else "permanence_locked_label",
                                currentLang
                            ),
                            tint = (if (isArchived) AmberWarning else accent).copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermanenceRosterFairnessCard(
    stat: PermanenceRosterMemberStat,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean,
    conflictCount: Int = 0
) {
    val hasConflict = conflictCount > 0
    val isProgrammedHome = stat.isProgrammedToGoHome
    val hasSoftRedFrame = hasConflict || isProgrammedHome
    val calmRed = calmSoftRedAccent(effectiveDark)
    val statusColor = when (stat.availability) {
        PermanenceRosterAvailability.AVAILABLE_ALL_MONTH -> EmeraldSuccess
        PermanenceRosterAvailability.PARTIAL_LEAVE -> AmberWarning
        PermanenceRosterAvailability.ON_LEAVE_FULL_MONTH -> calmRed
    }
    val statusText = when (stat.availability) {
        PermanenceRosterAvailability.AVAILABLE_ALL_MONTH ->
            AppStrings.get("permanence_present_badge", currentLang)
        PermanenceRosterAvailability.PARTIAL_LEAVE -> {
            val ret = stat.activeLeaveReturnMillis?.let { com.example.util.DateFormats.formatIsoDate(it) } ?: ""
            if (ret.isNotBlank()) {
                "${AppStrings.get("permanence_leave_until", currentLang)} $ret • ${AppStrings.get("permanence_partial_leave_badge", currentLang)}"
            } else {
                AppStrings.get("permanence_partial_leave_badge", currentLang)
            }
        }
        PermanenceRosterAvailability.ON_LEAVE_FULL_MONTH ->
            AppStrings.get("permanence_full_leave_badge", currentLang)
    }

    val target = stat.fairTargetDays.coerceAtLeast(1.0)
    val rawProgress = (stat.totalDaysCount / target).toFloat().coerceIn(0f, 1.25f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(if (animationsEnabled) 450 else 0),
        label = "permanenceFairnessBar"
    )

    val rankColor = when (stat.rankCategory) {
        PermanenceRankCategory.MASTER_CORPORAL -> PurpleAccent
        PermanenceRankCategory.CORPORAL -> RoyalBlueAccent
        PermanenceRankCategory.SOLDIER -> primaryAccent
    }

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = shape,
                elevation = if (hasSoftRedFrame) 4.dp else 3.dp,
                isDark = effectiveDark,
                cornerRadius = 20.dp
            )
            .then(
                if (hasSoftRedFrame) {
                    Modifier.border(
                        1.25.dp,
                        calmRed.copy(alpha = if (hasConflict) 0.80f else 0.58f),
                        shape
                    )
                } else Modifier
            )
            .testTag("permanence_roster_card_${stat.personnel.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.personnel.getLocalizedName(currentLang),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatRank(stat.personnel.rank, currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = rankColor
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = primaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.11f),
                    border = if (hasSoftRedFrame) {
                        BorderStroke(1.dp, calmRed.copy(alpha = 0.50f))
                    } else null
                ) {
                    Text(
                        text = "${stat.totalDaysCount} ${AppStrings.get("permanence_days_unit", currentLang)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (hasConflict) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = calmRed.copy(alpha = if (effectiveDark) 0.11f else 0.06f),
                    border = BorderStroke(1.dp, calmRed.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("permanence_roster_conflict_badge_${stat.personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                            tint = calmRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${AppStrings.get("permanence_conflict_day_badge", currentLang)} ($conflictCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = calmRed
                        )
                    }
                }
            }

            if (isProgrammedHome && stat.upcomingDepartureStartMillis != null) {
                val depStartTxt = com.example.util.DateFormats.formatIsoDate(stat.upcomingDepartureStartMillis)
                val depRetTxt = stat.upcomingDepartureReturnMillis?.let {
                    com.example.util.DateFormats.formatIsoDate(it)
                } ?: ""
                val leaveLabel = stat.upcomingDepartureLeaveType?.let {
                    formatLeaveType(it, currentLang)
                } ?: ""
                val dateSpan = if (depRetTxt.isNotBlank()) "$depStartTxt → $depRetTxt" else depStartTxt
                val detailText = buildString {
                    append(AppStrings.get("permanence_programmed_home_badge", currentLang))
                    if (leaveLabel.isNotBlank()) {
                        append(" • ")
                        append(leaveLabel)
                    }
                    append(" ($dateSpan)")
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = calmRed.copy(alpha = if (effectiveDark) 0.09f else 0.045f),
                    border = BorderStroke(1.dp, calmRed.copy(alpha = 0.52f)),
                    modifier = Modifier.testTag("permanence_roster_home_departure_${stat.personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = AppStrings.get("permanence_programmed_home_badge", currentLang),
                            tint = calmRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = detailText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Availability status pill (explicitly proving programmed leave personnel are retained!)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (stat.availability == PermanenceRosterAvailability.AVAILABLE_ALL_MONTH) {
                            Icons.Default.CheckCircle
                        } else Icons.Default.Schedule,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            // Fairness Progress Bar + Breakdown
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = if (abs(stat.totalDaysCount - stat.fairTargetDays) <= 1.1) EmeraldSuccess else AmberWarning,
                trackColor = textSecondary.copy(alpha = 0.16f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${AppStrings.get("permanence_weekday_badge", currentLang)}: ${stat.weekdayCount} • ${AppStrings.get("permanence_weekends_unit", currentLang)}: ${stat.weekendBlocksCount}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    modifier = Modifier.weight(1f)
                )
                val targetFormatted = String.format(Locale.US, "%.1f", stat.fairTargetDays)
                val restTxt = stat.minRestGapDays?.let {
                    " • ${AppStrings.get("permanence_rest_gap_label", currentLang)}: $it${AppStrings.get("permanence_days_unit", currentLang)}"
                } ?: ""
                Text(
                    text = "${AppStrings.get("permanence_fair_target_label", currentLang)} $targetFormatted$restTxt",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryAccent,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PermanenceEmptyCard(
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 24.dp
            )
            .testTag("permanence_empty_card")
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
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(primaryAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = AppStrings.get("permanence_empty_title", currentLang),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = AppStrings.get("permanence_empty_desc", currentLang),
                fontSize = 13.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PermanenceDayEditDialog(
    dayEval: PermanenceDayEvaluation,
    summary: PermanenceMonthSummary,
    todayStart: Long,
    allPersonnel: List<Personnel>,
    allLeaves: List<com.example.data.LeaveRecord>,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onAssignPersonnel: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEEE dd MMMM yyyy", locale)
    }
    val isLocked = dayEval.assignment?.isLocked == true

    // Determine target date millis to check leave & close-shift proximity
    val groupDayEvals = remember(dayEval, summary.dayEvaluations) {
        if (dayEval.isWeekendDay && dayEval.weekendGroupId.isNotBlank()) {
            summary.dayEvaluations.filter { it.weekendGroupId == dayEval.weekendGroupId }
        } else listOf(dayEval)
    }
    val isDayArchived = isPermanenceDayArchived(dayEval, todayStart) ||
        groupDayEvals.any { isPermanenceDayArchived(it, todayStart) }
    val isGroupLocked = isLocked || groupDayEvals.any { it.assignment?.isLocked == true }
    val isEditForbidden = isGroupLocked || isDayArchived

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .widthIn(max = 460.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("permanence_day_sheet_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = dateFmt.format(Date(dayEval.dateMillis)),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryAccent
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    if (dayEval.hasLeaveConflict) {
                        val calmRed = calmSoftRedAccent(effectiveDark)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = calmRed.copy(alpha = if (effectiveDark) 0.10f else 0.05f),
                            border = BorderStroke(1.25.dp, calmRed.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_conflict_alert")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = AppStrings.get("permanence_conflict_day_badge", currentLang),
                                    tint = calmRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${dayEval.assignedPersonnel?.getLocalizedName(currentLang) ?: ""} • ${AppStrings.get("permanence_conflict_day_badge", currentLang)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = calmRed
                                    )
                                    dayEval.conflictingLeave?.let { leave ->
                                        Text(
                                            text = "${formatLeaveType(leave.leaveType, currentLang)} • ${leave.formattedStartDate} → ${leave.formattedReturnDate}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (dayEval.isWeekendDay) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("permanence_weekend_unit_note", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary
                                )
                                Text(
                                    text = AppStrings.get("permanence_weekend_strict_order_note", currentLang),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AmberWarning
                                )
                            }
                        }
                    }

                    if (dayEval.assignment != null && !isDayArchived) {
                        OutlinedButton(
                            onClick = onToggleLock,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_day_lock_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isGroupLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get(
                                    if (isGroupLocked) "permanence_unlock_toggle" else "permanence_lock_toggle",
                                    currentLang
                                ),
                                color = textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isDayArchived) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_archived_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_archived_chip", currentLang),
                                    tint = AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("permanence_archived_readonly", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    } else if (isGroupLocked) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permanence_day_edit_locked_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = AppStrings.get("permanence_locked_label", currentLang),
                                    tint = primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = AppStrings.get("permanence_day_locked_notice", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_pick_replacement", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summary.rosterStats.forEach { stat ->
                            val pid = stat.personnel.id
                            val personObj = allPersonnel.firstOrNull { it.id == pid } ?: stat.personnel
                            val onLeaveDuringUnit = groupDayEvals.any { d ->
                                PermanenceScheduler.isOnLeaveOnDay(personObj, d.dateMillis, allLeaves)
                            }
                            val closeToAnotherShift = summary.dayEvaluations.any { other ->
                                other.assignedPersonnel?.id == pid &&
                                    groupDayEvals.none { it.dayOfMonth == other.dayOfMonth } &&
                                    groupDayEvals.minOf { abs(it.dayOfMonth - other.dayOfMonth) } <= 2
                            }
                            val isSelectedNow = dayEval.assignedPersonnel?.id == pid
                            val rowEnabled = !isEditForbidden && !onLeaveDuringUnit

                            val calmRed = calmSoftRedAccent(effectiveDark)

                            Surface(
                                onClick = { if (rowEnabled) onAssignPersonnel(pid) },
                                enabled = rowEnabled,
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isSelectedNow -> primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.13f)
                                    onLeaveDuringUnit -> calmRed.copy(alpha = if (effectiveDark) 0.06f else 0.03f)
                                    isEditForbidden -> (if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)).copy(alpha = 0.55f)
                                    else -> if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)
                                },
                                border = BorderStroke(
                                    if (onLeaveDuringUnit) 1.15.dp else 1.dp,
                                    when {
                                        isSelectedNow -> primaryAccent
                                        onLeaveDuringUnit -> calmRed.copy(alpha = 0.50f)
                                        closeToAnotherShift -> AmberWarning.copy(alpha = 0.55f)
                                        else -> textSecondary.copy(alpha = 0.22f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("permanence_replacement_item_${pid}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stat.personnel.getLocalizedName(currentLang),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (onLeaveDuringUnit) textSecondary else textPrimary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = formatRank(stat.personnel.rank, currentLang),
                                                fontSize = 11.sp,
                                                color = primaryAccent
                                            )
                                            if (onLeaveDuringUnit) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_on_leave_short", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = calmRed
                                                )
                                            } else if (closeToAnotherShift) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_close_proximity_warn", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AmberWarning
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "${stat.totalDaysCount} ${AppStrings.get("permanence_days_unit", currentLang)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelectedNow) primaryAccent else textSecondary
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

@Composable
private fun PermanenceSwapWeekdaysDialog(
    summary: PermanenceMonthSummary,
    todayStart: Long,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onConfirmSwap: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Strictly unlocked, non-archived regular weekdays (Sun-Wed) ONLY — NEVER weekends, locked, or archived days!
    val swappableDays = remember(summary.dayEvaluations, todayStart) {
        summary.dayEvaluations.filter {
            !it.isWeekendDay &&
                it.assignedPersonnel != null &&
                it.assignment?.isLocked != true &&
                !isPermanenceDayArchived(it, todayStart)
        }
    }
    var dayA by remember(swappableDays) { mutableIntStateOf(swappableDays.firstOrNull()?.dayOfMonth ?: -1) }
    var dayB by remember(swappableDays) {
        val firstPid = swappableDays.firstOrNull()?.assignedPersonnel?.id
        mutableIntStateOf(
            swappableDays.firstOrNull { it.assignedPersonnel?.id != firstPid }?.dayOfMonth
                ?: swappableDays.getOrNull(1)?.dayOfMonth
                ?: -1
        )
    }
    var pickingForSlot by remember { mutableIntStateOf(0) } // 0 = Slot A, 1 = Slot B

    val dayFmt = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
        SimpleDateFormat("EEE dd", locale)
    }

    val evalA = swappableDays.firstOrNull { it.dayOfMonth == dayA }
    val evalB = swappableDays.firstOrNull { it.dayOfMonth == dayB }
    val canConfirm = evalA != null && evalB != null &&
        dayA != dayB &&
        evalA.assignedPersonnel?.id != evalB.assignedPersonnel?.id

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .widthIn(max = 460.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
                    .testTag("permanence_swap_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AppStrings.get("permanence_swap_dialog_title", currentLang),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_swap_dialog_desc", currentLang),
                        fontSize = 12.sp,
                        color = textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwapSlotChip(
                            title = AppStrings.get("permanence_swap_day_a", currentLang),
                            dayLabel = evalA?.let { "${dayFmt.format(Date(it.dateMillis))} • ${it.assignedPersonnel?.getLocalizedName(currentLang)}" } ?: "-",
                            isActiveSlot = pickingForSlot == 0,
                            effectiveDark = effectiveDark,
                            primaryAccent = primaryAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { pickingForSlot = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        SwapSlotChip(
                            title = AppStrings.get("permanence_swap_day_b", currentLang),
                            dayLabel = evalB?.let { "${dayFmt.format(Date(it.dateMillis))} • ${it.assignedPersonnel?.getLocalizedName(currentLang)}" } ?: "-",
                            isActiveSlot = pickingForSlot == 1,
                            effectiveDark = effectiveDark,
                            primaryAccent = AmberWarning,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { pickingForSlot = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        swappableDays.forEach { d ->
                            val isA = d.dayOfMonth == dayA
                            val isB = d.dayOfMonth == dayB
                            val chipAccent = when {
                                isA -> primaryAccent
                                isB -> AmberWarning
                                else -> textSecondary
                            }
                            Surface(
                                onClick = {
                                    if (pickingForSlot == 0) dayA = d.dayOfMonth else dayB = d.dayOfMonth
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isA || isB) {
                                    chipAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
                                } else {
                                    if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isA || isB) chipAccent else textSecondary.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dayFmt.format(Date(d.dateMillis)),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isA || isB) chipAccent else textSecondary
                                    )
                                    Text(
                                        text = d.assignedPersonnel?.getLocalizedName(currentLang) ?: "-",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onConfirmSwap(dayA, dayB) },
                        enabled = canConfirm,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("permanence_swap_confirm_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("permanence_swap_confirm", currentLang),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapSlotChip(
    title: String,
    dayLabel: String,
    isActiveSlot: Boolean,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isActiveSlot) {
            primaryAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
        } else {
            if (effectiveDark) Color(0xF5162432) else Color(0xFFF1F5F9)
        },
        border = BorderStroke(
            1.2.dp,
            if (isActiveSlot) primaryAccent else textSecondary.copy(alpha = 0.25f)
        ),
        modifier = modifier.defaultMinSize(minHeight = 64.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = primaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dayLabel,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun shortWeekdayLabel(dayOfWeek: Int, lang: AppLanguage): String {
    return when (lang) {
        AppLanguage.ARABIC -> when (dayOfWeek) {
            Calendar.SUNDAY -> "أحد"
            Calendar.MONDAY -> "إثنين"
            Calendar.TUESDAY -> "ثلاثاء"
            Calendar.WEDNESDAY -> "أربعاء"
            Calendar.THURSDAY -> "خميس"
            Calendar.FRIDAY -> "جمعة"
            Calendar.SATURDAY -> "سبت"
            else -> ""
        }
        AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> when (dayOfWeek) {
            Calendar.SUNDAY -> "Dim"
            Calendar.MONDAY -> "Lun"
            Calendar.TUESDAY -> "Mar"
            Calendar.WEDNESDAY -> "Mer"
            Calendar.THURSDAY -> "Jeu"
            Calendar.FRIDAY -> "Ven"
            Calendar.SATURDAY -> "Sam"
            else -> ""
        }
        AppLanguage.ENGLISH -> when (dayOfWeek) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> ""
        }
    }
}

private fun compactRankBadge(rawRank: String, lang: AppLanguage): String {
    return when (PermanenceScheduler.classifyEligibleRank(rawRank)) {
        PermanenceRankCategory.MASTER_CORPORAL -> when (lang) {
            AppLanguage.ARABIC -> "ع.أول"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "C/C"
            AppLanguage.ENGLISH -> "MCpl"
        }
        PermanenceRankCategory.CORPORAL -> when (lang) {
            AppLanguage.ARABIC -> "عريف"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "Cap."
            AppLanguage.ENGLISH -> "Cpl"
        }
        PermanenceRankCategory.SOLDIER -> when (lang) {
            AppLanguage.ARABIC -> "جندي"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "Sol."
            AppLanguage.ENGLISH -> "Sld"
        }
        null -> ""
    }
}

@Composable
private fun PermanenceOrderDialog(
    eligiblePersonnel: List<Personnel>,
    currentOrderIds: List<Long>,
    allLeaves: List<com.example.data.LeaveRecord>,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isNoScreenshotEnabled: Boolean,
    onSaveOrder: (List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val initialOrdered = remember(eligiblePersonnel, currentOrderIds) {
        PermanenceScheduler.sortEligibleByCustomOrder(eligiblePersonnel, currentOrderIds)
    }
    var orderedList by remember(initialOrdered) { mutableStateOf(initialOrdered) }
    val onPrimaryInk = if (effectiveDark) Color(0xFF06121A) else Color.White
    val todayMillis = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .widthIn(max = 470.dp)
                    .liquidGlassDialogShell(
                        isDark = effectiveDark,
                        cornerRadius = 26.dp,
                        minOpacity = 0.96f
                    )
                    .padding(18.dp)
                    .testTag("permanence_order_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = AppStrings.get("permanence_order_dialog_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    Text(
                        text = AppStrings.get("permanence_order_dialog_desc", currentLang),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = AppStrings.get("permanence_weekend_strict_order_note", currentLang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedList.forEachIndexed { index, person ->
                            val isOnLeaveToday = PermanenceScheduler.isOnLeaveOnDay(person, todayMillis, allLeaves, todayMillis)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (effectiveDark) Color(0xF5162432) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    1.dp,
                                    if (isOnLeaveToday) AmberWarning.copy(alpha = 0.45f) else primaryAccent.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("permanence_order_item_${person.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(primaryAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryAccent
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = person.getLocalizedName(currentLang),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = formatRank(person.rank, currentLang),
                                                fontSize = 11.sp,
                                                color = primaryAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isOnLeaveToday) {
                                                Text(
                                                    text = "• ${AppStrings.get("permanence_on_leave_short", currentLang)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AmberWarning
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val mutable = orderedList.toMutableList()
                                                val moved = mutable.removeAt(index)
                                                mutable.add(index - 1, moved)
                                                orderedList = mutable
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("permanence_order_up_${person.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowUp,
                                            contentDescription = AppStrings.get("permanence_move_up", currentLang),
                                            tint = if (index > 0) primaryAccent else textSecondary.copy(alpha = 0.25f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (index < orderedList.lastIndex) {
                                                val mutable = orderedList.toMutableList()
                                                val moved = mutable.removeAt(index)
                                                mutable.add(index + 1, moved)
                                                orderedList = mutable
                                            }
                                        },
                                        enabled = index < orderedList.lastIndex,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("permanence_order_down_${person.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = AppStrings.get("permanence_move_down", currentLang),
                                            tint = if (index < orderedList.lastIndex) primaryAccent else textSecondary.copy(alpha = 0.25f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                orderedList = PermanenceScheduler.sortEligibleByCustomOrder(eligiblePersonnel, emptyList())
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, textSecondary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(0.9f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_order_reset_btn")
                        ) {
                            Text(
                                text = AppStrings.get("permanence_order_reset_btn", currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                onSaveOrder(orderedList.map { it.id })
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = onPrimaryInk
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("permanence_order_save_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("permanence_order_save_btn", currentLang),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

