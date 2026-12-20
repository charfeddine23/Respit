package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Personnel
import com.example.data.algerianLeaveTypes
import com.example.data.formatLeaveType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import com.example.util.WindowSecurityHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun OptionalLeaveEditorDialog(
    initialLeaveType: String,
    initialStartMillis: Long,
    initialReturnMillis: Long,
    hasExistingLeave: Boolean,
    onConfirmLeave: (leaveType: String, startMillis: Long, returnMillis: Long) -> Unit,
    onRemoveLeave: () -> Unit,
    onDismiss: () -> Unit,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    currentLang: AppLanguage,
    animationsEnabled: Boolean,
    isNoScreenshotEnabled: Boolean
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    fun getOffsetMillis(baseMillis: Long, days: Int): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return c.timeInMillis
    }

    val todayStart = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }
    var draftLeaveType by remember {
        mutableStateOf(initialLeaveType.takeIf { it.isNotBlank() } ?: algerianLeaveTypes.first())
    }
    var draftStartMillis by remember {
        mutableLongStateOf(if (initialStartMillis > 0L) initialStartMillis else todayStart)
    }
    var draftReturnMillis by remember {
        mutableLongStateOf(
            if (initialReturnMillis > 0L) initialReturnMillis else getOffsetMillis(draftStartMillis, 9)
        )
    }

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    val startCal = Calendar.getInstance().apply { timeInMillis = draftStartMillis }
    val startDatePickerDialog = remember(draftStartMillis) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val c = Calendar.getInstance()
                c.set(year, month, dayOfMonth, 0, 0, 0)
                c.set(Calendar.MILLISECOND, 0)
                draftStartMillis = c.timeInMillis
                if (draftReturnMillis < draftStartMillis) {
                    draftReturnMillis = getOffsetMillis(draftStartMillis, 9)
                }
            },
            startCal.get(Calendar.YEAR),
            startCal.get(Calendar.MONTH),
            startCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    val returnCal = Calendar.getInstance().apply { timeInMillis = draftReturnMillis }
    val returnDatePickerDialog = remember(draftReturnMillis, draftStartMillis) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val c = Calendar.getInstance()
                c.set(year, month, dayOfMonth, 0, 0, 0)
                c.set(Calendar.MILLISECOND, 0)
                draftReturnMillis = if (c.timeInMillis < draftStartMillis) draftStartMillis else c.timeInMillis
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

    val draftTotalDays = remember(draftStartMillis, draftReturnMillis) {
        Personnel.inclusiveLeaveDays(draftStartMillis, draftReturnMillis)
    }

    val dialogLayoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val glassDividerColor = if (effectiveDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
    val entranceState = remember { MutableTransitionState(!animationsEnabled).apply { targetState = true } }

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
                        fadeIn(tween(180)) + scaleIn(initialScale = 0.94f)
                    } else EnterTransition.None,
                    exit = if (animationsEnabled) {
                        fadeOut(tween(120)) + scaleOut(targetScale = 0.96f)
                    } else ExitTransition.None
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 540.dp)
                            .heightIn(max = 640.dp)
                            .liquidGlassDialogShell(
                                shape = RoundedCornerShape(28.dp),
                                cornerRadius = 28.dp,
                                isDark = effectiveDark,
                                primaryAccent = secondaryColor,
                                secondaryAccent = primaryColor,
                                minOpacity = 0.96f
                            )
                            .testTag("optional_leave_editor_dialog")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Header
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                secondaryColor.copy(alpha = if (effectiveDark) 0.24f else 0.14f),
                                                primaryColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f),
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
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .liquidGlassPanel(
                                                    shape = RoundedCornerShape(13.dp),
                                                    cornerRadius = 13.dp,
                                                    isDark = effectiveDark,
                                                    accent = secondaryColor,
                                                    secondaryAccent = primaryColor,
                                                    isSelected = true,
                                                    softTintWhenSelected = false
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.EventAvailable,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = AppStrings.get("add_leave_vacation_btn", currentLang),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = AppStrings.get("dialog_sec_schedule", currentLang),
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
                                                accent = secondaryColor,
                                                secondaryAccent = primaryColor
                                            )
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

                            // Scrollable Leave Details Body
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Leave Type 2x2 Glass Chips
                                DialogSectionCard(
                                    title = AppStrings.get("leave_type_label", currentLang),
                                    icon = Icons.Default.AddCircleOutline,
                                    accentColor = primaryColor,
                                    secondaryAccent = secondaryColor,
                                    isDarkMode = effectiveDark
                                ) {
                                    val leaveRows = remember { algerianLeaveTypes.chunked(2) }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        leaveRows.forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { lt ->
                                                    val isSelected = lt == draftLeaveType
                                                    TactileSelectorChip(
                                                        label = formatLeaveType(lt, currentLang),
                                                        selected = isSelected,
                                                        accentColor = primaryColor,
                                                        secondaryAccent = secondaryColor,
                                                        isDarkMode = effectiveDark,
                                                        animationsEnabled = animationsEnabled,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            draftLeaveType = lt
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Dates & Quick Duration Chips
                                DialogSectionCard(
                                    title = AppStrings.get("dialog_sec_schedule", currentLang),
                                    icon = Icons.Default.CalendarMonth,
                                    accentColor = secondaryColor,
                                    secondaryAccent = primaryColor,
                                    isDarkMode = effectiveDark
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        InteractiveDateTile(
                                            label = AppStrings.get("start_date_label", currentLang),
                                            dateText = sdf.format(Date(draftStartMillis)),
                                            accentColor = primaryColor,
                                            secondaryAccent = secondaryColor,
                                            isDarkMode = effectiveDark,
                                            animationsEnabled = animationsEnabled,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                WindowSecurityHelper.applySecureFlag(startDatePickerDialog, isNoScreenshotEnabled)
                                                startDatePickerDialog.show()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )

                                        InteractiveDateTile(
                                            label = AppStrings.get("return_date_label", currentLang),
                                            dateText = sdf.format(Date(draftReturnMillis)),
                                            accentColor = secondaryColor,
                                            secondaryAccent = primaryColor,
                                            isDarkMode = effectiveDark,
                                            animationsEnabled = animationsEnabled,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                WindowSecurityHelper.applySecureFlag(returnDatePickerDialog, isNoScreenshotEnabled)
                                                returnDatePickerDialog.show()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    HighlightedFieldLabelPill(
                                        label = AppStrings.get("quick_duration_add", currentLang),
                                        accentColor = primaryColor,
                                        isDarkMode = effectiveDark
                                    )

                                    val durationPills = listOf(
                                        2 to AppStrings.get("dur_48h", currentLang),
                                        3 to AppStrings.get("dur_72h", currentLang),
                                        4 to AppStrings.get("dur_4d", currentLang),
                                        8 to AppStrings.get("dur_8d", currentLang),
                                        10 to AppStrings.get("dur_10d", currentLang)
                                    )
                                    val durationRows = remember(durationPills) { durationPills.chunked(3) }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        durationRows.forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { (days, label) ->
                                                    val isSelected = draftTotalDays == days.toLong()
                                                    TactileDurationChip(
                                                        label = label,
                                                        selected = isSelected,
                                                        accentColor = primaryColor,
                                                        secondaryAccent = secondaryColor,
                                                        isDarkMode = effectiveDark,
                                                        animationsEnabled = animationsEnabled,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("quick_duration_chip_$days"),
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            draftReturnMillis = getOffsetMillis(
                                                                draftStartMillis,
                                                                (days.coerceAtLeast(1) - 1).coerceAtLeast(0)
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Leave Duration Summary Pill
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlassPanel(
                                                shape = RoundedCornerShape(14.dp),
                                                cornerRadius = 14.dp,
                                                isDark = effectiveDark,
                                                accent = primaryColor,
                                                secondaryAccent = secondaryColor,
                                                isSelected = true,
                                                softTintWhenSelected = true
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = primaryColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = AppStrings.get("leave_duration", currentLang),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryColor
                                            )
                                        }

                                        Box(
                                            modifier = Modifier.liquidGlassPanel(
                                                shape = RoundedCornerShape(50.dp),
                                                cornerRadius = 50.dp,
                                                isDark = effectiveDark,
                                                accent = primaryColor,
                                                secondaryAccent = secondaryColor,
                                                isSelected = true,
                                                softTintWhenSelected = false
                                            )
                                        ) {
                                            AnimatedContent(
                                                targetState = draftTotalDays,
                                                transitionSpec = {
                                                    if (animationsEnabled) {
                                                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                                    } else {
                                                        EnterTransition.None togetherWith ExitTransition.None
                                                    }
                                                },
                                                label = "draftTotalDaysCounter"
                                            ) { daysVal ->
                                                Text(
                                                    text = "$daysVal ${AppStrings.get("days", currentLang)}",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (hasExistingLeave) {
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRemoveLeave()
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
                                                accent = AmberWarning,
                                                secondaryAccent = AmberWarning,
                                                isSelected = true,
                                                softTintWhenSelected = true
                                            )
                                            .testTag("remove_optional_leave_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                tint = AmberWarning,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = AppStrings.get("remove_leave_vacation", currentLang),
                                                color = AmberWarning,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.5.sp
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = glassDividerColor)

                            // Footer Buttons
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
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = AppStrings.get("cancel", currentLang),
                                            fontWeight = FontWeight.Bold,
                                            color = textSecondary
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfirmLeave(draftLeaveType, draftStartMillis, draftReturnMillis)
                                    },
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
                                            accent = EmeraldSuccess,
                                            secondaryAccent = Color(0xFF059669),
                                            isSelected = true,
                                            softTintWhenSelected = false
                                        )
                                        .testTag("confirm_optional_leave_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = AppStrings.get("confirm_leave_details", currentLang),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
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
