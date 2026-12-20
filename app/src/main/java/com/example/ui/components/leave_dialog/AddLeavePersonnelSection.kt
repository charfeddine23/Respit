package com.example.ui.components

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
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

import androidx.compose.ui.hapticfeedback.HapticFeedback

@Composable
internal fun AddLeavePersonnelSection(
    selectedPersonnel: Personnel?,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    currentLang: AppLanguage,
    haptic: HapticFeedback,
    isPickerOpen: Boolean,
    onOpenPersonnelPicker: () -> Unit,
    onExtendCurrentLeave: ((Personnel) -> Unit)?
) {
// 1. Personnel Selector Section (Liquid Glass Card)
Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color.Transparent,
    modifier = Modifier
        .fillMaxWidth()
        .liquidGlassPanel(
            shape = RoundedCornerShape(20.dp),
            cornerRadius = 20.dp,
            isDark = effectiveDark,
            accent = primaryColor,
            secondaryAccent = secondaryColor
        )
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = AppStrings.get("select_personnel_label", currentLang),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = primaryColor
        )

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenPersonnelPicker()
            },
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassPanel(
                    shape = RoundedCornerShape(14.dp),
                    cornerRadius = 14.dp,
                    isDark = effectiveDark,
                    accent = primaryColor,
                    secondaryAccent = secondaryColor,
                    isSelected = isPickerOpen,
                    softTintWhenSelected = true
                )
                .testTag("add_leave_personnel_selector")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPersonnel?.getLocalizedName(currentLang)
                                ?: AppStrings.get("select_personnel_label", currentLang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedPersonnel != null) {
                            Text(
                                text = "${formatRank(selectedPersonnel.rank, currentLang)} • ${selectedPersonnel.registrationNumber}",
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .liquidGlassPanel(
                            shape = CircleShape,
                            cornerRadius = 17.dp,
                            isDark = effectiveDark,
                            accent = primaryColor,
                            secondaryAccent = secondaryColor,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = AppStrings.get("select_personnel_label", currentLang),
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

if (selectedPersonnel != null &&
    !selectedPersonnel.isReturnedToDuty &&
    selectedPersonnel.startDateMillis > 0L &&
    selectedPersonnel.returnDateMillis > 0L &&
    onExtendCurrentLeave != null
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassPanel(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                isDark = effectiveDark,
                accent = EmeraldSuccess,
                secondaryAccent = primaryColor,
                isSelected = true,
                softTintWhenSelected = true
            )
            .testTag("add_leave_extend_shortcut_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreTime,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${AppStrings.get("extend_active_leave_hint", currentLang)} ${selectedPersonnel.formattedReturnDate}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExtendCurrentLeave(selectedPersonnel)
                },
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(12.dp),
                        cornerRadius = 12.dp,
                        isDark = effectiveDark,
                        accent = EmeraldSuccess,
                        secondaryAccent = primaryColor,
                        isSelected = true,
                        softTintWhenSelected = false
                    )
                    .testTag("add_leave_extend_shortcut_btn")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = AppStrings.get("extend_now_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
}
