package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.CalendarLeaveInterval
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.PersonnelCalendarCalculator
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.SkyLeaveBlue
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

    var isPersonnelPickerExpanded by remember { mutableStateOf(false) }
    var personnelPickerQuery by remember { mutableStateOf("") }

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

    val selectedEval = remember(activePerson, intervals, selectedDayMillis, dutyThresholdDays, todayStart) {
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
        val totalSlots = ((leadingEmpty + daysInMonth + 6) / 7) * 7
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

    val canSwitchPersonnel = !isReadOnly && allPersonnel.size > 1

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
                    .heightIn(max = 760.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        primaryAccent = accent,
                        secondaryAccent = SkyLeaveBlue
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
                            Text(
                                text = AppStrings.get("directory_calendar_subtitle", currentLang),
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = textSecondary,
                                maxLines = 2,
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

                    // 2. Active Personnel Selector Chip (Auto-bound for USER; switchable for ADMIN)
                    if (activePerson != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = softSurface,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (canSwitchPersonnel) {
                                        Modifier.clickable { isPersonnelPickerExpanded = !isPersonnelPickerExpanded }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("calendar_person_selector")
                        ) {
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
                                    Text(
                                        text = formatRank(activePerson.rank, currentLang),
                                        fontSize = 11.5.sp,
                                        color = textSecondary,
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
                                if (canSwitchPersonnel) {
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = AppStrings.get("directory_calendar_select_person", currentLang),
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isPersonnelPickerExpanded && canSwitchPersonnel,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardSurface,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = personnelPickerQuery,
                                        onValueChange = { personnelPickerQuery = it },
                                        singleLine = true,
                                        placeholder = {
                                            Text(
                                                text = AppStrings.get("search_personnel_hint", currentLang),
                                                fontSize = 12.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent,
                                            unfocusedBorderColor = borderColor
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    val filteredList = remember(allPersonnel, personnelPickerQuery) {
                                        val q = personnelPickerQuery.trim().lowercase(Locale.getDefault())
                                        if (q.isEmpty()) allPersonnel
                                        else allPersonnel.filter {
                                            it.fullName.lowercase(Locale.getDefault()).contains(q) ||
                                                it.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                                                it.registrationNumber.lowercase(Locale.getDefault()).contains(q)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 170.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        filteredList.forEach { p ->
                                            val isCurrent = p.id == activePerson.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (isCurrent) accent.copy(alpha = 0.12f) else Color.Transparent)
                                                    .clickable {
                                                        selectedPersonnelId = p.id
                                                        isPersonnelPickerExpanded = false
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                                    .testTag("calendar_person_option_${p.id}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = p.getLocalizedName(currentLang),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isCurrent) accent else textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = formatRank(p.rank, currentLang),
                                                        fontSize = 11.sp,
                                                        color = textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isCurrent) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Quick Jump Chips: Today & Projected Eligibility Date
                    if (baselineTodayEval != null) {
                        val eligibleDateStr = DateFormats.formatIsoDateBidiSafe(baselineTodayEval.projectedEligibleDateMillis)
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
                                onClick = { jumpToDay(baselineTodayEval.projectedEligibleDateMillis) },
                                shape = CircleShape,
                                color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.16f else 0.11f),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("calendar_jump_eligible")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${AppStrings.get("directory_calendar_eligible_btn", currentLang)}: $eligibleDateStr",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857),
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

                            // Day Grid
                            val eligibleMilestoneDay = baselineTodayEval?.projectedEligibleDateMillis
                            monthCells.chunked(7).forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    week.forEach { dayMillis ->
                                        if (dayMillis == null) {
                                            Spacer(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                            )
                                        } else {
                                            val c = Calendar.getInstance().apply { timeInMillis = dayMillis }
                                            val dayNum = c.get(Calendar.DAY_OF_MONTH)
                                            val monthNum = c.get(Calendar.MONTH) + 1
                                            val yearNum = c.get(Calendar.YEAR)

                                            val isSelected = dayMillis == selectedDayMillis
                                            val isToday = dayMillis == todayStart
                                            val isRegularLeave = intervals.any { !it.isShortLeave && it.containsLeaveDay(dayMillis) }
                                            val isShortLeave = intervals.any { it.isShortLeave && it.containsLeaveDay(dayMillis) }
                                            val isReturnDay = intervals.any { it.isReturnDayOnly(dayMillis) }
                                            val isEligibleDay = eligibleMilestoneDay != null && dayMillis == eligibleMilestoneDay

                                            val cellBg = when {
                                                isSelected -> null // Uses gradient brush
                                                isRegularLeave -> SkyLeaveBlue.copy(alpha = if (effectiveDark) 0.28f else 0.18f)
                                                isShortLeave -> CyanGlow.copy(alpha = if (effectiveDark) 0.22f else 0.16f)
                                                isEligibleDay -> EmeraldSuccess.copy(alpha = if (effectiveDark) 0.22f else 0.15f)
                                                else -> Color.Transparent
                                            }
                                            val cellBorder = when {
                                                isSelected -> null
                                                isToday -> BorderStroke(1.6.dp, accent)
                                                isEligibleDay -> BorderStroke(1.2.dp, EmeraldSuccess.copy(alpha = 0.75f))
                                                else -> null
                                            }
                                            val numColor = when {
                                                isSelected -> Color.White
                                                isRegularLeave -> if (effectiveDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                                                isShortLeave -> if (effectiveDark) Color(0xFF67E8F9) else Color(0xFF0E7490)
                                                isEligibleDay -> if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                else -> textPrimary
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(42.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .then(
                                                        if (isSelected) {
                                                            Modifier
                                                                .shadow(4.dp, RoundedCornerShape(12.dp))
                                                                .background(
                                                                    Brush.linearGradient(listOf(CalendarLavenderLight, accentDeep))
                                                                )
                                                        } else if (cellBg != null) {
                                                            Modifier.background(cellBg)
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .then(
                                                        if (cellBorder != null) {
                                                            Modifier.border(cellBorder, RoundedCornerShape(12.dp))
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .clickable { selectedDayMillis = dayMillis }
                                                    .testTag("calendar_day_${yearNum}_${monthNum}_${dayNum}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = dayNum.toString(),
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (isSelected || isToday || isEligibleDay) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = numColor
                                                    )
                                                    if (isReturnDay || isEligibleDay || isShortLeave) {
                                                        val dotColor = when {
                                                            isSelected -> Color.White
                                                            isEligibleDay -> EmeraldSuccess
                                                            isReturnDay -> AmberWarning
                                                            else -> Color(0xFF06B6D4)
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor)
                                                        )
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
                                    color = SkyLeaveBlue,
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
                                    color = EmeraldSuccess,
                                    label = AppStrings.get("directory_calendar_legend_eligible", currentLang),
                                    textSecondary = textSecondary
                                )
                            }
                        }
                    }

                    // 5. Selected Day Evaluation Card
                    if (selectedEval != null) {
                        val selectedDateLabel = DateFormats.formatIsoDateBidiSafe(selectedEval.targetDayMillis)
                        val relLabel = when {
                            selectedEval.relativeDaysFromToday == 0L -> AppStrings.get("directory_calendar_relative_today", currentLang)
                            selectedEval.relativeDaysFromToday == 1L -> AppStrings.get("directory_calendar_relative_tomorrow", currentLang)
                            selectedEval.relativeDaysFromToday > 1L -> String.format(
                                Locale.getDefault(),
                                AppStrings.get("directory_calendar_relative_in_days_fmt", currentLang),
                                selectedEval.relativeDaysFromToday
                            )
                            else -> String.format(
                                Locale.getDefault(),
                                AppStrings.get("directory_calendar_relative_ago_days_fmt", currentLang),
                                -selectedEval.relativeDaysFromToday
                            )
                        }
                        val balanceHeadline = when {
                            selectedEval.relativeDaysFromToday > 0L -> String.format(
                                Locale.getDefault(),
                                AppStrings.get("directory_calendar_days_future_fmt", currentLang),
                                selectedEval.daysOnDutyAtTarget
                            )
                            selectedEval.relativeDaysFromToday == 0L -> String.format(
                                Locale.getDefault(),
                                AppStrings.get("directory_calendar_days_today_fmt", currentLang),
                                selectedEval.daysOnDutyAtTarget
                            )
                            else -> String.format(
                                Locale.getDefault(),
                                AppStrings.get("directory_calendar_days_past_fmt", currentLang),
                                selectedEval.daysOnDutyAtTarget
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = softSurface,
                            border = BorderStroke(
                                1.2.dp,
                                if (selectedEval.isEligibleOnDate) {
                                    EmeraldSuccess.copy(alpha = 0.45f)
                                } else {
                                    accent.copy(alpha = 0.28f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_eval_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = selectedDateLabel,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
                                    ) {
                                        Text(
                                            text = relLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (selectedEval.isOnRegularLeaveOnDate) {
                                    val regLeave = selectedEval.overlappingLeaves.firstOrNull { !it.isShortLeave }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Home,
                                            contentDescription = null,
                                            tint = SkyLeaveBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = AppStrings.get("directory_calendar_in_leave_status", currentLang),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (effectiveDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                                            )
                                            if (regLeave != null) {
                                                Text(
                                                    text = "${formatLeaveType(regLeave.record.leaveType, currentLang)} • ${DateFormats.formatIsoDateBidiSafe(regLeave.startDay)} → ${DateFormats.formatIsoDateBidiSafe(regLeave.returnDay)} (${regLeave.durationDays})",
                                                    fontSize = 11.5.sp,
                                                    color = textSecondary
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = balanceHeadline,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary
                                    )

                                    val statusColor = if (selectedEval.isEligibleOnDate) {
                                        if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    } else {
                                        if (effectiveDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    }
                                    val statusText = if (selectedEval.isEligibleOnDate) {
                                        String.format(
                                            Locale.getDefault(),
                                            AppStrings.get("directory_calendar_eligible_ready_fmt", currentLang),
                                            selectedEval.daysOverThreshold
                                        )
                                    } else {
                                        String.format(
                                            Locale.getDefault(),
                                            AppStrings.get("directory_calendar_eligible_remaining_fmt", currentLang),
                                            selectedEval.daysRemainingToEligibility,
                                            selectedEval.thresholdDays
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (selectedEval.isEligibleOnDate) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = statusColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = statusText,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
                                        )
                                    }
                                }

                                if (!selectedEval.isEligibleOnDate) {
                                    val projStr = DateFormats.formatIsoDateBidiSafe(selectedEval.projectedEligibleDateMillis)
                                    Text(
                                        text = String.format(
                                            Locale.getDefault(),
                                            AppStrings.get("directory_calendar_eligible_date_fmt", currentLang),
                                            projStr
                                        ),
                                        fontSize = 11.5.sp,
                                        color = textSecondary
                                    )
                                }

                                if (selectedEval.isOnShortLeaveOnDate) {
                                    val shortLeave = selectedEval.overlappingLeaves.firstOrNull { it.isShortLeave }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = CyanGlow.copy(alpha = if (effectiveDark) 0.16f else 0.10f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text(
                                                text = AppStrings.get("directory_calendar_on_short_leave_note", currentLang),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (effectiveDark) Color(0xFF67E8F9) else Color(0xFF0E7490)
                                            )
                                            if (shortLeave != null) {
                                                Text(
                                                    text = "${formatLeaveType(shortLeave.record.leaveType, currentLang)}: ${DateFormats.formatIsoDateBidiSafe(shortLeave.startDay)} → ${DateFormats.formatIsoDateBidiSafe(shortLeave.returnDay)}",
                                                    fontSize = 11.sp,
                                                    color = textSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                if (selectedEval.returningLeaves.isNotEmpty()) {
                                    Text(
                                        text = AppStrings.get("directory_calendar_return_day_note", currentLang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberWarning
                                    )
                                }
                            }
                        }
                    }

                    // 6. Past & Scheduled Leaves List (click any item to jump to its month/start day)
                    Text(
                        text = AppStrings.get("directory_calendar_history_section", currentLang),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )

                    if (intervals.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardSurface,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = AppStrings.get("directory_calendar_no_leaves", currentLang),
                                fontSize = 12.5.sp,
                                color = textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            intervals.forEach { item ->
                                CalendarLeaveHistoryRow(
                                    interval = item,
                                    todayStart = todayStart,
                                    effectiveDark = effectiveDark,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    cardSurface = cardSurface,
                                    borderColor = borderColor,
                                    currentLang = currentLang,
                                    onClick = { jumpToDay(item.startDay) }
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
            fontWeight = FontWeight.Medium,
            color = textSecondary
        )
    }
}

@Composable
private fun CalendarLeaveHistoryRow(
    interval: CalendarLeaveInterval,
    todayStart: Long,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    cardSurface: Color,
    borderColor: Color,
    currentLang: AppLanguage,
    onClick: () -> Unit
) {
    val accentColor = when {
        interval.isShortLeave -> Color(0xFF06B6D4)
        interval.startDay > todayStart -> PurpleAccent
        else -> SkyLeaveBlue
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardSurface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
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
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatLeaveType(interval.record.leaveType, currentLang),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateFormats.formatIsoDateBidiSafe(interval.startDay)} → ${DateFormats.formatIsoDateBidiSafe(interval.returnDay)}",
                    fontSize = 11.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = if (effectiveDark) 0.20f else 0.12f)
            ) {
                Text(
                    text = "${interval.durationDays} ${AppStrings.get("days", currentLang)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}
