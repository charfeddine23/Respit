package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatLeaveType
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun AddEditOptionalLeaveCard(
    hasLeaveDetails: Boolean,
    leaveType: String,
    totalDays: Long,
    startDateMillis: Long,
    returnDateMillis: Long,
    sdf: SimpleDateFormat,
    onOpenLeaveDialog: () -> Unit,
    onClearLeave: () -> Unit,
    haptic: HapticFeedback,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    effectiveDark: Boolean,
    currentLang: AppLanguage
) {
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenLeaveDialog()
        },
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .liquidGlassPanel(
                shape = RoundedCornerShape(20.dp),
                cornerRadius = 20.dp,
                isDark = effectiveDark,
                accent = secondaryColor,
                secondaryAccent = primaryColor,
                isSelected = hasLeaveDetails,
                softTintWhenSelected = true
            )
            .testTag("open_optional_leave_dialog_btn")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlassPanel(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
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
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = AppStrings.get(
                                    if (hasLeaveDetails) "edit_leave_vacation_btn" else "add_leave_vacation_btn",
                                    currentLang
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = if (hasLeaveDetails) secondaryColor else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!hasLeaveDetails) {
                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = RoundedCornerShape(50.dp),
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = primaryColor,
                                        secondaryAccent = secondaryColor,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = AppStrings.get("optional_badge", currentLang),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (!hasLeaveDetails) {
                            Text(
                                text = AppStrings.get("optional_leave_sub", currentLang),
                                fontSize = 11.sp,
                                color = textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = secondaryColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (hasLeaveDetails) {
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
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${formatLeaveType(leaveType, currentLang)} • $totalDays ${AppStrings.get("days", currentLang)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${sdf.format(Date(startDateMillis))} → ${sdf.format(Date(returnDateMillis))}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClearLeave()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("clear_optional_leave_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = AppStrings.get("remove_leave_vacation", currentLang),
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddEditDutyStatusAndNotesCard(
    isReturnedToDuty: Boolean,
    onIsReturnedToDutyChange: (Boolean) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    haptic: HapticFeedback,
    primaryColor: Color,
    textPrimary: Color,
    effectiveDark: Boolean,
    animationsEnabled: Boolean,
    inputColors: TextFieldColors,
    currentLang: AppLanguage
) {
    DialogSectionCard(
        title = AppStrings.get("dialog_sec_status_notes", currentLang),
        icon = Icons.Default.CheckCircle,
        accentColor = EmeraldSuccess,
        secondaryAccent = primaryColor,
        isDarkMode = effectiveDark
    ) {
        val statusDotColor by animateColorAsState(
            targetValue = if (isReturnedToDuty) EmeraldSuccess else primaryColor,
            animationSpec = if (animationsEnabled) tween(220) else tween(0),
            label = "dutyDotColor"
        )

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onIsReturnedToDutyChange(!isReturnedToDuty)
            },
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassPanel(
                    shape = RoundedCornerShape(14.dp),
                    cornerRadius = 14.dp,
                    isDark = effectiveDark,
                    accent = EmeraldSuccess,
                    secondaryAccent = primaryColor,
                    isSelected = isReturnedToDuty,
                    softTintWhenSelected = true
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = AppStrings.get("on_duty_switch_label", currentLang),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 2
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isReturnedToDuty,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIsReturnedToDutyChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = EmeraldSuccess,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = if (effectiveDark) Color(0xFF475569) else Color(0xFFCBD5E1)
                    )
                )
            }
        }

        HighlightedFieldWrapper(
            label = AppStrings.get("notes_label", currentLang).replace(":", ""),
            accentColor = EmeraldSuccess,
            isDarkMode = effectiveDark
        ) {
            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                placeholder = { Text(AppStrings.get("notes_placeholder", currentLang)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.EditNote,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(20.dp)
                    )
                },
                colors = inputColors,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3
            )
        }
    }
}
