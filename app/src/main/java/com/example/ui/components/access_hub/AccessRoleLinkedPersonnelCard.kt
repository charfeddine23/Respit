package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.RedDanger
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun AccessRoleLinkedPersonnelCard(
    selectedUserPersonnel: Personnel?,
    canChangeLinkedPersona: Boolean,
    isReadOnly: Boolean,
    isUserPersonaLocked: Boolean,
    effectiveDaysSinceDuty: Long,
    dutyThresholdDays: Int,
    leaveRecordsCount: Int,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    roleAccent: Color,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    haptic: HapticFeedback,
    onChangeUserPersona: (() -> Unit)?
) {
    val isEligible = selectedUserPersonnel != null &&
        selectedUserPersonnel.isReturnedToDuty &&
        effectiveDaysSinceDuty >= dutyThresholdDays
    val statusKey = when {
        selectedUserPersonnel == null -> null
        selectedUserPersonnel.status == LeaveStatus.AT_HOME -> "badge_at_home"
        selectedUserPersonnel.status == LeaveStatus.RETURNING_TODAY -> "badge_returning_today"
        selectedUserPersonnel.status == LeaveStatus.OVERDUE -> "badge_overdue"
        selectedUserPersonnel.status == LeaveStatus.ON_DUTY && isEligible -> "badge_eligible"
        selectedUserPersonnel.status == LeaveStatus.ON_DUTY -> "badge_on_duty"
        else -> "badge_upcoming"
    }
    val statusAccent = when {
        selectedUserPersonnel == null -> accentCyan
        selectedUserPersonnel.status == LeaveStatus.OVERDUE -> RedDanger
        selectedUserPersonnel.status == LeaveStatus.RETURNING_TODAY -> AmberWarning
        selectedUserPersonnel.status == LeaveStatus.ON_DUTY && isEligible ->
            if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
        else -> roleAccent
    }
    val cardBgBrush = Brush.horizontalGradient(
        listOf(
            statusAccent.copy(alpha = if (effectiveDark) 0.14f else 0.07f),
            if (effectiveDark) Color.White.copy(alpha = 0.035f) else Color.White
        )
    )
    val cardBorderColor = statusAccent.copy(
        alpha = if (effectiveDark) 0.34f else 0.24f
    )
    val chipBg = if (effectiveDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color(0xFFF4F6FA)
    }
    val chipBorder = if (effectiveDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color(0xFFE2E8F0)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBgBrush)
            .border(1.dp, cardBorderColor, RoundedCornerShape(16.dp))
            .then(
                if (canChangeLinkedPersona) {
                    Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeUserPersona?.invoke()
                    }
                } else {
                    Modifier
                }
            )
            .testTag("account_linked_member_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Subtle vertical luxury accent bar
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                statusAccent,
                                statusAccent.copy(alpha = 0.35f)
                            )
                        )
                    )
            )

            // Compact squircle monogram / link badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                statusAccent.copy(alpha = if (effectiveDark) 0.32f else 0.20f),
                                statusAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                            )
                        )
                    )
                    .border(
                        0.8.dp,
                        statusAccent.copy(alpha = if (effectiveDark) 0.45f else 0.30f),
                        RoundedCornerShape(11.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selectedUserPersonnel != null) {
                    val initials = remember(selectedUserPersonnel.fullName, selectedUserPersonnel.fullNameLatin, currentLang) {
                        val parts = selectedUserPersonnel.getLocalizedName(currentLang)
                            .trim()
                            .split(Regex("\\s+"))
                            .filter { it.isNotBlank() }
                        when {
                            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                            parts.size == 1 -> parts.first().take(2).uppercase()
                            else -> "?"
                        }
                    }
                    Text(
                        text = initials,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        color = if (effectiveDark) Color.White else statusAccent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PersonAddAlt1,
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Compact two-row identity & telemetry
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (selectedUserPersonnel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selectedUserPersonnel.getLocalizedName(currentLang),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.1).sp,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (statusKey != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusAccent.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                border = BorderStroke(
                                    0.5.dp,
                                    statusAccent.copy(alpha = if (effectiveDark) 0.40f else 0.26f)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(statusAccent)
                                    )
                                    Text(
                                        text = AppStrings.get(statusKey, currentLang),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (effectiveDark) Color.White.copy(alpha = 0.92f) else statusAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val rankAndWilaya = buildString {
                            append(formatRank(selectedUserPersonnel.rank, currentLang))
                            if (selectedUserPersonnel.wilaya.isNotBlank()) {
                                append(" • ")
                                append(formatWilaya(selectedUserPersonnel.wilaya, currentLang, includeCode = false))
                            }
                        }
                        Text(
                            text = rankAndWilaya,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        // Compact Days chip
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = chipBg,
                            border = BorderStroke(0.5.dp, chipBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = statusAccent,
                                    modifier = Modifier.size(9.5.dp)
                                )
                                Text(
                                    text = "$effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        // Compact Leaves count chip
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = chipBg,
                            border = BorderStroke(0.5.dp, chipBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.EventNote,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(9.5.dp)
                                )
                                Text(
                                    text = "$leaveRecordsCount",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = AppStrings.get(
                            if (!isReadOnly) "admin_link_persona_btn" else "user_select_persona_title",
                            currentLang
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppStrings.get(
                            if (!isReadOnly) "admin_link_persona_none" else "user_select_persona_none",
                            currentLang
                        ),
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact trailing action button (48.dp touch target)
            if (isReadOnly && isUserPersonaLocked) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("account_persona_locked_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = AppStrings.get("account_persona_locked_badge", currentLang),
                        tint = textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else if (canChangeLinkedPersona) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChangeUserPersona?.invoke()
                        }
                        .testTag("account_change_persona_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusAccent.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                        border = BorderStroke(
                            0.6.dp,
                            statusAccent.copy(alpha = if (effectiveDark) 0.36f else 0.24f)
                        ),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (!isReadOnly && selectedUserPersonnel == null) {
                                    Icons.Default.PersonAddAlt1
                                } else {
                                    Icons.Default.SwapHoriz
                                },
                                contentDescription = AppStrings.get(
                                    if (!isReadOnly) "admin_link_persona_btn" else "account_switch_persona_btn",
                                    currentLang
                                ),
                                tint = if (effectiveDark) Color.White else statusAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
