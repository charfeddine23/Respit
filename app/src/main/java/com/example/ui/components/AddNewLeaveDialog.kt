package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.algerianLeaveTypes
import com.example.data.formatRank
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import com.example.util.WindowSecurityHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale


@Composable
fun AddNewLeaveDialog(
    personnelList: List<Personnel>,
    initialPersonnelId: Long? = null,
    onDismiss: () -> Unit,
    onOpenAddPersonnel: () -> Unit,
    onExtendCurrentLeave: ((Personnel) -> Unit)? = null,
    onConfirm: (
        personnelId: Long,
        leaveType: String,
        startDateMillis: Long,
        returnDateMillis: Long
    ) -> Unit,
    isDarkMode: Boolean = false,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = false,
    permanenceAssignments: List<PermanenceAssignment> = emptyList(),
    initialFutureMode: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    fun getOffsetMillis(baseMillis: Long, daysOffset: Int): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, daysOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return c.timeInMillis
    }

    val initialSelected = remember(personnelList, initialPersonnelId) {
        personnelList.firstOrNull { it.id == initialPersonnelId } ?: personnelList.firstOrNull()
    }
    var selectedPersonnelId by remember(personnelList, initialPersonnelId) {
        mutableStateOf(initialSelected?.id)
    }
    val selectedPersonnel = remember(personnelList, selectedPersonnelId) {
        personnelList.firstOrNull { it.id == selectedPersonnelId }
    }

    var showPersonnelPickerDialog by remember { mutableStateOf(false) }
    var personnelSearchQuery by remember { mutableStateOf("") }

    var selectedLeaveType by remember {
        mutableStateOf(initialSelected?.leaveType?.takeIf { it.isNotBlank() } ?: algerianLeaveTypes.first())
    }

    val todayStart = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }
    val tomorrowStart = remember(todayStart) { getOffsetMillis(todayStart, 1) }
    var startDateMillis by remember(initialFutureMode) {
        mutableLongStateOf(if (initialFutureMode) tomorrowStart else todayStart)
    }
    // Default 8 inclusive days: day 0 to day +7
    var returnDateMillis by remember(initialFutureMode) {
        mutableLongStateOf(getOffsetMillis(if (initialFutureMode) tomorrowStart else todayStart, 7))
    }
    var daysInputText by remember {
        mutableStateOf(Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis).toString())
    }

    fun applyDaysCount(daysCount: Int) {
        val clamped = daysCount.coerceIn(1, 365)
        daysInputText = clamped.toString()
        returnDateMillis = getOffsetMillis(startDateMillis, (clamped - 1).coerceAtLeast(0))
    }

    val currentInclusiveDays = remember(startDateMillis, returnDateMillis) {
        Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis)
    }

    fun applyStartDatePreservingDuration(newStartMillis: Long) {
        val preservedDays = (daysInputText.toIntOrNull() ?: currentInclusiveDays.toInt()).coerceIn(1, 365)
        startDateMillis = newStartMillis
        returnDateMillis = getOffsetMillis(newStartMillis, (preservedDays - 1).coerceAtLeast(0))
        daysInputText = Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis).toString()
    }

    val isFutureScheduledMode = remember(startDateMillis, todayStart) {
        Personnel.toStartOfDay(startDateMillis) > todayStart
    }
    val daysUntilStart = remember(startDateMillis, todayStart) {
        Personnel.signedDaysBetween(todayStart, Personnel.toStartOfDay(startDateMillis)).coerceAtLeast(0L)
    }
    val overlappingPermanenceDays = remember(
        selectedPersonnelId,
        startDateMillis,
        returnDateMillis,
        permanenceAssignments
    ) {
        val pid = selectedPersonnelId ?: return@remember emptyList()
        val sDay = Personnel.toStartOfDay(startDateMillis)
        val eDay = maxOf(sDay, Personnel.toStartOfDay(returnDateMillis))
        permanenceAssignments.filter { pa ->
            if (pa.personnelId != pid) return@filter false
            val paDay = Personnel.toStartOfDay(pa.dateMillis)
            if (sDay == eDay) paDay == sDay else paDay in sDay until eDay
        }.sortedBy { it.dateMillis }
    }

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    val startCal = Calendar.getInstance().apply { timeInMillis = startDateMillis }
    val startDatePickerDialog = remember(startDateMillis) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val c = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val newStart = c.timeInMillis
                startDateMillis = newStart
                if (returnDateMillis < newStart) {
                    val preservedDays = (daysInputText.toIntOrNull() ?: currentInclusiveDays.toInt()).coerceAtLeast(1)
                    returnDateMillis = getOffsetMillis(newStart, (preservedDays - 1).coerceAtLeast(0))
                }
                daysInputText = Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis).toString()
            },
            startCal.get(Calendar.YEAR),
            startCal.get(Calendar.MONTH),
            startCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    val returnCal = Calendar.getInstance().apply { timeInMillis = returnDateMillis }
    val returnDatePickerDialog = remember(returnDateMillis, startDateMillis) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val c = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                returnDateMillis = if (c.timeInMillis < startDateMillis) startDateMillis else c.timeInMillis
                daysInputText = Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis).toString()
            },
            returnCal.get(Calendar.YEAR),
            returnCal.get(Calendar.MONTH),
            returnCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    LaunchedEffect(isNoScreenshotEnabled, startDatePickerDialog, returnDatePickerDialog) {
        WindowSecurityHelper.applySecureFlag(startDatePickerDialog, isNoScreenshotEnabled)
        WindowSecurityHelper.applySecureFlag(returnDatePickerDialog, isNoScreenshotEnabled)
    }

    val filteredPersonnel = remember(personnelList, personnelSearchQuery, currentLang) {
        val q = personnelSearchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) personnelList
        else personnelList.filter { p ->
            p.fullName.lowercase(Locale.getDefault()).contains(q) ||
                p.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                p.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                formatRank(p.rank, currentLang).lowercase(Locale.getDefault()).contains(q)
        }
    }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryColor = preset?.primary ?: if (effectiveDark) CyanGlow else MaterialTheme.colorScheme.primary
    val secondaryColor = preset?.secondary ?: RoyalBlueAccent
    val glassDividerColor = if (effectiveDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else Color(0xFF0F172A)
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedContainerColor = if (effectiveDark) Color(0xFF172736).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f),
        unfocusedContainerColor = if (effectiveDark) Color(0xFF13222F).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f),
        focusedBorderColor = primaryColor,
        unfocusedBorderColor = if (effectiveDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.78f),
        focusedLabelColor = primaryColor,
        unfocusedLabelColor = textSecondary,
        cursorColor = primaryColor
    )

    val entranceState = remember { MutableTransitionState(!animationsEnabled).apply { targetState = true } }
    val dialogLayoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()

        CompositionLocalProvider(LocalLayoutDirection provides dialogLayoutDir) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visibleState = entranceState,
                    enter = if (animationsEnabled) {
                        fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(
                            initialScale = 0.93f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                        )
                    } else EnterTransition.None,
                    exit = if (animationsEnabled) {
                        fadeOut(tween(140)) + scaleOut(targetScale = 0.95f)
                    } else ExitTransition.None
                ) {
                    Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .heightIn(max = 680.dp)
                        .liquidGlassDialogShell(
                            shape = RoundedCornerShape(28.dp),
                            cornerRadius = 28.dp,
                            isDark = effectiveDark,
                            primaryAccent = primaryColor,
                            secondaryAccent = secondaryColor,
                            minOpacity = 0.96f
                        )
                        .testTag("add_leave_dialog")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Liquid Glass Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            primaryColor.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                                            secondaryColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(14.dp),
                                                cornerRadius = 14.dp,
                                                isDark = effectiveDark,
                                                accent = primaryColor,
                                                secondaryAccent = secondaryColor,
                                                isSelected = true,
                                                softTintWhenSelected = false
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EventAvailable,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = AppStrings.get("add_leave_dialog_title", currentLang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = AppStrings.get("add_leave_dialog_sub", currentLang),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onDismiss,
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .liquidGlassPanel(
                                            shape = CircleShape,
                                            cornerRadius = 24.dp,
                                            isDark = effectiveDark,
                                            accent = primaryColor,
                                            secondaryAccent = secondaryColor
                                        )
                                        .testTag("add_leave_close_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = AppStrings.get("close", currentLang),
                                            tint = textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = glassDividerColor)

                        if (personnelList.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = AppStrings.get("no_personnel_for_leave", currentLang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    onClick = {
                                        onDismiss()
                                        onOpenAddPersonnel()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(14.dp),
                                            cornerRadius = 14.dp,
                                            isDark = effectiveDark,
                                            accent = primaryColor,
                                            secondaryAccent = secondaryColor,
                                            isSelected = true,
                                            softTintWhenSelected = false
                                        )
                                        .testTag("add_leave_open_add_personnel_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.PersonAdd,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            AppStrings.get("add_personnel", currentLang),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("add_leave_form_scroll"),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // 1. Personnel Selector Section (Liquid Glass Card)
                                AddLeavePersonnelSection(
                                    selectedPersonnel = selectedPersonnel,
                                    effectiveDark = effectiveDark,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    currentLang = currentLang,
                                    haptic = haptic,
                                    isPickerOpen = showPersonnelPickerDialog,
                                    onOpenPersonnelPicker = { showPersonnelPickerDialog = true },
                                    onExtendCurrentLeave = onExtendCurrentLeave
                                )

                                // 2. Leave Type Section (Liquid Glass Card + Glass Pills)
                                AddLeaveTypeSection(
                                    selectedLeaveType = selectedLeaveType,
                                    effectiveDark = effectiveDark,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    textPrimary = textPrimary,
                                    currentLang = currentLang,
                                    animationsEnabled = animationsEnabled,
                                    haptic = haptic,
                                    onSelectLeaveType = { selectedLeaveType = it }
                                )

                                // 3. Departure Date, Return Date & Number of Days (Liquid Glass Card)
                                AddLeaveDatesSection(
                                    isFutureScheduledMode = isFutureScheduledMode,
                                    daysUntilStart = daysUntilStart,
                                    todayStart = todayStart,
                                    tomorrowStart = tomorrowStart,
                                    startDateMillis = startDateMillis,
                                    returnDateMillis = returnDateMillis,
                                    currentInclusiveDays = currentInclusiveDays,
                                    daysInputText = daysInputText,
                                    overlappingPermanenceDays = overlappingPermanenceDays,
                                    effectiveDark = effectiveDark,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    inputColors = inputColors,
                                    currentLang = currentLang,
                                    animationsEnabled = animationsEnabled,
                                    isNoScreenshotEnabled = isNoScreenshotEnabled,
                                    haptic = haptic,
                                    sdf = sdf,
                                    startDatePickerDialog = startDatePickerDialog,
                                    returnDatePickerDialog = returnDatePickerDialog,
                                    getOffsetMillis = ::getOffsetMillis,
                                    onApplyStartDatePreservingDuration = ::applyStartDatePreservingDuration,
                                    onApplyDaysCount = ::applyDaysCount,
                                    onDaysInputChanged = { daysInputText = it },
                                    onReturnDateChanged = { returnDateMillis = it }
                                )
                            }

                            HorizontalDivider(color = glassDividerColor)

                                // Action Footer (Pinned Liquid Glass Buttons)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .height(48.dp)
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(16.dp),
                                                cornerRadius = 16.dp,
                                                isDark = effectiveDark,
                                                accent = primaryColor,
                                                secondaryAccent = secondaryColor
                                            )
                                            .testTag("cancel_add_leave_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = AppStrings.get("cancel", currentLang),
                                                fontWeight = FontWeight.Bold,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            val target = selectedPersonnel ?: return@Surface
                                            val effectiveDays = daysInputText.toIntOrNull()?.coerceIn(1, 365)
                                                ?: currentInclusiveDays.toInt().coerceAtLeast(1)
                                            val finalReturn = getOffsetMillis(startDateMillis, (effectiveDays - 1).coerceAtLeast(0))
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onConfirm(
                                                target.id,
                                                selectedLeaveType,
                                                startDateMillis,
                                                finalReturn
                                            )
                                        },
                                        enabled = selectedPersonnel != null,
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .height(48.dp)
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = RoundedCornerShape(16.dp),
                                                ambientColor = EmeraldSuccess.copy(alpha = 0.35f),
                                                spotColor = EmeraldSuccess.copy(alpha = 0.35f)
                                            )
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(16.dp),
                                                cornerRadius = 16.dp,
                                                isDark = effectiveDark,
                                                accent = if (isFutureScheduledMode) PurpleAccent else EmeraldSuccess,
                                                secondaryAccent = if (isFutureScheduledMode) secondaryColor else Color(0xFF059669),
                                                isSelected = true,
                                                softTintWhenSelected = false
                                            )
                                            .testTag("confirm_add_leave_button")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isFutureScheduledMode) Icons.Default.Schedule else Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = AppStrings.get(
                                                    if (isFutureScheduledMode) "confirm_schedule_leave_btn" else "confirm",
                                                    currentLang
                                                ),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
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
            }
        }
    }


    if (showPersonnelPickerDialog) {
        AddLeavePersonnelPickerDialog(
            filteredPersonnel = filteredPersonnel,
            selectedPersonnel = selectedPersonnel,
            selectedPersonnelId = selectedPersonnelId,
            personnelSearchQuery = personnelSearchQuery,
            effectiveDark = effectiveDark,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            glassDividerColor = glassDividerColor,
            inputColors = inputColors,
            dialogLayoutDir = dialogLayoutDir,
            currentLang = currentLang,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            haptic = haptic,
            onSearchQueryChange = { personnelSearchQuery = it },
            onSelectPersonnelId = { selectedPersonnelId = it },
            onDismiss = { showPersonnelPickerDialog = false }
        )
    }
}
