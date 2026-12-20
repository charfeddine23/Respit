package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.UserAccessLogEntry
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
internal fun AccessRoleUserLogsTab(
    userAccessLogs: List<UserAccessLogEntry>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    dividerColor: Color,
    bottomScrollSpacer: Dp,
    haptic: HapticFeedback,
    onRefresh: () -> Unit,
    onRequestClear: () -> Unit
) {
    val logsScroll = rememberScrollState()
    val logDateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(logsScroll)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("settings_user_access_log_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Banner + Controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    isDark = effectiveDark,
                    cornerRadius = 18.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            isDark = effectiveDark,
                            accent = RoyalBlueAccent,
                            secondaryAccent = accentCyan,
                            isSelected = true,
                            softTintWhenSelected = true
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = RoyalBlueAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.get("user_access_log_title", currentLang),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppStrings.get("user_access_log_sub", currentLang),
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HubActionButton(
                text = AppStrings.get("user_access_log_refresh", currentLang),
                icon = Icons.Default.Refresh,
                accentColor = accentCyan,
                isFilled = false,
                effectiveDark = effectiveDark,
                haptic = haptic,
                onClick = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("user_access_log_refresh_btn")
            )
            HubActionButton(
                text = AppStrings.get("delete", currentLang),
                icon = Icons.Default.DeleteSweep,
                accentColor = CoralRedAccent,
                isFilled = false,
                effectiveDark = effectiveDark,
                haptic = haptic,
                onClick = {
                    if (userAccessLogs.isNotEmpty()) {
                        onRequestClear()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("user_access_log_clear_btn")
            )
        }

        if (isLoading && userAccessLogs.isEmpty()) {
            GenericListSkeleton(
                count = 4,
                isDark = effectiveDark,
                testTag = "user_access_logs_shimmer"
            )
        } else if (userAccessLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(20.dp),
                        elevation = 4.dp,
                        isDark = effectiveDark,
                        cornerRadius = 20.dp
                    )
                    .padding(24.dp)
                    .testTag("user_access_log_empty"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = RoyalBlueAccent.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = AppStrings.get("user_access_log_empty", currentLang),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                }
            }
        } else {
            userAccessLogs.forEach { entry ->
                val eventLabel = when (entry.eventType) {
                    "PERSONA_SELECTED" -> AppStrings.get("access_event_selected", currentLang)
                    "PERSONA_SWITCHED" -> AppStrings.get("access_event_switched", currentLang)
                    else -> AppStrings.get("access_event_login", currentLang)
                }
                val eventTint = when (entry.eventType) {
                    "PERSONA_SELECTED" -> EmeraldSuccess
                    "PERSONA_SWITCHED" -> AmberWarning
                    else -> RoyalBlueAccent
                }
                val displayName = if (currentLang == AppLanguage.ARABIC) {
                    entry.personnelName.ifBlank { entry.personnelNameLatin }
                } else {
                    entry.personnelNameLatin.ifBlank { entry.personnelName }
                }.ifBlank { "#${entry.personnelId}" }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(18.dp),
                            elevation = 4.dp,
                            isDark = effectiveDark,
                            cornerRadius = 18.dp
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                            .testTag("user_access_log_item_${entry.docId}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(eventTint.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = eventTint,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkMode) Color.White else SlateTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.rank.isNotBlank()) {
                                        Text(
                                            text = formatRank(entry.rank, currentLang),
                                            fontSize = 10.5.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = eventTint.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, eventTint.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = eventLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = eventTint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = dividerColor)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.deviceInfo.ifBlank { entry.email }.ifBlank { "-" },
                                fontSize = 10.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (entry.timestampMillis > 0L) logDateFormat.format(Date(entry.timestampMillis)) else "-",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentCyan
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(bottomScrollSpacer))
    }
}
