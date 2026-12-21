package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.PersonnelCalendarCalculator
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CalendarLeaveGreen
import com.example.ui.theme.CalendarLeaveGreenDeep
import com.example.ui.theme.CalendarLeaveGreenLight
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.DateFormats
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val CalendarLavenderLight = Color(0xFF6F63C8)
private val CalendarLavenderDeep = Color(0xFF5648B6)
private val CalendarLavenderDark = Color(0xFFA5B4FC)

@Composable
fun DirectoryCalendarHeaderButton(
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) CalendarLavenderDark else CalendarLavenderLight
    val containerColor = if (effectiveDark) Color(0xFF172135) else Color.White
    val borderColor = if (effectiveDark) Color(0xFF283754) else Color(0xFFE5E9F4)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("records_calendar_button"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(1.1.dp, borderColor),
            shadowElevation = if (effectiveDark) 0.dp else 3.dp,
            modifier = Modifier.size(38.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = AppStrings.get("directory_calendar_btn", currentLang),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun PersonnelDirectoryCalendarDialog(
    allPersonnel: List<Personnel>,
    allLeaves: List<LeaveRecord>,
    initialPersonnel: Personnel?,
    dutyThresholdDays: Int,
    todayMillis: Long,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    isReadOnly: Boolean,
    isNoScreenshotEnabled: Boolean,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) CalendarLavenderDark else CalendarLavenderLight
    val accentDeep = if (effectiveDark) Color(0xFF6366F1) else CalendarLavenderDeep
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val cardSurface = if (effectiveDark) Color(0xFF172135) else Color.White
    val softSurface = if (effectiveDark) Color(0xFF1E2A42) else Color(0xFFF5F4FE)
    val borderColor = if (effectiveDark) Color(0xFF283754) else Color(0xFFE7EAF6)

    val layoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val todayStart = remember(todayMillis) { Personnel.toStartOfDay(todayMillis) }

    val fallbackPerson = remember(initialPersonnel, allPersonnel) {
        initialPersonnel ?: allPersonnel.firstOrNull()
    }
    var selectedPersonnelId by remember(fallbackPerson?.id) {
        mutableLongStateOf(fallbackPerson?.id ?: 0L)
    }
    val activePerson = remember(selectedPersonnelId, allPersonnel, fallbackPerson) {
        allPersonnel.firstOrNull { it.id == selectedPersonnelId } ?: fallbackPerson
    }

    var showPersonnelPickerDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val canSwitchPersonnel = !isReadOnly && allPersonnel.size > 1
    val initialPageIndex = remember(fallbackPerson?.id, allPersonnel) {
        allPersonnel.indexOfFirst { it.id == fallbackPerson?.id }.coerceAtLeast(0)
    }
    val personPagerState = rememberPagerState(
        initialPage = initialPageIndex,
        pageCount = { allPersonnel.size.coerceAtLeast(1) }
    )
    LaunchedEffect(personPagerState.settledPage, allPersonnel, canSwitchPersonnel) {
        if (canSwitchPersonnel && allPersonnel.isNotEmpty()) {
            val pagedPerson = allPersonnel.getOrNull(personPagerState.settledPage)
            if (pagedPerson != null && pagedPerson.id != selectedPersonnelId) {
                selectedPersonnelId = pagedPerson.id
            }
        }
    }

    val todayCal = remember(todayStart) {
        Calendar.getInstance().apply { timeInMillis = todayStart }
    }
    var visibleYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var visibleMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDayMillis by remember { mutableLongStateOf(todayStart) }

    val intervals = remember(activePerson, allLeaves) {
        if (activePerson == null) emptyList()
        else PersonnelCalendarCalculator.buildLeaveIntervals(activePerson, allLeaves)
    }

    val baselineTodayEval = remember(activePerson, intervals, dutyThresholdDays, todayStart) {
        activePerson?.let {
            PersonnelCalendarCalculator.evaluateDay(
                person = it,
                intervals = intervals,
                targetDayMillis = todayStart,
                thresholdDays = dutyThresholdDays,
                todayMillis = todayStart
            )
        }
    }

    val selectedDayEval = remember(activePerson, intervals, selectedDayMillis, dutyThresholdDays, todayStart) {
        activePerson?.let {
            PersonnelCalendarCalculator.evaluateDay(
                person = it,
                intervals = intervals,
                targetDayMillis = selectedDayMillis,
                thresholdDays = dutyThresholdDays,
                todayMillis = todayStart
            )
        }
    }

    fun jumpToDay(dayMillis: Long) {
        val norm = Personnel.toStartOfDay(dayMillis)
        selectedDayMillis = norm
        val c = Calendar.getInstance().apply { timeInMillis = norm }
        visibleYear = c.get(Calendar.YEAR)
        visibleMonth = c.get(Calendar.MONTH)
    }

    fun shiftMonth(delta: Int) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, visibleYear)
            set(Calendar.MONTH, visibleMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        visibleYear = c.get(Calendar.YEAR)
        visibleMonth = c.get(Calendar.MONTH)
    }

    val displayLocale = remember(currentLang) {
        when (currentLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.TAMAZIGHT -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
        }
    }

    val monthTitle = remember(visibleYear, visibleMonth, displayLocale) {
        val ms = PersonnelCalendarCalculator.monthStartMillis(visibleYear, visibleMonth)
        SimpleDateFormat("MMMM yyyy", displayLocale).format(Date(ms))
    }

    val weekdayHeaders = remember(displayLocale) {
        val fmt = SimpleDateFormat("EEE", displayLocale)
        val base = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY)
        }
        List(7) { idx ->
            val c = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }
            fmt.format(c.time).take(4)
        }
    }

    val monthCells: List<Long?> = remember(visibleYear, visibleMonth) {
        val firstCal = Calendar.getInstance().apply {
            timeInMillis = PersonnelCalendarCalculator.monthStartMillis(visibleYear, visibleMonth)
        }
        val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDow = firstCal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val leadingEmpty = (firstDow - Calendar.SATURDAY + 7) % 7
        val totalSlots = 42
        List(totalSlots) { slot ->
            val dayNum = slot - leadingEmpty + 1
            if (dayNum in 1..daysInMonth) {
                val cellCal = (firstCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, dayNum) }
                Personnel.toStartOfDay(cellCal.timeInMillis)
            } else {
                null
            }
        }
    }

    if (showPersonnelPickerDialog && canSwitchPersonnel && activePerson != null) {
        CalendarPersonnelPickerDialog(
            allPersonnel = allPersonnel,
            allLeaves = allLeaves,
            selectedPersonnelId = activePerson.id,
            dutyThresholdDays = dutyThresholdDays,
            todayStartMillis = todayStart,
            effectiveDark = effectiveDark,
            accent = accent,
            accentDeep = accentDeep,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            borderColor = borderColor,
            currentLang = currentLang,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onSelectPersonnel = { chosenId ->
                selectedPersonnelId = chosenId
                val targetIdx = allPersonnel.indexOfFirst { it.id == chosenId }
                if (targetIdx >= 0 && targetIdx != personPagerState.currentPage) {
                    coroutineScope.launch {
                        personPagerState.animateScrollToPage(targetIdx)
                    }
                }
            },
            onDismiss = { showPersonnelPickerDialog = false }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 560.dp)
                    .heightIn(min = 560.dp, max = 780.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        primaryAccent = accent,
                        secondaryAccent = CalendarLeaveGreen
                    )
                    .testTag("directory_calendar_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(CalendarLavenderLight, accentDeep))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get("directory_calendar_title", currentLang),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("directory_calendar_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("close", currentLang),
                                tint = textSecondary
                            )
                        }
                    }

                    // 2. Active Personnel Selector Card (Swipe left/right + Right-side Search Button opening Popup)
                    if (activePerson != null) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = softSurface,
                            border = BorderStroke(1.dp, accent.copy(alpha = if (effectiveDark) 0.30f else 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_person_selector")
                        ) {
                            if (canSwitchPersonnel) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Swipeable Personnel Pager
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            HorizontalPager(
                                                state = personPagerState,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("calendar_person_pager")
                                            ) { page ->
                                                val pagePerson = allPersonnel[page]
                                                val pageEval = remember(pagePerson, allLeaves, dutyThresholdDays, todayStart) {
                                                    val pLeaves = allLeaves.filter { it.personnelId == pagePerson.id }
                                                    val pIntervals = PersonnelCalendarCalculator.buildLeaveIntervals(pagePerson, pLeaves)
                                                    PersonnelCalendarCalculator.evaluateDay(
                                                        person = pagePerson,
                                                        intervals = pIntervals,
                                                        targetDayMillis = todayStart,
                                                        thresholdDays = dutyThresholdDays,
                                                        todayMillis = todayStart
                                                    )
                                                }
                                                val pageStatusColor = when {
                                                    pageEval.isOnRegularLeaveOnDate -> CalendarLeaveGreen
                                                    pageEval.isEligibleOnDate -> if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                                                    else -> accent
                                                }
                                                val pageBadgeTextColor = when {
                                                    pageEval.isOnRegularLeaveOnDate -> if (effectiveDark) CalendarLeaveGreenLight else CalendarLeaveGreenDeep
                                                    pageEval.isEligibleOnDate -> if (effectiveDark) Color(0xFFFCA5A5) else EligibleDeepRed
                                                    else -> accent
                                                }
                                                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(RoundedCornerShape(11.dp))
                                                                .background(pageStatusColor.copy(alpha = if (effectiveDark) 0.22f else 0.14f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Person,
                                                                contentDescription = null,
                                                                tint = pageBadgeTextColor,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = pagePerson.getLocalizedName(currentLang),
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = pageStatusColor.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                                                        ) {
                                                            Text(
                                                                text = "${pageEval.daysOnDutyAtTarget} / $dutyThresholdDays",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = pageBadgeTextColor,
                                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Minimal swipe indicator (dots for small lists, compact counter for larger lists)
                                            if (allPersonnel.size <= 7) {
                                                Row(
                                                    modifier = Modifier.padding(bottom = 5.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    repeat(allPersonnel.size) { index ->
                                                        val isActive = index == personPagerState.currentPage
                                                        val dotWidth by animateDpAsState(
                                                            targetValue = if (isActive) 14.dp else 5.dp,
                                                            label = "calPersonDotWidth"
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .height(4.dp)
                                                                .width(dotWidth)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isActive) accent
                                                                    else textSecondary.copy(alpha = if (effectiveDark) 0.32f else 0.25f)
                                                                )
                                                        )
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = "${personPagerState.currentPage + 1} / ${allPersonnel.size}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = textSecondary.copy(alpha = 0.85f),
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                        }

                                        // Hairline divider separating swipe area from search trigger
                                        Box(
                                            modifier = Modifier
                                                .width(0.8.dp)
                                                .height(34.dp)
                                                .background(borderColor.copy(alpha = 0.85f))
                                        )

                                        // Right-side Search Button (always physical right side)
                                        IconButton(
                                            onClick = { showPersonnelPickerDialog = true },
                                            modifier = Modifier.testTag("calendar_person_search_btn")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = if (effectiveDark) 0.22f else 0.13f))
                                                    .border(
                                                        0.8.dp,
                                                        accent.copy(alpha = if (effectiveDark) 0.36f else 0.24f),
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Search,
                                                    contentDescription = AppStrings.get("search_personnel_hint", currentLang),
                                                    tint = accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Static auto-bound card for USER read-only mode or single-person directory
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = if (effectiveDark) 0.22f else 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activePerson.getLocalizedName(currentLang),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (baselineTodayEval != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = accent.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                                        ) {
                                            Text(
                                                text = "${baselineTodayEval.daysOnDutyAtTarget} / $dutyThresholdDays",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Quick Jump & Selected Date Duty Days Pill
                    if (selectedDayEval != null) {
                        val selectedDateStr = DateFormats.formatIsoDateBidiSafe(selectedDayMillis)
                        val isSelectedLeave = selectedDayEval.isOnRegularLeaveOnDate
                        val isSelectedEligible = selectedDayEval.isEligibleOnDate
                        val eligibleAccent = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                        val chipAccent = when {
                            isSelectedLeave -> CalendarLeaveGreen
                            isSelectedEligible -> eligibleAccent
                            else -> accent
                        }
                        val chipTextColor = when {
                            isSelectedLeave -> if (effectiveDark) CalendarLeaveGreenLight else CalendarLeaveGreenDeep
                            isSelectedEligible -> if (effectiveDark) Color(0xFFFCA5A5) else EligibleDeepRed
                            else -> if (effectiveDark) CalendarLavenderDark else CalendarLavenderDeep
                        }
                        val chipIcon = when {
                            isSelectedLeave -> Icons.Default.EventBusy
                            isSelectedEligible -> Icons.Default.Star
                            else -> Icons.Default.Schedule
                        }
                        val chipLabel = if (isSelectedLeave) {
                            String.format(
                                Locale.US,
                                AppStrings.get("directory_calendar_selected_leave_fmt", currentLang),
                                selectedDateStr
                            )
                        } else {
                            String.format(
                                Locale.US,
                                AppStrings.get("directory_calendar_selected_days_fmt", currentLang),
                                selectedDayEval.daysOnDutyAtTarget.toInt(),
                                selectedDateStr
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { jumpToDay(todayStart) },
                                shape = CircleShape,
                                color = cardSurface,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("calendar_jump_today")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Today,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("directory_calendar_today_btn", currentLang),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }
                            }

                            Surface(
                                onClick = { jumpToDay(selectedDayMillis) },
                                shape = CircleShape,
                                color = chipAccent.copy(alpha = if (effectiveDark) 0.16f else 0.11f),
                                border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("calendar_selected_days_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = chipIcon,
                                        contentDescription = null,
                                        tint = chipAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = chipLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = chipTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 4. Monthly Calendar Grid
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, borderColor),
                        shadowElevation = if (effectiveDark) 0.dp else 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Month Header Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { shiftMonth(-1) },
                                    modifier = Modifier.testTag("calendar_prev_month")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = AppStrings.get("permanence_prev_month", currentLang),
                                        tint = accent
                                    )
                                }
                                Text(
                                    text = monthTitle,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    modifier = Modifier.testTag("calendar_month_title")
                                )
                                IconButton(
                                    onClick = { shiftMonth(1) },
                                    modifier = Modifier.testTag("calendar_next_month")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = AppStrings.get("permanence_next_month", currentLang),
                                        tint = accent
                                    )
                                }
                            }

                            // Weekday Headers
                            Row(modifier = Modifier.fillMaxWidth()) {
                                weekdayHeaders.forEach { label ->
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Day Grid with unified horizontal leave ribbons (including return day)
                            val eligibleMilestoneDay = baselineTodayEval?.projectedEligibleDateMillis
                            monthCells.chunked(7).forEachIndexed { weekIndex, week ->
                                val dayKinds = week.map { dayMillis ->
                                    when {
                                        dayMillis == null -> CalendarRibbonKind.NONE
                                        intervals.any { !it.isShortLeave && it.containsInclusiveRibbonDay(dayMillis) } -> CalendarRibbonKind.REGULAR
                                        intervals.any { it.isShortLeave && it.containsInclusiveRibbonDay(dayMillis) } -> CalendarRibbonKind.SHORT
                                        else -> CalendarRibbonKind.NONE
                                    }
                                }
                                val ribbonRuns = buildList {
                                    var col = 0
                                    while (col < dayKinds.size) {
                                        val kind = dayKinds[col]
                                        var endCol = col
                                        while (endCol + 1 < dayKinds.size && dayKinds[endCol + 1] == kind) {
                                            endCol++
                                        }
                                        add(CalendarRibbonRun(kind = kind, startCol = col, endCol = endCol))
                                        col = endCol + 1
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Background Layer: ONE seamless horizontal pill band per contiguous run
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ribbonRuns.forEach { run ->
                                            val spanWeight = (run.endCol - run.startCol + 1).toFloat()
                                            if (run.kind == CalendarRibbonKind.NONE) {
                                                Spacer(
                                                    modifier = Modifier
                                                        .weight(spanWeight)
                                                        .height(34.dp)
                                                )
                                            } else {
                                                val firstDay = week[run.startCol] ?: 0L
                                                val lastDay = week[run.endCol] ?: 0L
                                                val isRegular = run.kind == CalendarRibbonKind.REGULAR
                                                val continuesFromPrevWeek = run.startCol == 0 && intervals.any { iv ->
                                                    (if (isRegular) !iv.isShortLeave else iv.isShortLeave) &&
                                                        firstDay > iv.startDay && firstDay <= iv.returnDay
                                                }
                                                val continuesIntoNextWeek = run.endCol == 6 && intervals.any { iv ->
                                                    (if (isRegular) !iv.isShortLeave else iv.isShortLeave) &&
                                                        lastDay >= iv.startDay && lastDay < iv.returnDay
                                                }
                                                val startRadius = if (continuesFromPrevWeek) 4.dp else 17.dp
                                                val endRadius = if (continuesIntoNextWeek) 4.dp else 17.dp
                                                val ribbonShape = RoundedCornerShape(
                                                    topStart = startRadius,
                                                    bottomStart = startRadius,
                                                    topEnd = endRadius,
                                                    bottomEnd = endRadius
                                                )
                                                val bandBrush = if (isRegular) {
                                                    Brush.horizontalGradient(
                                                        if (effectiveDark) {
                                                            listOf(
                                                                CalendarLeaveGreen.copy(alpha = 0.24f),
                                                                CalendarLeaveGreen.copy(alpha = 0.36f),
                                                                CalendarLeaveGreen.copy(alpha = 0.24f)
                                                            )
                                                        } else {
                                                            listOf(
                                                                CalendarLeaveGreen.copy(alpha = 0.16f),
                                                                CalendarLeaveGreen.copy(alpha = 0.26f),
                                                                CalendarLeaveGreen.copy(alpha = 0.16f)
                                                            )
                                                        }
                                                    )
                                                } else {
                                                    Brush.horizontalGradient(
                                                        if (effectiveDark) {
                                                            listOf(
                                                                CyanGlow.copy(alpha = 0.20f),
                                                                CyanGlow.copy(alpha = 0.30f),
                                                                CyanGlow.copy(alpha = 0.20f)
                                                            )
                                                        } else {
                                                            listOf(
                                                                CyanGlow.copy(alpha = 0.14f),
                                                                CyanGlow.copy(alpha = 0.22f),
                                                                CyanGlow.copy(alpha = 0.14f)
                                                            )
                                                        }
                                                    )
                                                }
                                                val bandBorderColor = if (isRegular) {
                                                    CalendarLeaveGreen.copy(alpha = if (effectiveDark) 0.48f else 0.38f)
                                                } else {
                                                    CyanGlow.copy(alpha = if (effectiveDark) 0.42f else 0.34f)
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .weight(spanWeight)
                                                        .padding(
                                                            start = if (continuesFromPrevWeek) 0.dp else 2.dp,
                                                            end = if (continuesIntoNextWeek) 0.dp else 2.dp
                                                        )
                                                        .height(34.dp)
                                                        .clip(ribbonShape)
                                                        .background(bandBrush)
                                                        .border(
                                                            width = 1.dp,
                                                            color = bandBorderColor,
                                                            shape = ribbonShape
                                                        )
                                                        .testTag("calendar_ribbon_${run.kind.name}_${weekIndex}_${run.startCol}_${run.endCol}")
                                                )
                                            }
                                        }
                                    }

                                    // Foreground Layer: Interactive day cells (numbers, return dot, today/eligible ring, selection pill)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        week.forEachIndexed { colIndex, dayMillis ->
                                            if (dayMillis == null) {
                                                Spacer(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                )
                                            } else {
                                                val c = Calendar.getInstance().apply { timeInMillis = dayMillis }
                                                val dayNum = c.get(Calendar.DAY_OF_MONTH)
                                                val monthNum = c.get(Calendar.MONTH) + 1
                                                val yearNum = c.get(Calendar.YEAR)

                                                val isSelected = dayMillis == selectedDayMillis
                                                val isToday = dayMillis == todayStart
                                                val bandKind = dayKinds[colIndex]
                                                val isInRegularBand = bandKind == CalendarRibbonKind.REGULAR
                                                val isInShortBand = bandKind == CalendarRibbonKind.SHORT
                                                val isReturnDay = intervals.any { it.isReturnDayOnly(dayMillis) }
                                                val isEligibleDay = eligibleMilestoneDay != null && dayMillis == eligibleMilestoneDay

                                                val eligibleRingColor = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                                                val ringBorder = when {
                                                    isSelected -> null
                                                    isEligibleDay -> BorderStroke(1.8.dp, eligibleRingColor)
                                                    isToday -> BorderStroke(1.6.dp, accent)
                                                    else -> null
                                                }
                                                val numColor = when {
                                                    isSelected -> Color.White
                                                    isInRegularBand -> if (effectiveDark) CalendarLeaveGreenLight else CalendarLeaveGreenDeep
                                                    isInShortBand -> if (effectiveDark) Color(0xFF67E8F9) else Color(0xFF0E7490)
                                                    else -> textPrimary
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .height(48.dp)
                                                        .clickable { selectedDayMillis = dayMillis }
                                                        .testTag("calendar_day_${yearNum}_${monthNum}_${dayNum}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .then(
                                                                if (isSelected) {
                                                                    Modifier
                                                                        .shadow(4.dp, CircleShape)
                                                                        .background(
                                                                            Brush.linearGradient(listOf(CalendarLavenderLight, accentDeep))
                                                                        )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            )
                                                            .then(
                                                                if (ringBorder != null) {
                                                                    Modifier.border(ringBorder, CircleShape)
                                                                } else {
                                                                    Modifier
                                                                }
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = dayNum.toString(),
                                                                fontSize = 12.5.sp,
                                                                fontWeight = if (isSelected || isToday || isInRegularBand || isInShortBand) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                                color = numColor
                                                            )
                                                            if (isReturnDay) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(4.dp)
                                                                        .clip(CircleShape)
                                                                        .background(if (isSelected) Color.White else AmberWarning)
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

                            // Color Legend
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CalendarLegendDot(
                                    color = CalendarLeaveGreen,
                                    label = AppStrings.get("directory_calendar_legend_leave", currentLang),
                                    textSecondary = textSecondary
                                )
                                CalendarLegendDot(
                                    color = Color(0xFF06B6D4),
                                    label = AppStrings.get("directory_calendar_legend_short", currentLang),
                                    textSecondary = textSecondary
                                )
                                CalendarLegendDot(
                                    color = AmberWarning,
                                    label = AppStrings.get("directory_calendar_legend_return", currentLang),
                                    textSecondary = textSecondary
                                )
                                CalendarLegendDot(
                                    color = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed,
                                    label = AppStrings.get("directory_calendar_legend_eligible", currentLang),
                                    textSecondary = textSecondary,
                                    isOutlineOnly = true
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
private fun CalendarLegendDot(
    color: Color,
    label: String,
    textSecondary: Color,
    isOutlineOnly: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .then(
                    if (isOutlineOnly) {
                        Modifier.border(1.5.dp, color, CircleShape)
                    } else {
                        Modifier.background(color)
                    }
                )
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = textSecondary
        )
    }
}

private enum class CalendarRibbonKind {
    NONE,
    REGULAR,
    SHORT
}

private data class CalendarRibbonRun(
    val kind: CalendarRibbonKind,
    val startCol: Int,
    val endCol: Int
)
