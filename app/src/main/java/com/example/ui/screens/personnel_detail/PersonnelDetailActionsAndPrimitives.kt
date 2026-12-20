package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Personnel
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings

@OptIn(ExperimentalLayoutApi::class)

@Composable
internal fun PersonnelDetailActionsCard(
    personnel: Personnel,
    isReadOnly: Boolean,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textPrimary: Color,
    innerSurface: Color,
    innerBorder: Color,
    currentLang: AppLanguage,
    onConfirmDuty: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewHistory: () -> Unit,
    onExtendLeave: (() -> Unit)?,
    onQuickAddLeave: (() -> Unit)?,
    onScheduleFutureLeave: (() -> Unit)?
) {
Box(
    modifier = Modifier
        .fillMaxWidth()
        .liquidGlass(
            shape = LiquidGlassDefaults.CardShape,
            elevation = 4.dp,
            isDark = effectiveDark,
            cornerRadius = 22.dp
        )
        .padding(16.dp)
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = AppStrings.get("personnel_actions_section_title", currentLang),
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary
        )

        if (!isReadOnly) {
            if (!personnel.isReturnedToDuty) {
                val extendCallback = onExtendLeave
                val canExtendActiveLeave = extendCallback != null &&
                    personnel.startDateMillis > 0L &&
                    personnel.returnDateMillis > 0L
                if (canExtendActiveLeave) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassActionButton(
                            text = AppStrings.get("confirm_duty_btn", currentLang),
                            icon = Icons.Default.Check,
                            onClick = onConfirmDuty,
                            isDark = effectiveDark,
                            primaryAccent = EmeraldSuccess,
                            isPrimary = true,
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("personnel_quick_action_${personnel.id}")
                        )
                        Surface(
                            onClick = extendCallback,
                            shape = RoundedCornerShape(14.dp),
                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("personnel_extend_btn_${personnel.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreTime,
                                    contentDescription = AppStrings.get("extend_leave_btn", currentLang),
                                    tint = primaryAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = AppStrings.get("extend_leave_btn", currentLang),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    LiquidGlassActionButton(
                        text = AppStrings.get("confirm_duty_btn", currentLang),
                        icon = Icons.Default.Check,
                        onClick = onConfirmDuty,
                        isDark = effectiveDark,
                        primaryAccent = EmeraldSuccess,
                        isPrimary = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personnel_quick_action_${personnel.id}")
                    )
                }
            } else {
                LiquidGlassActionButton(
                    text = AppStrings.get("add_leave_vacation_btn", currentLang),
                    icon = Icons.Default.Add,
                    onClick = { (onQuickAddLeave ?: onEdit).invoke() },
                    isDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    isPrimary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personnel_quick_action_${personnel.id}")
                )
            }

            if (onScheduleFutureLeave != null) {
                Surface(
                    onClick = onScheduleFutureLeave,
                    shape = RoundedCornerShape(14.dp),
                    color = PurpleAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("personnel_schedule_future_btn_${personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = AppStrings.get("schedule_future_leave_btn", currentLang),
                            tint = PurpleAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("schedule_future_leave_btn", currentLang),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PurpleAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onViewHistory,
                shape = RoundedCornerShape(13.dp),
                color = innerSurface,
                border = BorderStroke(1.dp, innerBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("personnel_history_btn_${personnel.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = AppStrings.get("history_btn", currentLang),
                        tint = textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get("history_btn", currentLang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isReadOnly) {
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(13.dp),
                    color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("personnel_detail_edit_btn_${personnel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = AppStrings.get("edit", currentLang),
                            tint = primaryAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("edit", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(13.dp),
                    color = RedDanger.copy(alpha = if (effectiveDark) 0.16f else 0.08f),
                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("personnel_detail_delete_btn_${personnel.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = AppStrings.get("delete", currentLang),
                            tint = RedDanger,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
internal fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    textPrimary: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary
        )
    }
}

@Composable
internal fun DetailPillChip(
    icon: ImageVector,
    text: String,
    tint: Color,
    bg: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    iconTint: Color = tint
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DetailInfoRow(
    label: String,
    value: String,
    textPrimary: Color,
    textSecondary: Color,
    bg: Color,
    borderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Text(
                text = value,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ProfilePastelStatCard(
    icon: ImageVector,
    glowColor: Color,
    value: String,
    label: String,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .liquidGlass(
                shape = cardShape,
                elevation = 4.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                glowColor.copy(alpha = if (effectiveDark) 0.34f else 0.22f),
                                glowColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glowColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(glowColor.copy(alpha = 0.25f))
            )

            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
